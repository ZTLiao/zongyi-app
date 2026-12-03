package com.zongyi.box.data

import java.net.URI

/**
 * m3u8 播放列表广告过滤器。
 *
 * 站点 CDN 会在正片分片中插入博彩/推广广告块：常见形态是
 * "# ppvod-ad-injected v1" / "# 广告" 注释 + 成对 #EXT-X-DISCONTINUITY 包裹，
 * 广告分片可能来自不同域名/目录，也可能与正片同目录、只靠 URL 关键字区分。
 *
 * 判定策略（强信号优先，弱信号保底，误杀优先于漏网）：
 *  1. 显式标记：广告注释、分片 URL 关键字（/ad/ /promo/ /gg/ ppvod-ad 等）。
 *  2. 结构特征：DISCONTINUITY 区间内有强信号、或区间内来源与两侧都不同 → 整块剔除。
 *  3. 来源指纹：按 host + 目录前缀的【最长连续段】认定正片，比单纯的"多数派"
 *     更能抵抗前贴片+后贴片广告反超、多 CDN 正片交替等反例。
 *  4. 合理性校验：若被删分片的连续段比保留分片的连续段还长，判定不可靠 → 放弃过滤。
 *
 * 解析采用 pendingTags 模型：#EXTINF/KEY/MAP 等标签归属其后的分片，
 * 重组时补齐 KEY/MAP 状态，避免删掉广告块导致后续正片无法解密。
 */
object M3u8Filter {

    /** 过滤结果：cleaned 为过滤后的播放列表全文 */
    data class Result(val cleaned: String, val removedSegments: Int) {
        val hadAds get() = removedSegments > 0
    }

    /** 一个分片块：分片前标签 + 地址 + 来源指纹 */
    private class Block {
        val tags = mutableListOf<String>()
        var discBefore = false
        var uri: String = ""
        var identity: String? = null
        var markedByComment = false

        val keywordAd: Boolean get() = isAdKeyword(uri)
    }

    /**
     * 清理媒体播放列表。
     * @return null 表示无需过滤（无广告 / master 列表 / 非法内容 / 判定不可靠），调用方可直接播放原始地址
     */
    fun clean(text: String, baseUrl: String): Result? {
        // BOM / 前导空格统一清理，避免头部检查早退（解析循环原本 trim，两处不一致）
        val lines = text.lines().map { it.trimStart('\uFEFF').trim() }
        if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) return null
        if (!lines.any { it.startsWith("#EXTM3U") }) return null

        val base = runCatching { URI(baseUrl) }.getOrNull() ?: return null

        // ---------- 解析：标签归属其后的分片（pendingTags 模型） ----------
        val head = mutableListOf<String>()
        val blocks = mutableListOf<Block>()
        var pendingTags = mutableListOf<String>()
        var discPending = false
        var adCommentPending = false

        for (line in lines) {
            if (line.isEmpty()) continue
            when {
                isDiscontinuity(line) -> discPending = true

                line.startsWith("#") -> {
                    if (isAdComment(line)) {
                        // 广告注释作用于紧随其后的分片；若处在 DISCONTINUITY 区间，L2 会扩散到整块
                        adCommentPending = true
                        continue
                    }
                    pendingTags.add(line) // EXTINF / KEY / MAP / ENDLIST ... 归属下一个分片或尾部
                }

                else -> {
                    val b = Block()
                    b.discBefore = discPending
                    discPending = false
                    b.tags.addAll(pendingTags)
                    pendingTags = mutableListOf()
                    b.uri = line
                    b.identity = identityOf(base, line)
                    b.markedByComment = adCommentPending
                    adCommentPending = false
                    blocks.add(b)
                }
            }
        }
        val tail = pendingTags // 最后一个分片之后的标签（EXT-X-ENDLIST 等）

        if (blocks.size < 4) return null

        // ---------- 1. 显式标记 ----------
        val definiteAd = blocks.indices.filter { i ->
            blocks[i].keywordAd || blocks[i].markedByComment
        }.toHashSet()

