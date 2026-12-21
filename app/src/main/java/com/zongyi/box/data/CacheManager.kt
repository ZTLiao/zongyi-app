package com.zongyi.box.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore

/**
 * 全局缓存下载队列（App 单例，独立于任何页面生命周期）。
 *
 * 播放页点「缓存」入队（支持一次选多集），下载在后台协程继续，用户可退出播放页随意浏览；
 * 「我的-缓存」页实时展示进度，可暂停/继续/删除。
 * 暂停/取消/失败后已下载分片保留，继续/重试自动断点续传。
 * 同时最多 [MAX_CONCURRENT] 集在实际下载，其余排队（状态仍显示进行中/准备中）。
 */
object CacheManager {

    enum class State { RUNNING, PAUSED, DONE, FAILED }

    /** 一个下载任务（DONE 后出队；PAUSED/FAILED 保留供继续/重试） */
    class Task(
        val key: String,
        val srcKey: String,
        val vodId: Int,
        val sid: Int,
        val nid: Int,
        val title: String,
        val cover: String,
        val episodeName: String,
    ) {
        @Volatile var done = 0
        @Volatile var total = 0
        @Volatile var state = State.RUNNING
        @Volatile var error: String? = null
        @Volatile var pauseRequested = false   // 协程取消时区分"暂停"与"真取消"
        val progressPct: Int get() = if (total <= 0) 0 else done * 100 / total
    }

    private const val MAX_CONCURRENT = 2

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val tasks = ConcurrentHashMap<String, Task>()
    private val gate = Semaphore(MAX_CONCURRENT)   // 限制同时实际下载的集数
    private val main = Handler(Looper.getMainLooper())
    private val listeners = mutableListOf<() -> Unit>()
    private val lastTick = java.util.concurrent.atomic.AtomicLong(0)

    fun keyOf(srcKey: String, vodId: Int, sid: Int, nid: Int) = "${srcKey}_${vodId}_${sid}_${nid}"

    /** UI 监听（回调已在主线程）：进度变化/状态切换时触发 */
    fun addListener(l: () -> Unit) { synchronized(listeners) { listeners.add(l) } }
    fun removeListener(l: () -> Unit) { synchronized(listeners) { listeners.remove(l) } }

    /**
     * 通知 UI 刷新。进度回调触发频繁（每分片一次），节流到 ≥300ms 一次，
     * 否则列表整帧重建会吞掉用户的按钮点击（按下时 ViewHolder 被回收）。
     * 状态切换（暂停/完成/失败）必须立即送达，用 force。
     */
    private fun notifyUi(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (force) {
            lastTick.set(now)
        } else {
            val last = lastTick.get()
            if (now - last < 300) return
            if (!lastTick.compareAndSet(last, now)) return
        }
        main.post {
            synchronized(listeners) { listeners.toList() }.forEach { it() }
        }
    }

    /** @return null=该集已在队列中（或已完成缓存），否则返回新建任务 */
    fun enqueue(
        ctx: Context,
        srcKey: String, vodId: Int, sid: Int, nid: Int,
        title: String, cover: String, episodeName: String,
    ): Task? {
        val key = keyOf(srcKey, vodId, sid, nid)
        if (tasks.containsKey(key)) return null
        val t = Task(key, srcKey, vodId, sid, nid, title, cover, episodeName)
        tasks[key] = t
        launchTask(ctx.applicationContext, t)
        notifyUi(force = true)
        return t
    }

    /** 启动/恢复一个任务的下载协程 */
    private fun launchTask(appCtx: Context, t: Task) {
        jobs[t.key] = scope.launch {
            t.pauseRequested = false
            t.state = State.RUNNING
            t.error = null
            notifyUi(force = true)
            try {
                gate.acquire()
                try {
                    HlsDownloader.download(
                        appCtx, t.srcKey, t.vodId, t.sid, t.nid, t.title, t.cover, t.episodeName,
                    ) { done, total ->
                        t.done = done; t.total = total
                        notifyUi()
                    }
                    // 完成：记录由 HlsDownloader 写入 DownloadStore，任务出队
                    t.state = State.DONE
                    tasks.remove(t.key)
                } finally {
                    gate.release()
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                // 暂停：保留任务等继续；真取消/删除：出队。两种已下载分片均保留
                if (t.pauseRequested) t.state = State.PAUSED else tasks.remove(t.key)
            } catch (e: Exception) {
                t.state = State.FAILED
                t.error = e.message
            }
            jobs.remove(t.key)
            notifyUi(force = true)
        }
    }

    /** 暂停下载（分片保留，可继续） */
    fun pause(key: String) {
        tasks[key]?.let { t ->
            if (t.state == State.RUNNING) {
                t.pauseRequested = true
                jobs.remove(key)?.cancel()
            }
        }
        notifyUi(force = true)
    }

    /** 继续下载（仅 PAUSED/FAILED 任务），断点续传 */
    fun resume(ctx: Context, key: String): Task? {
        val t = tasks[key] ?: return null
        if (t.state != State.PAUSED && t.state != State.FAILED) return null
        launchTask(ctx.applicationContext, t)
        notifyUi(force = true)
        return t
    }

    /** 删除任务：取消下载 + 删缓存目录与记录 */
    fun delete(ctx: Context, key: String) {
        val t = tasks.remove(key)
        jobs.remove(key)?.cancel()
        if (t != null) {
            DownloadStore.dirOf(ctx.applicationContext, t.srcKey, t.vodId, t.sid, t.nid, t.title)
                .deleteRecursively()
        }
        notifyUi(force = true)
    }

    /** 当前队列（进行中 → 失败 → 已暂停），按优先级排序 */
    fun all(): List<Task> = tasks.values.sortedByDescending {
        when (it.state) { State.RUNNING -> 2; State.FAILED -> 1; else -> 0 }
    }

    fun isRunning(key: String): Boolean = tasks[key]?.state == State.RUNNING

    /** 是否有任务进行中（含排队中） */
    fun hasActive(): Boolean = tasks.values.any { it.state == State.RUNNING }
}
