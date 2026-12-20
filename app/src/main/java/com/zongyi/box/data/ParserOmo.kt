package com.zongyi.box.data

import com.zongyi.jsoup.Jsoup
import com.zongyi.jsoup.nodes.Document
import com.zongyi.jsoup.nodes.Element
import java.net.URLDecoder
import java.util.regex.Pattern

/**
 * Omofun动漫（www.omofuna.com，苹果CMS the4/stui 模板）解析器。
 *
 * 站点特点（与既有 vr/vod 模板的差异）：
 * - 详情 ID 是 16 位 hex hash（/anime/{hash}.html），非数字 → 经 [HashId] 映射为 Int。
 * - 播放页 player_aaaa 的 encrypt=1 实为 URL percent 编码（%68%74...，含 %uXXXX 中文），
 *   不是 Base64 → 用 [decodeOmoUrl] 专用解码。
 * - 列表卡片类名混淆（daFJ_*），故只用稳定属性（href / title / data-original）解析。
 * - 线路/分集、元信息用 the4 模板固定语义类名（channel-tab / playlistN / p.data）。
 *
 * URL 结构：
 * - 首页 /
 * - 分类 /type/{cat}.html，翻页 /type/{cat}-{page}.html（page 从 1 起）
 *   注：/show/ 与 /search/ 页面是 JS 渲染空壳，服务端直取无内容，故分类走 /type/。
 * - 详情 /anime/{hash}.html
 * - 播放 /anime/{hash}/play/{sid}/{nid}.html
 * - 搜索：站点 /search/ 需 JS 渲染，服务端无内容 → 不支持（恒空）
 */
object ParserOmo {

    private val BASE: String get() = Src.OMO.base

    // ---------- URL 构造（hash 由 HashId 反查）----------

    /** 由 Int id 还原 hash；未注册时返回空串（调用方需容错） */
    private fun hashOf(id: Int): String = HashId.hashOf(id)

    fun detailUrl(id: Int) = "$BASE/anime/${hashOf(id)}.html"
    fun playUrl(id: Int, sid: Int, nid: Int) = "$BASE/anime/${hashOf(id)}/play/$sid/$nid.html"

    fun categoryUrl(cat: Int, page: Int = 1): String =
        if (page <= 1) "$BASE/type/$cat.html" else "$BASE/type/$cat-$page.html"

    fun searchUrl(kw: String): String = "$BASE/search/$kw-------------.html"

    // ---------- URL 编解码 ----------

    private val UXXXX = Pattern.compile("%u([0-9a-fA-F]{4})")

    /**
     * 解码 omofuna 播放地址：%uXXXX（UTF-16 码元）转 UTF-8 percent 编码后再 URLDecoder。
     * 例：%u7B2C%30%31%u96C6 → 第01集。已是明文 http 则原样返回。
     */
    fun decodeOmoUrl(raw: String): String {
        if (raw.isBlank()) return raw
        if (raw.startsWith("http://") || raw.startsWith("https://")) return raw
        val converted = UXXXX.matcher(raw).replaceAll { m ->
            val cp = m.group(1).toInt(16)
            Character.toChars(cp).joinToString("") { c ->
                c.toString().toByteArray(Charsets.UTF_8)
                    .joinToString("") { b -> "%%%02X".format(b.toInt() and 0xff) }
            }
        }
        return runCatching { URLDecoder.decode(converted, "UTF-8") }.getOrDefault(raw)
    }

    // ---------- 通用条目 ----------

    private fun itemFrom(a: Element): VodItem? {
        val href = a.attr("href")
        val m = Regex("/anime/([a-f0-9]{24})\\.html").find(href) ?: return null
        val hash = m.groupValues[1]
        val title = a.attr("title").ifBlank { a.text() }.trim()
        if (title.isBlank()) return null
        // 封面：data-original 懒加载，其次 style background url
        var cover = a.attr("data-original").ifBlank { a.attr("data-src") }
        if (cover.isBlank()) {
            val style = a.attr("style")
            Regex("url\\((['\"]?)([^'\")]+)\\1\\)").find(style)?.let { cover = it.groupValues[2] }
        }
        return VodItem(
            id = HashId.idOf(hash),
            title = title,
            cover = fixCover(cover),
            remark = a.selectFirst("span:not(.hidden-xs)")?.text()?.trim().orEmpty(),
            src = Src.OMO.key,
        )
    }

    private fun fixCover(u: String): String = when {
        u.isBlank() -> ""
        u.startsWith("http") -> u.replace("//upload", "/upload") // 站点有 as.cfhls.top//upload 双斜杠
        u.startsWith("//") -> "https:$u"
        u.startsWith("/") -> BASE + u
        else -> "$BASE/$u"
    }

    private fun parseItems(root: Element): List<VodItem> =
        root.select("a[href^=/anime/][title]").mapNotNull(::itemFrom)

    // ---------- 首页 ----------

    fun parseHome(html: String): HomeData {
        val doc = Jsoup.parse(html)
        val sections = mutableListOf<Section>()
        // 版块：h3 标题 + 紧随其后的 ul 列表
        doc.select("h3").forEach { h3 ->
            val name = h3.text().trim()
            if (name.isEmpty() || name == "播放地址") return@forEach
            val ul = h3.nextElementSibling()?.takeIf { it.tagName() == "ul" }
                ?: h3.parent()?.nextElementSibling()?.selectFirst("ul") ?: return@forEach
            val items = parseItems(ul).distinctBy { it.id }.take(30)
            if (items.isNotEmpty()) sections.add(Section(name, items))
        }
        // banner：a[href^=/anime/] 且 class 含 banner（语义类名，较稳定）
        val banner = doc.select("a[href^=/anime/].banner").mapNotNull(::itemFrom).distinctBy { it.id }
        return HomeData(banner, sections)
    }

