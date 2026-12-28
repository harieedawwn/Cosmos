package app.absentmotion.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpLanguageTest {
    private val root = "file:///android_asset/help/"
    private val have = setOf("help/vi/index.html", "help/vi/settings.html", "help/vi/effects/blur.html")
    private val exists: (String) -> Boolean = { it in have }

    @Test fun englishAndMissingLanguagesUseTheEnglishRoot() {
        assertEquals(root + "index.html", helpUrl("en", "index.html") { true })
        assertEquals(root + "settings.html", helpUrl("vi", "settings.html") { false })
        assertEquals(root + "index.html", helpUrl("xx", "index.html") { true })
    }

    @Test fun aTranslatedPageIsChosenWhenItExists() {
        assertEquals(root + "vi/settings.html", helpUrl("vi", "settings.html", exists))
        assertEquals(root + "vi/effects/blur.html", helpUrl("vi", "effects/blur.html", exists))
        assertEquals(root + "vi/settings.html#language", helpUrl("vi", "settings.html#language", exists))
    }

    @Test fun aPageMissingFromTheLanguageFallsBackToEnglish() {
        assertEquals(root + "export.html", helpUrl("vi", "export.html", exists))
        assertEquals(root + "effects/glow.html#x", helpUrl("vi", "effects/glow.html#x", exists))
    }

    @Test fun unsafePagesAreReplacedByTheContents() {
        assertEquals(root + "vi/index.html", helpUrl("vi", "../../x.html") { true })
        assertEquals(root + "vi/index.html", helpUrl("vi", "/data/x.html") { true })
        assertEquals(root + "vi/index.html", helpUrl("vi", "https://example.invalid/") { true })
        assertEquals(root + "index.html", helpUrl("vi", "../../x.html") { false })
        assertEquals(root + "index.html", helpUrl("en", "%2e%2e/x.html") { true })
        listOf("../../x.html", "/data/x.html", "https://example.invalid/", "a/../../b.html").forEach { assertTrue(helpAllowed(helpUrl("vi", it) { true })) }
    }

    @Test fun theOpenPageSurvivesALanguageSwitch() {
        assertEquals("settings.html#language", helpPage(root + "vi/settings.html#language"))
        assertEquals("effects/blur.html", helpPage(root + "effects/blur.html"))
        assertEquals("index.html", helpPage(root + "index.html"))
        assertNull(helpPage("https://example.invalid/"))
        assertNull(helpPage(null))
    }

    @Test fun switchingBackAndForthKeepsThePage() {
        val page = helpPage(helpUrl("vi", "settings.html", exists))!!
        assertEquals(root + "settings.html", helpUrl("en", page, exists))
        assertEquals(root + "vi/settings.html", helpUrl("vi", helpPage(root + "settings.html")!!, exists))
    }

    @Test fun onlyHelpFilesAreAllowed() {
        assertTrue(helpAllowed(root + "vi/index.html"))
        assertFalse(helpAllowed(root + "../databases/x"))
        assertFalse(helpAllowed(root + "%2e%2e/x"))
        assertFalse(helpAllowed("file:///data/data/app/x"))
        assertFalse(helpAllowed("https://example.invalid/"))
    }
}
