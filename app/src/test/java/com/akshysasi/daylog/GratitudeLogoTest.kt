package com.akshysasi.daylog

import com.akshysasi.daylog.data.gratitude.GratitudeItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GratitudeLogoTest {

    @Test
    fun `three items round trip through storage encoding`() {
        val items = listOf("having supportive friends", "learning new things", "working on SOHO")
        val stored = GratitudeItems.encode(items)
        assertEquals(items, GratitudeItems.decode(stored))
        // The fixed prefix is never stored in the editable text.
        assertTrue(!stored.contains("I am grateful for"))
    }

    @Test
    fun `encoding trims blanks and preserves order`() {
        val stored = GratitudeItems.encode(listOf("  first  ", "", "second", "   "))
        assertEquals(listOf("first", "second"), GratitudeItems.decode(stored))
        assertEquals("[]", GratitudeItems.encode(emptyList()))
        assertEquals(emptyList<String>(), GratitudeItems.decode(GratitudeItems.encode(emptyList())))
    }

    @Test
    fun `legacy plain text gratitude decodes as one preserved item`() {
        val legacy = "I am grateful for my family and health.\nWhat a lovely day."
        assertEquals(listOf(legacy), GratitudeItems.decode(legacy))
        assertEquals(listOf("• I am grateful for $legacy"), GratitudeItems.displayLines(legacy))
    }

    @Test
    fun `malformed stored text falls back to a single item`() {
        assertEquals(listOf("[not json"), GratitudeItems.decode("[not json"))
        assertEquals(emptyList<String>(), GratitudeItems.decode(""))
        assertEquals(emptyList<String>(), GratitudeItems.decode(null))
    }

    @Test
    fun `unicode items round trip`() {
        val items = listOf("മലയാളം വാക്കുകൾ", "a \"quoted\" line\nwith a break")
        assertEquals(items, GratitudeItems.decode(GratitudeItems.encode(items)))
    }

    private fun resFile(relative: String): File {
        val candidates = listOf(
            File("src/main/res/$relative"),
            File("app/src/main/res/$relative")
        )
        return candidates.firstOrNull { it.exists() } ?: candidates.first()
    }

    private fun sourceFile(relative: String): File {
        val candidates = listOf(
            File("src/main/java/com/akshysasi/daylog/$relative"),
            File("app/src/main/java/com/akshysasi/daylog/$relative")
        )
        return candidates.firstOrNull { it.exists() } ?: candidates.first()
    }

    @Test
    fun `generated logo assets exist and are referenced`() {
        val portrait = resFile("drawable-nodpi/soho_logo.webp")
        assertTrue("dashboard portrait missing: ${portrait.path}", portrait.isFile && portrait.length() > 0)

        val foreground = resFile("drawable-xxxhdpi/ic_launcher_foreground.png")
        assertTrue("adaptive foreground missing: ${foreground.path}", foreground.isFile && foreground.length() > 0)

        val adaptive = resFile("mipmap-anydpi-v26/ic_launcher.xml")
        assertTrue(adaptive.isFile)
        assertTrue(adaptive.readText().contains("ic_launcher_foreground"))

        val legacy = resFile("mipmap-xxxhdpi/ic_launcher.png")
        assertTrue("legacy launcher icon missing: ${legacy.path}", legacy.isFile && legacy.length() > 0)

        val manifestCandidates = listOf(File("src/main/AndroidManifest.xml"), File("app/src/main/AndroidManifest.xml"))
        val manifest = manifestCandidates.first { it.exists() }.readText()
        assertTrue(manifest.contains("@mipmap/ic_launcher"))
        assertTrue(manifest.contains("@mipmap/ic_launcher_round"))

        val dashboard = sourceFile("ui/DashboardScreen.kt").readText()
        assertTrue(dashboard.contains("R.drawable.soho_logo"))
        val settings = sourceFile("ui/SettingsScreen.kt").readText()
        assertTrue(settings.contains("R.drawable.soho_logo"))

        // Placeholder monogram vector must be gone (replaced by the real artwork).
        assertTrue(!resFile("drawable/soho_logo.xml").exists())
    }
}
