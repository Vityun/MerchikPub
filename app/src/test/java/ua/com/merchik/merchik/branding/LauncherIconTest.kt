package ua.com.merchik.merchik.branding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class LauncherIconTest {
    private val android = "http://schemas.android.com/apk/res/android"

    @Test fun loginIsTheOnlyLauncherAndInheritsStandardIcons() {
        val path = "src/main/AndroidManifest.xml"
        val manifest = File(path).takeIf { it.isFile } ?: File("app", path)
        val document = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }.newDocumentBuilder().parse(manifest)
        val app = document.getElementsByTagName("application").item(0) as Element
        assertEquals("@mipmap/merchik", app.getAttributeNS(android, "icon"))
        assertEquals("@mipmap/merchik_m", app.getAttributeNS(android, "roundIcon"))

        val categories = app.getElementsByTagName("category")
        val launcher = (0 until categories.length).map { categories.item(it) as Element }
            .single { it.getAttributeNS(android, "name") == "android.intent.category.LAUNCHER" }
        val filter = launcher.parentNode as Element
        val actions = filter.getElementsByTagName("action")
        assertTrue((0 until actions.length).any {
            (actions.item(it) as Element).getAttributeNS(android, "name") == "android.intent.action.MAIN"
        })
        val activity = filter.parentNode as Element
        assertEquals("activity", activity.tagName)
        assertEquals("ua.com.merchik.merchik.menu_login", activity.getAttributeNS(android, "name"))
        assertEquals("true", activity.getAttributeNS(android, "exported"))
        assertFalse(activity.hasAttributeNS(android, "icon"))
        assertFalse(activity.hasAttributeNS(android, "roundIcon"))
    }
}
