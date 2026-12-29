package app.absentmotion

import app.absentmotion.fonts.FontName
import app.absentmotion.ui.theme.UiFonts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppearanceTest {
    @Test fun theUiFontFallsBackToTheDefaultWhenItsFileIsGone() {
        val regular = File("Inter-Regular.ttf")
        val bold = File("Inter-Bold.ttf")
        val files = mapOf(400 to regular, 700 to bold)
        assertEquals(emptyList<Pair<File, Int>>(), UiFonts.files(null) { regular })
        assertEquals(emptyList<Pair<File, Int>>(), UiFonts.files(FontName("imported", "gone.ttf")) { null })
        assertEquals(listOf(regular to 400, bold to 700), UiFonts.files(FontName("googlefonts", "Inter")) { files[it.weight] })
        assertEquals(listOf(regular to 400), UiFonts.files(FontName("googlefonts", "Bebas Neue")) { regular })
        assertEquals(listOf(regular to 400), UiFonts.files(FontName("imported", "mine.ttf")) { files[it.weight] })
        assertEquals(listOf(regular to 400), UiFonts.files(FontName("googlefonts", "Inter", 700, italic = true)) { if (it.weight == 400 && !it.italic) regular else null })
    }

    @Test fun everyBundledFontIsOfferedOnceAtRegularWeight() {
        val fonts = UiFonts.bundled()
        assertEquals(50, fonts.size)
        assertEquals(fonts.size, fonts.map { it.family }.toSet().size)
        assertTrue(fonts.all { it.source == "googlefonts" && it.weight == 400 && !it.italic })
        assertTrue(fonts.any { it.family == "Hind" } && fonts.any { it.family == "Inter" })
    }
}
