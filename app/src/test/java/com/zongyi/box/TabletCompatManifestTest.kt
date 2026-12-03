package com.zongyi.box

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * 守护平板安装兼容性：横/竖屏特性一旦被隐式声明为 required，仅支持单一方向的平板
 * 会被应用市场判定为设备不兼容。Manifest 必须显式覆盖为 false。
 */
class TabletCompatManifestTest {

    private fun manifest(): File {
        val local = File("src/main/AndroidManifest.xml")
        return if (local.exists()) local else File("app/src/main/AndroidManifest.xml")
    }

    @Test
    fun `screen orientation features are explicitly not required`() {
        val doc = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder()
            .parse(manifest())

        val required = mutableMapOf<String, String?>()
        val features = doc.getElementsByTagName("uses-feature")
        for (i in 0 until features.length) {
            val node = features.item(i)
            val name = node.attributes?.getNamedItem("android:name")?.nodeValue ?: continue
            required[name] = node.attributes?.getNamedItem("android:required")?.nodeValue
        }

        assertEquals("false", required["android.hardware.screen.portrait"])
        assertEquals("false", required["android.hardware.screen.landscape"])
        assertEquals("false", required["android.hardware.touchscreen"])
        assertEquals("false", required["android.software.leanback"])
    }

    @Test
    fun `large screens are supported`() {
        val text = manifest().readText()
        assertTrue(text.contains("android:largeScreens=\"true\""))
        assertTrue(text.contains("android:xlargeScreens=\"true\""))
        assertTrue(text.contains("android:anyDensity=\"true\""))
    }

    @Test
    fun `tablet orientation resource exists for sw600dp`() {
        val module = manifest().canonicalFile.parentFile!!.parentFile!!.parentFile!!
        assertTrue(File(module, "src/main/res/values-sw600dp/bools.xml").exists())
    }
}
