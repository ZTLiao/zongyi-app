package com.zongyi.box.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.net.URI
import java.util.concurrent.Semaphore

/**
 * m3u8 整集下载器：把当前集的 m3u8 全部分片下载到本地，生成可离线播放的本地播放列表。
 *
 * 流程：取流（复用 SiteApi.stream + prepareStream 的广告过滤结果）→ 解析分片 →
 * 并发下载（4 路，支持断点续传：已下载且非空的分片直接跳过）→
 * 重写播放列表为相对路径分片 → 落盘 local.m3u8 → 记录到 DownloadStore。
 *
 * 本地播放列表内的分片用相对文件名，与 local.m3u8 同目录，
 * ExoPlayer 按播放列表位置自动解析，断网可直接播放。
 * m3u8 含 EXT-X-KEY 加密时同步下载密钥文件并改写 KEY 行，保证加密流离线可播。
 */
object HlsDownloader {

    /** 下载结果 */
    data class Result(
        val dir: File,
        val playlist: File,
        val sizeBytes: Long,
        val segments: Int
    )

    private const val PARALLEL = 4

    /**
     * 下载一集。挂起函数，取消用协程取消（协程作用域 cancel 即可），已下载分片保留可续传。
     * @param onProgress 主线程外回调（调用方自行切主线程）
     */
    suspend fun download(
        ctx: Context,
        srcKey: String, vodId: Int, sid: Int, nid: Int,
        title: String, cover: String, episodeName: String,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Result = withContext(Dispatchers.IO) {
        val src = Src.of(srcKey)
        val stream = SiteApi.stream(src, vodId, sid, nid)
        // 复用广告过滤结果（有广告时已是本地清洗后的播放列表）
        val prepared = SiteApi.prepareStream(stream.url, ctx.cacheDir)

        val playlistText = if (prepared.url.startsWith("file://")) {
            File(prepared.url.removePrefix("file://")).readText()
        } else {
            fetchText(prepared.url)
        }

        // 解析播放列表：master 列表跟进第一个档位（prepareStream 已跟进过则不会走到这里）
        var baseUrl = prepared.url.removePrefix("file://")
        var text = playlistText
        val lines = text.lines().map { it.trimStart('\uFEFF').trim() }
        if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) {
            val base = URI(baseUrl)
            val variant = lines.firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                ?: throw IllegalStateException("master m3u8 无可用档位")
            baseUrl = M3u8Filter.resolveUri(base, variant) ?: baseUrl
            text = fetchText(baseUrl)
            // 兜底分支同样要过滤广告，否则 master 线路会把广告固化进离线缓存
            M3u8Filter.clean(text, baseUrl)?.let { text = it.cleaned }
        }
        downloadMedia(ctx, baseUrl, text, srcKey, vodId, sid, nid, title, cover, episodeName, onProgress)
    }

