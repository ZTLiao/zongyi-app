package com.zongyi.box

import com.zongyi.box.data.M3u8Filter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 对抗性审查回归：针对广告漏网 / 正片误删的边界场景。
 * 每个用例都来自对四层判定的反例推演，用于验证过滤器不会"帮倒忙"。
 */
class M3u8FilterAdversarialTest {

    private val baseUrl = "https://v.lzcdn28.com/20261110/18054_91fd082b/2000k/hls/index.m3u8"

    private fun content(i: Int) = "7ed192c0984000%03d.ts".format(i)

    /** P0-1: 前贴片 + 后贴片广告覆盖首尾，L4 旧逻辑会把正片全删、只剩广告 */
    @Test
    fun p0_frontAndTailAds_notDeleteContent() {
        val text = buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-TARGETDURATION:8")
            repeat(5) { i -> appendLine("#EXTINF:4,"); appendLine("https://ads.example.net/x/a0$i.ts") }
            repeat(10) { i -> appendLine("#EXTINF:4.0,"); appendLine(content(i)) }
            repeat(5) { i -> appendLine("#EXTINF:4,"); appendLine("https://ads.example.net/x/a1$i.ts") }
            appendLine("#EXT-X-ENDLIST")
        }
        val r = M3u8Filter.clean(text, baseUrl)!!
        val kept = r.cleaned.lines().filter { it.endsWith(".ts") }
        assertEquals(10, kept.size)
        assertTrue(kept.all { it.contains("7ed192c0984000") })
        assertFalse(r.cleaned.contains("ads.example.net"))
    }

    /** P0-2: 尾部 6 片广告 / 10 片正片，旧 L2 区间超长跳过 + L3 2 倍规则不满足 → 漏网 */
    @Test
    fun p0_tailAdsSixOfSixteen_isRemoved() {
        val text = buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-TARGETDURATION:8")
            repeat(10) { i -> appendLine("#EXTINF:4.0,"); appendLine(content(i)) }
            appendLine("#EXT-X-DISCONTINUITY")
            repeat(6) { i -> appendLine("#EXTINF:4,"); appendLine("https://ads.example.net/x/b0$i.ts") }
            appendLine("#EXT-X-DISCONTINUITY")
            appendLine("#EXT-X-ENDLIST")
        }
        val r = M3u8Filter.clean(text, baseUrl)!!
        assertEquals(6, r.removedSegments)
        assertEquals(10, r.cleaned.lines().count { it.endsWith(".ts") })
        assertFalse(r.cleaned.contains("ads.example.net"))
    }

    /** P1-5: 正片内部合法码率切换（文件名家族不同），不能被 L2 家族差异误删 */
    @Test
    fun p1_legitBitrateSwitch_notRemoved() {
        val text = buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-TARGETDURATION:8")
            repeat(6) { i -> appendLine("#EXTINF:4.0,"); appendLine(content(i)) }
            appendLine("#EXT-X-DISCONTINUITY")
            repeat(4) { i -> appendLine("#EXTINF:4.0,"); appendLine("88aabbccdd%06d.ts".format(i)) }
            appendLine("#EXT-X-DISCONTINUITY")
            repeat(2) { i -> appendLine("#EXTINF:4.0,"); appendLine(content(i + 6)) }
            appendLine("#EXT-X-ENDLIST")
        }
        assertNull(M3u8Filter.clean(text, baseUrl))
    }

    /** P1-8: 正片来自多个 CDN 域名交替，不能把少数域名当广告删掉 */
    @Test
    fun p1_multiCdnContent_notRemoved() {
        val text = buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-TARGETDURATION:8")
            repeat(13) { i ->
                val cdn = when (i % 3) { 0 -> "cdn-a"; 1 -> "cdn-b"; else -> "cdn-c" }
                appendLine("#EXTINF:4.0,")
                appendLine("https://$cdn.example.com/v/s%03d.ts".format(i))
            }
            appendLine("#EXT-X-ENDLIST")
        }
        // 首尾同属 cdn-a，旧 L4 会误判 cdn-a 为正片并删掉 8 片合法正片
        assertNull(M3u8Filter.clean(text, baseUrl))
    }

    /** P2-10: BOM 开头的 m3u8 不能被头部检查早退 */
    @Test
    fun p2_bomHeader_isParsed() {
        val body = buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-TARGETDURATION:8")
            repeat(8) { i -> appendLine("#EXTINF:4.0,"); appendLine(content(i)) }
            appendLine("#EXT-X-DISCONTINUITY")
            appendLine("# ppvod-ad-injected v1")
            repeat(2) { i -> appendLine("#EXTINF:4,"); appendLine("https://ads.example.net/x/z$i.ts") }
            appendLine("#EXT-X-DISCONTINUITY")
            appendLine("#EXT-X-ENDLIST")
        }
        val r = M3u8Filter.clean("\uFEFF$body", baseUrl)
        assertNotNull(r)
        assertEquals(2, r!!.removedSegments)
    }

    /** P2-11: 纯前贴片（只有开区间 DISCONTINUITY）应被剔除 */
    @Test
    fun p2_frontAdOnlyDisc_isRemoved() {
        val text = buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-TARGETDURATION:8")
            appendLine("#EXT-X-DISCONTINUITY")
            repeat(5) { i -> appendLine("#EXTINF:4,"); appendLine("https://ads.example.net/x/p0$i.ts") }
            repeat(10) { i -> appendLine("#EXTINF:4.0,"); appendLine(content(i)) }
            appendLine("#EXT-X-ENDLIST")
        }
        val r = M3u8Filter.clean(text, baseUrl)!!
        assertEquals(5, r.removedSegments)
        assertTrue(r.cleaned.lines().filter { it.endsWith(".ts") }.all { it.contains("7ed192c0984000") })
    }

    /** P1-7: 删广告块时不能把后续正片依赖的 EXT-X-KEY 一起删掉 */
    @Test
    fun p1_keyTagPreservedForFollowingContent() {
        val text = buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-TARGETDURATION:8")
            appendLine("#EXT-X-KEY:METHOD=AES-128,URI=\"key1.bin\"")
            repeat(4) { i -> appendLine("#EXTINF:4.0,"); appendLine(content(i)) }
            appendLine("#EXT-X-DISCONTINUITY")
            appendLine("#EXT-X-KEY:METHOD=AES-128,URI=\"adkey.bin\"")
            appendLine("# 广告")
            repeat(2) { i -> appendLine("#EXTINF:4,"); appendLine("https://ads.example.net/x/k$i.ts") }
            appendLine("#EXT-X-DISCONTINUITY")
            repeat(6) { i -> appendLine("#EXTINF:4.0,"); appendLine(content(i + 4)) }
            appendLine("#EXT-X-ENDLIST")
        }
        val r = M3u8Filter.clean(text, baseUrl)!!
        assertEquals(2, r.removedSegments)
        // 广告块携带的 adkey.bin 是后续正片的解密钥匙，必须保留下来
        assertTrue(r.cleaned.contains("adkey.bin"))
        assertFalse(r.cleaned.contains("ads.example.net"))
    }
}