        // ---------- 2. 结构特征：DISCONTINUITY 区间 ----------
        for ((start, end) in discRegions(blocks)) {
            val size = end - start
            if (size > 8) continue // 广告块通常很短，过长区间不整块剔除
            val hasStrongSignal = (start until end).any { it in definiteAd }
            val insideIds = (start until end).mapNotNull { blocks[it].identity }.toSet()
            // 参考两侧时跳过已判定为广告的块，否则"广告之后的正片区间"会被误判为外部来源
            val leftId = (start - 1 downTo 0).firstOrNull { it !in definiteAd }?.let { blocks[it].identity }
            val rightId = (end until blocks.size).firstOrNull { it !in definiteAd }?.let { blocks[it].identity }
            val refs = listOfNotNull(leftId, rightId)
            // 区间来源与两侧都不同 → 独立的外部广告源
            val foreignSource = insideIds.isNotEmpty() && insideIds.size == 1 &&
                refs.isNotEmpty() && refs.all { it !in insideIds }
            if (hasStrongSignal || foreignSource) {
                for (i in start until end) definiteAd.add(i)
            }
        }

        // ---------- 3. 来源指纹：最长连续段认定正片 ----------
        val candidates = blocks.indices.filter { it !in definiteAd }
        if (candidates.isEmpty()) return null

        val runs = longestRuns(candidates, blocks)
        val sortedRuns = runs.entries.sortedByDescending { it.value }
        val ownIdentity = identityOf(base, base.toString()) // 播放列表自身目录 = 正片最可靠来源
        val reliableMajority = ownIdentity != null && runs[ownIdentity]?.let { it >= 2 } == true
        val majority: String? = when {
            sortedRuns.isEmpty() -> null
            // 自身目录存在于候选中即认定为正片：即使广告数量反超也不会被误认
            reliableMajority -> ownIdentity
            sortedRuns.size == 1 -> sortedRuns[0].key.takeIf { sortedRuns[0].value >= 2 }
            sortedRuns[0].value >= 2 && sortedRuns[0].value > sortedRuns[1].value -> sortedRuns[0].key
            else -> null // 多个来源势均力敌 → 无法可靠判定，宁可不过滤
        }

        val removedIdx = blocks.indices.filter { i ->
            if (i in definiteAd) true
            else majority != null && blocks[i].identity != null && blocks[i].identity != majority
        }.toHashSet()
        if (removedIdx.isEmpty()) return null

        // ---------- 4. 合理性校验：删掉的连续段比保留的还长 → 判定反了，放弃 ----------
        val keptIdx = blocks.indices.filter { it !in removedIdx }
        if (keptIdx.isEmpty()) return null
        val keptMax = longestRuns(keptIdx, blocks).values.maxOrNull() ?: 0
        val removedMax = longestRuns(removedIdx.toList(), blocks).values.maxOrNull() ?: 0
        // 自身目录判定的正片置信度很高，不受此兜底约束（否则广告数量反超时会被误否）
        if (!reliableMajority && removedMax > keptMax) return null

        // ---------- 重组 ----------
        val out = StringBuilder()
        var activeKey: String? = null
        var activeMap: String? = null
        var emittedKey: String? = null
        var emittedMap: String? = null
        fun absorbState(tags: List<String>) {
            tags.forEach {
                when {
                    it.startsWith("#EXT-X-KEY") -> activeKey = it
                    it.startsWith("#EXT-X-MAP") -> activeMap = it
                }
            }
        }
        absorbState(head)

        var lastKeptOriginalIdx = -1
        blocks.forEachIndexed { i, b ->
            absorbState(b.tags) // 广告块引入的 KEY/MAP 也要收集，后续正片可能依赖
            if (i in removedIdx) return@forEachIndexed
            // 广告块引入的 KEY/MAP 可能仍被后续正片依赖，缺失时补齐
            if (activeKey != null && activeKey != emittedKey) {
                out.appendLine(activeKey!!)
                emittedKey = activeKey
            }
            if (activeMap != null && activeMap != emittedMap) {
                out.appendLine(activeMap!!)
                emittedMap = activeMap
            }
            // 块前 DISCONTINUITY 仅当上一保留块与本块原始相邻时保留
            if (b.discBefore && lastKeptOriginalIdx == i - 1) out.appendLine("#EXT-X-DISCONTINUITY")
            b.tags.forEach {
                if (!it.startsWith("#EXT-X-KEY") && !it.startsWith("#EXT-X-MAP")) out.appendLine(it)
            }
            out.appendLine(resolveUri(base, b.uri) ?: b.uri)
            lastKeptOriginalIdx = i
        }
        tail.forEach { out.appendLine(it) }