    // ---------- 分类 / 搜索 ----------

    fun parsePage(html: String, page: Int): PageData {
        val doc = Jsoup.parse(html)
        val items = parseItems(doc).distinctBy { it.id }
        // 总页数：/type/{cat}-{N}.html 链接取最大 N
        var total = page
        Regex("/type/\\d+-(\\d+)\\.html").findAll(doc.html()).forEach {
            val n = it.groupValues[1].toIntOrNull() ?: return@forEach
            if (n > total) total = n
        }
        return PageData(items, page, if (items.isEmpty()) 1 else total)
    }

    /** 站点 /search/ 为 JS 渲染空壳，服务端直取无内容 → 恒视为空，不发起无效请求 */
    fun isSearchEmpty(html: String): Boolean = true

    // ---------- 详情 ----------

    fun parseDetail(html: String, id: Int): VodDetail {
        val doc = Jsoup.parse(html)
        val title = doc.selectFirst("h1.title")?.text()?.trim().orEmpty()
        val cover = fixCover(
            doc.selectFirst("a[data-original]")?.attr("data-original")?.ifBlank { null }
                ?: doc.selectFirst("[data-original]")?.attr("data-original").orEmpty()
        )
        var cls = ""; var area = ""; var year = ""; var status = ""
        var director = ""; var actors = ""; var intro = ""; var update = ""
        doc.select("p.data").forEach { p ->
            val t = p.text()
            when {
                t.startsWith("类型") -> cls = t.substringAfter("：").substringBefore("/").trim()
                t.startsWith("地区") -> area = t.substringAfter("：").substringBefore("/").trim()
                t.startsWith("年份") -> year = t.substringAfter("：").substringBefore("/").trim()
                t.startsWith("状态") -> status = t.substringAfter("：").trim()
                t.startsWith("导演") -> director = p.select("a").joinToString(",") { it.text().trim() }
                t.startsWith("声优") || t.startsWith("主演") -> actors = p.select("a").joinToString(",") { it.text().trim() }
                t.startsWith("更新") -> update = t.substringAfter("：").trim()
            }
        }
        intro = doc.selectFirst("p.desc .detail-content")?.text()?.trim()
            ?: doc.selectFirst("p.desc .detail-sketch")?.text()?.trim()
            ?: doc.selectFirst("p.desc")?.text()?.removePrefix("简介：")?.trim().orEmpty()

        // 线路 tab：channel-tab 内 a[href=#playlistN]
        val tabNames = HashMap<String, String>()
        doc.select(".channel-tab a[href^=#playlist]").forEach { a ->
            tabNames[a.attr("href")] = a.text().trim()
        }
        // 分集：#playlistN 内 /anime/{hash}/play/{sid}/{nid}.html
        val epRe = Regex("/anime/[a-f0-9]{24}/play/(\\d+)/(\\d+)\\.html")
        val bySid = LinkedHashMap<Int, LinkedHashMap<Int, String>>()
        doc.select("div[id^=playlist]").forEach { box ->
            val name = tabNames["#" + box.id()] ?: "线路"
            box.select("a[href^=/anime/]").forEach { a ->
                val m = epRe.find(a.attr("href")) ?: return@forEach
                val sid = m.groupValues[1].toInt()
                val nid = m.groupValues[2].toInt()
                val epName = a.attr("title").ifBlank { a.text() }.trim().ifBlank { "第${nid}集" }
                val eps = bySid.getOrPut(sid) { LinkedHashMap() }
                if (!eps.containsKey(nid)) {
                    eps[nid] = if (eps.isEmpty()) "$name · $epName" else epName
                }
            }
        }
        val sources = bySid.map { (sid, eps) ->
            Source(sid, tabNames.values.firstOrNull().orEmpty().ifBlank { "线路$sid" },
                eps.entries.sortedBy { it.key }.map { Episode(it.key, it.value) })
        }
        return VodDetail(
            id = id, title = title, cover = cover,
            remark = status.ifBlank { update },
            alias = cls, director = director, actors = actors,
            status = listOf(year, area, status, update).filter { it.isNotBlank() }.joinToString(" · "),
            intro = intro, sources = sources,
        )
    }

    // ---------- 播放页 ----------

    /** player_aaaa JSON（复用 Parser 的解析）→ StreamInfo，encrypt=1 用专用 URL 解码 */
    fun parsePlayPage(html: String, nid: Int): StreamInfo? {
        val pd = Parser.parsePlayerData(html) ?: return null
        val url = if (pd.encrypt == 1) decodeOmoUrl(pd.url) else Parser.decodeStreamUrl(pd.url, pd.encrypt)
        if (!url.startsWith("http")) return null
        fun nidOf(link: String): Int? =
            Regex("/anime/[a-f0-9]{24}/play/\\d+/(\\d+)\\.html").find(link)?.groupValues?.get(1)?.toIntOrNull()
        return StreamInfo(
            url = url,
            from = pd.from,
            nid = nid,
            prevNid = pd.linkPre.takeIf { it.isNotBlank() }?.let(::nidOf),
            nextNid = pd.linkNext.takeIf { it.isNotBlank() }?.let(::nidOf),
        )
    }
}