    private suspend fun downloadMedia(
        ctx: Context,
        baseUrl: String,
        playlistText: String,
        srcKey: String, vodId: Int, sid: Int, nid: Int,
        title: String, cover: String, episodeName: String,
        onProgress: (done: Int, total: Int) -> Unit,
    ): Result = coroutineScope {
        val base = URI(baseUrl)
        val dir = DownloadStore.dirOf(ctx, srcKey, vodId, sid, nid, title)
        dir.mkdirs()

        // ---------- 解析分片与标签 ----------
        // 一个分片块 = 块前标签（KEY/MAP/EXTINF 等）+ 分片地址，重排时保持相对顺序
        data class Seg(val absUrl: String, val localName: String, val tagsBefore: MutableList<String>)

        val head = mutableListOf<String>()   // 首个分片之前的标签（EXTM3U/版本/密钥等）
        val segs = mutableListOf<Seg>()
        var tailEndlist = false
        var discPending = false              // 悬挂的 DISCONTINUITY 标记

        for (raw in playlistText.lines()) {
            val line = raw.trim()
            when {
                line.isEmpty() -> continue
                line.startsWith("#EXT-X-ENDLIST") -> tailEndlist = true
                line.startsWith("#EXT-X-DISCONTINUITY") && !line.startsWith("#EXT-X-DISCONTINUITY-SEQUENCE") ->
                    discPending = true
                line.startsWith("#") -> {
                    val processed = when {
                        line.startsWith("#EXT-X-KEY") || line.startsWith("#EXT-X-MAP") ->
                            localizeAttrib(ctx, dir, line, base)
                        else -> line
                    }
                    if (segs.isEmpty()) head.add(processed)
                    else segs.last().tagsBefore.add(processed)
                }
                else -> {
                    val abs = M3u8Filter.resolveUri(base, line) ?: continue
                    val tags = mutableListOf<String>()
                    if (discPending) {
                        tags.add("#EXT-X-DISCONTINUITY")
                        discPending = false
                    }
                    segs.add(Seg(abs, "seg_%05d.ts".format(segs.size), tags))
                }
            }
        }
        if (segs.isEmpty()) throw IllegalStateException("播放列表无分片，无法缓存")

        // ---------- 并发下载（断点续传：已有且非空跳过） ----------
        val gate = Semaphore(PARALLEL)
        val done = java.util.concurrent.atomic.AtomicInteger(0)
        val total = segs.size
        onProgress(0, total)

        try {
            segs.map { seg ->
                async(Dispatchers.IO) {
                    val f = File(dir, seg.localName)
                    if (!f.exists() || f.length() == 0L) {
                        gate.acquire()
                        try {
                            currentCoroutineContext().ensureActive() // 取消检查
                            fetchToFile(seg.absUrl, f)
                        } finally {
                            gate.release()
                        }
                    }
                    val n = done.incrementAndGet()
                    onProgress(n, total)
                }
            }.awaitAll()
        } catch (ce: CancellationException) {
            throw ce // 已下载分片保留，下次续传
        }

        // ---------- 生成本地播放列表 ----------
        val playlist = DownloadStore.playlistOf(dir)
        val out = StringBuilder()
        head.forEach { out.appendLine(it) }
        segs.forEach { seg ->
            seg.tagsBefore.forEach { out.appendLine(it) }
            out.appendLine(seg.localName)
        }
        if (tailEndlist) out.appendLine("#EXT-X-ENDLIST")
        playlist.writeText(out.toString())

        val size = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
        val entry = DownloadStore.DownloadEntry(
            srcKey = srcKey, vodId = vodId, sid = sid, nid = nid,
            title = title, cover = cover, episodeName = episodeName,
            dir = dir.absolutePath, sizeBytes = size, createdAt = System.currentTimeMillis()
        )
        DownloadStore.save(ctx.applicationContext, entry)
        Result(dir, playlist, size, total)
    }

    /** EXT-X-KEY / EXT-X-MAP 行内的 URI 本地化（其余属性原样保留） */
    private suspend fun localizeAttrib(ctx: Context, dir: File, line: String, base: URI): String {
        val regex = Regex("""URI="([^"]+)"""")
        val m = regex.find(line) ?: return line
        val abs = M3u8Filter.resolveUri(base, m.groupValues[1]) ?: return line
        val f = File(dir, "key_${abs.hashCode().toUInt()}.bin")
        if (!f.exists() || f.length() == 0L) {
            withContext(Dispatchers.IO) { fetchToFile(abs, f) }
        }
        return line.replaceRange(m.range, "URI=\"${f.name}\"")
    }

    private fun fetchText(url: String): String {
        val builder = Request.Builder().url(url)
        BrowserHeaders.media().forEach { (name, value) -> builder.header(name, value) }
        return SiteApi.http.newCall(builder.build()).execute().use { resp ->
            check(resp.isSuccessful) { "HTTP ${resp.code}: $url" }
            resp.body?.string() ?: throw IllegalStateException("空响应: $url")
        }
    }

    private fun fetchToFile(url: String, target: File) {
        val builder = Request.Builder().url(url)
        BrowserHeaders.media().forEach { (name, value) -> builder.header(name, value) }
        SiteApi.http.newCall(builder.build()).execute().use { resp ->
            check(resp.isSuccessful) { "HTTP ${resp.code}: $url" }
            val body = resp.body ?: throw IllegalStateException("空响应: $url")
            val tmp = File(target.parentFile, target.name + ".part")
            tmp.outputStream().use { out -> body.byteStream().copyTo(out, 128 * 1024) }
            if (!tmp.renameTo(target)) {
                // 极少数文件系统 rename 失败，直接落目标文件
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }
}
