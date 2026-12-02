package com.zongyi.box.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * 全局缓存下载队列（App 单例，独立于任何页面生命周期）。
 *
 * 播放页点「缓存」只是入队，下载在后台协程继续，用户可退出播放页随意浏览；
 * 「我的-缓存」页实时展示进度，可取消/重试。
 * 取消或失败后已下载分片保留，重试自动断点续传。
 */
object CacheManager {

    enum class State { RUNNING, DONE, FAILED }

    /** 一个下载任务（RUNNING/DONE 后从队列移除，FAILED 保留供重试） */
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
        val progressPct: Int get() = if (total <= 0) 0 else done * 100 / total
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val tasks = ConcurrentHashMap<String, Task>()
    private val main = Handler(Looper.getMainLooper())
    private val listeners = mutableListOf<() -> Unit>()

    fun keyOf(srcKey: String, vodId: Int, sid: Int, nid: Int) = "${srcKey}_${vodId}_${sid}_${nid}"

    /** UI 监听（回调已在主线程）：进度变化/状态切换时触发 */
    fun addListener(l: () -> Unit) { synchronized(listeners) { listeners.add(l) } }
    fun removeListener(l: () -> Unit) { synchronized(listeners) { listeners.remove(l) } }

    private fun notifyUi() = main.post {
        synchronized(listeners) { listeners.toList() }.forEach { it() }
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
        val appCtx = ctx.applicationContext
        jobs[key] = scope.launch {
            try {
                HlsDownloader.download(
                    appCtx, srcKey, vodId, sid, nid, title, cover, episodeName,
                ) { done, total ->
                    t.done = done; t.total = total
                    notifyUi()
                }
                // 完成：记录由 HlsDownloader 写入 DownloadStore，任务出队
                t.state = State.DONE
                tasks.remove(key)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                // 用户取消：任务出队（分片保留，重试即续传）
                tasks.remove(key)
            } catch (e: Exception) {
                t.state = State.FAILED
                t.error = e.message
            }
            jobs.remove(key)
            notifyUi()
        }
        notifyUi()
        return t
    }

    /** 取消下载（分片保留） */
    fun cancel(key: String) {
        tasks.remove(key)
        jobs.remove(key)?.cancel()
        notifyUi()
    }

    /** 重试失败任务：复用原任务信息重新入队（断点续传） */
    fun retry(ctx: Context, key: String): Task? {
        val old = tasks[key] ?: return null
        tasks.remove(key)
        return enqueue(ctx, old.srcKey, old.vodId, old.sid, old.nid, old.title, old.cover, old.episodeName)
    }

    /** 当前队列（进行中 + 失败待重试），进行中在前 */
    fun all(): List<Task> = tasks.values.sortedByDescending { it.state == State.RUNNING }

    fun isRunning(key: String): Boolean = tasks[key]?.state == State.RUNNING

    /** 是否有任务进行中（含刚入队还没起协程） */
    fun hasActive(): Boolean = tasks.values.any { it.state == State.RUNNING }
}
