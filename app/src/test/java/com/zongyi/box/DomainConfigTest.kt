package com.zongyi.box

import com.zongyi.box.data.SmartDns
import com.zongyi.box.data.Src
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 站源域名 / DoH 配置守护测试。
 *
 * 背景（2026-12 线上故障复盘）：
 * - ijujizy 的 www. / 裸域已 301 到 PC 版 v.ijujizy.com（section.mod 结构），
 *   而解析器只认移动版 vr 模板（li.m-item / section.mod）。故障切换一旦选中
 *   PC 版域名，页面能打开但解析为空，表现为"资源全部访问不了"。
 * - 播放 CDN 从 v.lzcdn28.com 迁移到 v.cdnlz28.com；DNS 污染会让 m3u8/分片
 *   解析到假 IP，表现为"一直转圈/播放失败"，必须由 DoH 兜底。
 *
 * 这些测试锁定配置，防止后续改动把陷阱域名或 CDN 漏掉。
 */
class DomainConfigTest {

    @Test
    fun `juzi_candidates_exclude_pc_version_and_keep_mobile`() {
        // 候选域名每一个都必须是移动版（能解析 vr 模板），且不含 PC 版陷阱域名
        Src.JUZI.bases.forEach { base ->
            assertFalse(
                "JUZI 候选域名不能是 PC 版 v./www./裸域（结构不兼容，会解析为空）: $base",
                base.contains("v.ijujizy.com") || base == "https://www.ijujizy.com" ||
                    base == "https://ijujizy.com" || base == "http://ijujizy.com"
            )
        }
        // 现行移动版落地域名 wap. 必须在候选列表中，保证 m. 不可用时可切换
        assertTrue(
            "JUZI 候选域名应包含移动版 wap.ijujizy.com",
            Src.JUZI.bases.any { it.contains("wap.ijujizy.com") }
        )
    }

    @Test
    fun `doh_first_suffixes_cover_all_content_sites_and_stream_cdn`() {
        val field = SmartDns::class.java.getDeclaredField("dohFirstSuffixes").apply {
            isAccessible = true
        }
        @Suppress("UNCHECKED_CAST")
        val suffixes = field.get(SmartDns) as List<String>

        // 内容站主域
        listOf("ijujizy.com", "5k35.top", "touhaos.top", "monkey-flix.com", "omofuna.com").forEach { domain ->
            assertTrue("DoH 必须覆盖内容站主域: $domain", suffixes.contains(domain))
        }
        // Omofun 图片/静态 CDN
        assertTrue("DoH 必须覆盖 Omofun 图片 CDN: cfhls.top", suffixes.contains("cfhls.top"))
        // 播放 CDN（新旧都要，历史资源可能仍指向旧 CDN；ffzy-plays 为猴影工坊境外 CDN）
        listOf("cdnlz28.com", "lzcdn28.com", "ffzy-plays.com").forEach { domain ->
            assertTrue("DoH 必须覆盖播放 CDN: $domain", suffixes.contains(domain))
        }
        // 封面图域名（如 fffgood.com）不能 DoH 优先：其 DoH A 记录为 0.0.0.0，
        // 强行优先会让封面全裂。此断言防止未来误加。
        assertFalse(
            "封面域名 DoH A 记录为 0.0.0.0，不能加入 DoH 优先列表",
            suffixes.any { it == "fffgood.com" }
        )
    }
}
