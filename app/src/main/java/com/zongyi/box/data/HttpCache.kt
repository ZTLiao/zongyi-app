package com.zongyi.box.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * 页面 HTML 文件级缓存（cacheDir/http）。
 *
 * 策略：
 * - 网络请求【成功】时写入（getHtml 内联保存，已在 IO 线程）
 * - 网络请求【失败/超时】时回读历史缓存，保证界面有数据、App 不崩
 * - init 时清理 7 天前的过期缓存；总容量超限按最旧优先淘汰
 */
object HttpCache {

    private const val MAX_FILES = 60
    private const val TTL_MS = 7 * 24 * 3600 * 1000L

    private lateinit var dir: File

    fun init(context: Context) {
        dir = File(context.cacheDir, "http").apply { mkdirs() }
        // 过期清理涉及目录遍历 + 多次删除，放后台线程执行，不拖慢 App 启动主线程
        Thread {
            val cutoff = System.currentTimeMillis() - TTL_MS
            dir.listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
        }.start()
    }

    private fun key(url: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(url.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** 网络失败时回读历史缓存；无缓存返回 null（由调用方决定是否向上抛） */
    suspend fun load(url: String): String? = withContext(Dispatchers.IO) {
        if (!::dir.isInitialized) return@withContext null
        val f = File(dir, key(url))
        try {
            if (f.exists() && f.length() > 0) f.readText() else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 新鲜缓存直读（stale-while-revalidate 的"立即返回旧数据"路径）：
     * 缓存文件在 maxAgeMs 内写入过 → 直接返回内容跳过网络，页面秒开。
     */
    suspend fun loadFresh(url: String, maxAgeMs: Long): String? = withContext(Dispatchers.IO) {
        if (!::dir.isInitialized || maxAgeMs <= 0) return@withContext null
        val f = File(dir, key(url))
        try {
            if (f.exists() && f.length() > 0 &&
                System.currentTimeMillis() - f.lastModified() <= maxAgeMs
            ) f.readText() else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 加载指定 URL 集合的缓存内容（用于本地搜索兜底：站点在线搜索被验证码拦截时，
     * 从已缓存的首页/分类页里过滤）。返回 url->html 的命中项。
     */
    suspend fun loadAll(urls: List<String>): Map<String, String> = withContext(Dispatchers.IO) {
        if (!::dir.isInitialized) return@withContext emptyMap()
        val out = LinkedHashMap<String, String>()
        urls.forEach { url ->
            try {
                val f = File(dir, key(url))
                if (f.exists() && f.length() > 0) out[url] = f.readText()
            } catch (_: Exception) {
                // 单条失败不影响其它
            }
        }
        out
    }

    /** 请求成功后写入（调用方保证已在 IO 线程），超限时按最旧淘汰 */
    fun save(url: String, html: String) {
        if (!::dir.isInitialized) return
        try {
            val files = (dir.listFiles() ?: return).toMutableList()
            files.sortBy { it.lastModified() }
            while (files.size >= MAX_FILES) files.removeAt(0).delete()
            File(dir, key(url)).writeText(html)
        } catch (_: Exception) {
            // 缓存写失败不影响主流程
        }
    }
}
