package com.zongyi.box.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

/**
 * 缓存下载记录（Gson + 文件，与 Store 同款轻量方案）。
 *
 * 每条记录对应一集的本地缓存目录（内含 local.m3u8 播放列表 + 全部分片），
 * 删除记录时同步删除目录。
 */
object DownloadStore {

    /** 一集的缓存记录 */
    data class DownloadEntry(
        val srcKey: String,      // 来源站标识
        val vodId: Int,
        val sid: Int,            // 线路 id
        val nid: Int,            // 集 id
        val title: String,       // 片名
        val cover: String,
        val episodeName: String, // 集名
        val dir: String,         // 缓存目录绝对路径（含 local.m3u8）
        val sizeBytes: Long,     // 缓存总大小
        val createdAt: Long
    )

    private const val FILE = "downloads.json"
    private val gson = Gson()

    /** 缓存目录：filesDir/videos/<片名>/<key>/ —— 同一部剧的多集收进同一片名文件夹 */
    fun dirOf(
        ctx: Context,
        srcKey: String, vodId: Int, sid: Int, nid: Int,
        title: String = "",
    ): File {
        val key = "${srcKey}_${vodId}_${sid}_${nid}"
        val showDir = sanitizeDirName(title.ifBlank { "未命名" })
        return File(File(File(ctx.filesDir, "videos"), showDir), key)
    }

    /** 目录名清洗：替换文件系统非法字符，去掉首尾空白与点 */
    private fun sanitizeDirName(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().trim('.').ifBlank { "未命名" }

    /** 播放列表文件（缓存完成的标志） */
    fun playlistOf(dir: File): File = File(dir, "local.m3u8")

    fun list(ctx: Context): MutableList<DownloadEntry> = runCatching {
        val text = ctx.filesDir.resolve(FILE).takeIf { it.exists() }?.readText()
        if (text.isNullOrBlank()) mutableListOf()
        else gson.fromJson<MutableList<DownloadEntry>>(
            text, TypeToken.getParameterized(MutableList::class.java, DownloadEntry::class.java).type
        )
    }.getOrDefault(mutableListOf())

    fun find(ctx: Context, srcKey: String, vodId: Int, sid: Int, nid: Int): DownloadEntry? =
        list(ctx).firstOrNull {
            it.srcKey == srcKey && it.vodId == vodId && it.sid == sid && it.nid == nid
        }

    /** 该集是否已缓存完成（记录存在且播放列表在） */
    fun isDownloaded(ctx: Context, srcKey: String, vodId: Int, sid: Int, nid: Int): Boolean {
        val e = find(ctx, srcKey, vodId, sid, nid) ?: return false
        return playlistOf(File(e.dir)).exists()
    }

    /** 新增/更新记录（同一集去重置顶） */
    fun save(ctx: Context, entry: DownloadEntry) {
        val l = list(ctx)
        l.removeAll {
            it.srcKey == entry.srcKey && it.vodId == entry.vodId &&
                it.sid == entry.sid && it.nid == entry.nid
        }
        l.add(0, entry)
        write(ctx, l)
    }

    /** 删除记录并清掉缓存目录 */
    fun remove(ctx: Context, entry: DownloadEntry) {
        val l = list(ctx)
        l.removeAll {
            it.srcKey == entry.srcKey && it.vodId == entry.vodId &&
                it.sid == entry.sid && it.nid == entry.nid
        }
        write(ctx, l)
        File(entry.dir).deleteRecursively()
    }

    /** 清空全部缓存 */
    fun clearAll(ctx: Context) {
        val l = list(ctx)
        l.forEach { File(it.dir).deleteRecursively() }
        write(ctx, mutableListOf())
    }

    private fun write(ctx: Context, l: List<DownloadEntry>) {
        runCatching { ctx.filesDir.resolve(FILE).writeText(gson.toJson(l)) }
    }
}