        return Result(out.toString(), removedIdx.size)
    }

    /** 每个 discBefore 分片开启一个区间，直到下一个 discBefore 分片（或列表末尾） */
    private fun discRegions(blocks: List<Block>): List<Pair<Int, Int>> {
        val out = mutableListOf<Pair<Int, Int>>()
        var start = -1
        blocks.forEachIndexed { i, b ->
            if (b.discBefore) {
                if (start >= 0) out.add(start to i)
                start = i
            }
        }
        if (start >= 0) out.add(start to blocks.size)
        return out
    }

    /** 各 identity 的最长连续段长度——正片通常是列表中连续最长的一段 */
    private fun longestRuns(indices: List<Int>, blocks: List<Block>): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        var curId: String? = null
        var curLen = 0
        for (i in indices) {
            val id = blocks[i].identity
            if (id == null) {
                curId = null
                curLen = 0
                continue
            }
            if (id == curId) curLen++ else { curId = id; curLen = 1 }
            result[id] = maxOf(result[id] ?: 0, curLen)
        }
        return result
    }

    private fun isDiscontinuity(line: String) =
        line.startsWith("#EXT-X-DISCONTINUITY") && !line.startsWith("#EXT-X-DISCONTINUITY-SEQUENCE")

    /** 广告注释标记：ppvod-ad-injected / #AD / #广告 / adbreak 等（标准 EXT 标签除外） */
    private fun isAdComment(line: String): Boolean {
        if (!line.startsWith("#")) return false
        val lower = line.removePrefix("#").trim().lowercase()
        if (lower.isEmpty()) return false
        if (lower.contains("ppvod-ad") || lower.contains("广告") ||
            lower.contains("adbreak") || lower.contains("ad-break") ||
            lower.startsWith("#EXT-X-AD") || lower.contains("-ad-")
        ) return true
        if (line.startsWith("#EXT")) return false
        return lower == "ad" || lower.startsWith("ad-") || lower.startsWith("ad ") ||
            lower.startsWith("promo") || lower.contains("promo")
    }

    /** 分片地址本身带广告特征（只看 path 段，避免 host 里的 ad 误伤） */
    private fun isAdKeyword(uriLine: String): Boolean {
        val lower = uriLine.lowercase()
        if (lower.contains("ppvod-ad") || lower.contains("广告")) return true
        val path = runCatching { URI(uriLine).path ?: "" }.getOrDefault("")
        return path.split('/').any { seg ->
            val s = seg.lowercase()
            s == "ad" || s == "ads" || s == "adv" || s == "promo" || s == "promos" ||
                s == "gg" || s.startsWith("ppvod-ad") || s.startsWith("ad-") || s.endsWith("-ad")
        }
    }

    /** 分片来源指纹：host + 目录前 4 层路径 */
    private fun identityOf(base: URI, uriLine: String): String? {
        val resolved = resolveUri(base, uriLine) ?: return null
        return runCatching {
            val u = URI(resolved)
            val host = u.host ?: return null
            val segs = u.path?.split('/')?.filter { it.isNotBlank() } ?: emptyList()
            val dir = segs.dropLast(1).take(4).joinToString("/")
            "$host/$dir"
        }.getOrNull()
    }

    /** 相对地址 → 绝对地址（基于播放列表 URL）；已是绝对地址则原样返回 */
    fun resolveUri(base: URI, uriLine: String): String? {
        return try {
            if (uriLine.startsWith("http://") || uriLine.startsWith("https://")) uriLine
            else base.resolve(uriLine.trim()).toString()
        } catch (e: Exception) {
            null
        }
    }
}
