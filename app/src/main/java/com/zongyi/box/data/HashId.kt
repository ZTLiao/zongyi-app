package com.zongyi.box.data

import android.content.Context
import com.google.gson.Gson
import java.io.File

/**
 * 字符串 ID（hash）↔ Int ID 双向映射层。
 *
 * 背景：omofuna（omofuna.com）是苹果CMS 内核，但详情页 ID 是 16 位 hex hash
 * （如 /anime/4a58c853c4bc6fc9b1b1f4c8.html），而 App 全局数据模型使用 Int ID
 * （VodItem.id / VodDetail.id / HistoryEntry.vodId / intent 传参 / 缓存键）。
 * 全量改成 String 会波及所有既有源，风险过高，故用本映射层做最小侵入适配。
 *
 * 方案：
 * - [idOf] 用 hash.hashCode() 得到确定性 Int（同一 hash 恒得同一 id），并注册反向表；
 * - [hashOf] 从内存 + 持久化表反查原始 hash，供 Parser 构造详情/播放 URL；
 * - 映射持久化到 filesDir/data/hashids.json，App 重启后历史/收藏仍能反查 hash。
 *
 * 冲突：16 位 hex 的 hashCode 冲突概率约 1/2^32，可忽略；注册时若已存在不同 hash
 * 则保留先到者（后到者 id 相同会复用，但概率极低）。
 */
object HashId {

    private val gson = Gson()
    /** Int id -> 原始 hash 字符串 */
    private val forward = HashMap<Int, String>()
    private var file: File? = null

    fun init(context: Context) {
        init(File(File(context.filesDir, "data"), "hashids.json"))
    }

    /** 供测试注入具体文件路径 */
    fun init(f: File) {
        file = f
        restore()
    }

    private fun restore() {
        val f = file ?: return
        try {
            if (!f.exists()) return
            val map: Map<*, *> = gson.fromJson(f.readText(), Map::class.java) ?: return
            map.forEach { (k, v) ->
                val id = (k as? String)?.toIntOrNull() ?: return@forEach
                if (v is String && v.isNotBlank() && !forward.containsKey(id)) {
                    forward[id] = v
                }
            }
        } catch (_: Exception) {
            // 坏数据按无记录处理
        }
    }

    private fun persist() {
        val f = file ?: return
        try {
            f.parentFile?.mkdirs()
            f.writeText(gson.toJson(forward))
        } catch (_: Exception) {
            // 写失败不影响主流程（下次同进程内仍有内存映射）
        }
    }

    /** hash → 稳定 Int id，并注册反向映射（解析到 hash 时调用） */
    fun idOf(hash: String): Int {
        if (hash.isBlank()) return -1
        val id = hash.hashCode()
        if (!forward.containsKey(id)) {
            forward[id] = hash
            persist()
        }
        return id
    }

    /** Int id → 原始 hash；未注册返回空串 */
    fun hashOf(id: Int): String = forward[id].orEmpty()

    /** 供测试：清空映射 */
    fun clear() {
        forward.clear()
    }
}
