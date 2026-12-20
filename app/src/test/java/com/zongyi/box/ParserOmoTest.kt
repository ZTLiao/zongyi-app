package com.zongyi.box

import com.zongyi.box.data.HashId
import com.zongyi.box.data.ParserOmo
import com.zongyi.box.data.Src
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Omofun动漫解析器回归测试。fixtures 为 2026-12 抓取的真实页面快照。
 */
class ParserOmoTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun fixture(name: String) =
        javaClass.getResourceAsStream("/fixtures/$name")!!.readBytes().decodeToString()

    @Before
    fun setUp() {
        HashId.init(File(tmp.root, "hashids.json"))
        // 站点 base 默认 www.omofuna.com（测试只解析 fixtures，不发网络）
        Src.OMO.base = "https://www.omofuna.com"
    }

    @Test
    fun home_parsesBannerAndSections() {
        val home = ParserOmo.parseHome(fixture("omo_home.html"))
        assertTrue("应有 banner", home.banner.isNotEmpty())
        assertTrue("应有版块", home.sections.isNotEmpty())
        val totalItems = home.sections.sumOf { it.items.size }
        assertTrue("版块条目应 > 20", totalItems > 20)
        // 条目 ID 由 hash 映射为 Int，且能反查 hash
        val first = home.sections.first().items.first()
        assertTrue("id 应为有效 Int", first.id > 0 || first.id < 0)
        assertTrue("应能反查 hash", HashId.hashOf(first.id).matches(Regex("[a-f0-9]{24}")))
    }

    @Test
    fun categoryUrl_usesTypePath() {
        assertEquals("https://www.omofuna.com/type/1.html", ParserOmo.categoryUrl(1))
        assertEquals("https://www.omofuna.com/type/1-3.html", ParserOmo.categoryUrl(1, 3))
    }

    @Test
    fun typePage_parsesItemsAndTotalPages() {
        val page = ParserOmo.parsePage(fixture("omo_type1.html"), 1)
        assertTrue("分类页应有条目", page.items.size >= 20)
        assertTrue("应解析出多页", page.totalPages > 1)
    }

    @Test
    fun detail_parsesTitleCoverSourcesAndEpisodes() {
        // 详情页依赖 hash→Int 映射：先注册 fixture 中的 hash
        val hash = "4a58c853c4bc6fc9b1b1f4c8"
        val id = HashId.idOf(hash)
        val d = ParserOmo.parseDetail(fixture("omo_detail.html"), id)
        assertEquals("斗破苍穹 年番", d.title)
        assertTrue("封面应为 http", d.cover.startsWith("http"))
        assertTrue("应有线路", d.sources.isNotEmpty())
        val eps = d.sources.sumOf { it.episodes.size }
        assertTrue("应有分集", eps > 10)
        assertTrue("导演应解析", d.director.isNotBlank())
    }

    @Test
    fun decodeOmoUrl_handlesPercentAndUnicode() {
        val raw = "%68%74%74%70%73%3A%2F%2F%70%2E%62%66%65%64%67%65%31%65%75%32%36%31%32%30%38%2E%63%6F%6D%2F%76%69%64%65%6F%2F%64%6F%75%70%6F%63%61%6E%67%71%69%6F%6E%67%6E%69%61%6E%66%61%6E%2F%u7B2C%30%31%u96C6%2F%69%6E%64%65%78%2E%6D%33%75%38"
        val decoded = ParserOmo.decodeOmoUrl(raw)
        assertTrue("应解出 https", decoded.startsWith("https://"))
        assertTrue("应解出中文集名", decoded.contains("第01集"))
        assertTrue("应解出 m3u8", decoded.endsWith(".m3u8"))
        // 明文 URL 原样返回
        assertEquals("https://x.com/a.m3u8", ParserOmo.decodeOmoUrl("https://x.com/a.m3u8"))
    }

    @Test
    fun playPage_parsesStreamWithDecodedUrl() {
        val hash = "4a58c853c4bc6fc9b1b1f4c8"
        val id = HashId.idOf(hash)
        val info = ParserOmo.parsePlayPage(fixture("omo_play.html"), 1)
        assertTrue("应解析出播放地址", info != null)
        assertTrue("地址应为 m3u8", info!!.url.startsWith("http") && info.url.contains(".m3u8"))
        assertFalse("地址不应残留 %u 编码", info.url.contains("%u"))
        assertEquals(1, info.nid)
    }

    @Test
    fun search_isAlwaysEmptyDueToJsShell() {
        assertTrue(ParserOmo.isSearchEmpty("<html></html>"))
    }
}
