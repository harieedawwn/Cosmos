package tech.idct.clipra.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** WCAG 2.1 contrast of every text and background pair the components use: at least 4.5:1. */
@RunWith(Parameterized::class)
class ContrastTest(@Suppress("unused") private val name: String, private val c: ClipraColors) {
    private val porcelain = c == PorcelainColors

    private val surfaces = listOf(
        "background" to c.background,
        "surface" to c.surface,
        "surfaceRaised" to c.surfaceRaised,
        "surfaceSunken" to c.surfaceSunken,
    ) + if (porcelain) {
        // There is no timeline and no tray on home.
        emptyList()
    } else {
        listOf(
            "timelineBackground" to c.timelineBackground,
            "layerHeaderBackground" to c.layerHeaderBackground,
            "tray" to c.tray,
            "trayControl" to c.trayControl,
        )
    }

    @Test
    fun textOnEverySurface() {
        val texts = listOf(
            "textPrimary" to c.textPrimary,
            "textSecondary" to c.textSecondary,
            "textSecondaryAlt" to c.textSecondaryAlt,
            "textTertiary" to c.textTertiary,
            "accent" to c.accent,
            "danger" to c.danger,
        )
        for ((textName, text) in texts) {
            for ((surfaceName, surface) in surfaces) {
                assertContrast("$textName on $surfaceName", text, surface)
            }
        }
    }

    @Test
    fun accentAndSelection() {
        assertContrast("onAccent on accent", c.onAccent, c.accent)
        assertContrast("onAccentMuted on accent", c.onAccentMuted, c.accent)
        assertContrast("onAccent on chosen", c.onAccent, c.chosen)
        assertContrast("onAccentMuted on chosen", c.onAccentMuted, c.chosen)
        assertContrast("chosen on accentSelectedBackground", c.chosen, c.accentSelectedBackground)
        assertContrast("onButton on button", c.onButton, c.button)
        assertContrast("onAccent on textPrimary (tabs)", c.onAccent, c.textPrimary)
        assertContrast(
            "textPrimary on accentSelectedBackground",
            c.textPrimary,
            c.accentSelectedBackground,
        )
        assertContrast("accent on accentSelectedBackground", c.accent, c.accentSelectedBackground)
        assertContrast(
            "textSecondary on accentSelectedBackground",
            c.textSecondary,
            c.accentSelectedBackground,
        )
        assertContrast("accent on accentChipBackground", c.accent, c.accentChipBackground)
        assertContrast("textPrimary on accentChipBackground", c.textPrimary, c.accentChipBackground)
    }

    @Test
    fun cards() {
        assertContrast("onDeviceText on onDeviceBackground", c.onDeviceText, c.onDeviceBackground)
        assertContrast(
            "textPrimary on onDeviceCardBackground",
            c.textPrimary,
            c.onDeviceCardBackground,
        )
        assertContrast(
            "onDeviceCardText on onDeviceCardBackground",
            c.onDeviceCardText,
            c.onDeviceCardBackground,
        )
        assertContrast("accent on onDeviceCardBackground", c.accent, c.onDeviceCardBackground)
        assertContrast("onAccent on accent", c.onAccent, c.accent)
    }

    @Test
    fun clipLabels() {
        val clips = listOf(
            "photo" to c.clip.photo,
            "caption" to c.clip.caption,
            "music" to c.clip.music,
            "voice" to c.clip.voice,
        )
        // Clips lie only on the dark bench, whose text is light.
        for ((clip, fill) in clips) {
            assertContrast("light text on clip.$clip", EditColors.textPrimary, fill)
        }
        assertContrast("onText on clip.text", c.clip.onText, c.clip.text)
        assertContrast("captionText on surface", c.clip.captionText, EditColors.surface)
    }

    @Test
    fun adBadge() {
        assertContrast("badgeText on badgeBackground", c.ad.badgeText, c.ad.badgeBackground)
        assertContrast("light text on ad background", EditColors.textPrimary, c.ad.background)
    }

    @Test
    fun supportButtons() {
        assertContrast("onCoffee on coffee", c.support.onCoffee, c.support.coffee)
        assertContrast("onSponsor on sponsor", c.support.onSponsor, c.support.sponsor)
        // The heart is an icon: 3:1 is enough for it (WCAG 1.4.11).
        val heart = contrast(c.support.sponsorHeart, c.support.sponsor)
        assertTrue("sponsorHeart on sponsor is %.2f:1, below 3:1".format(heart), heart >= 3.0)
    }

    private fun assertContrast(pair: String, text: Color, background: Color) {
        val ratio = contrast(text, background)
        assertTrue("$pair is %.2f:1, below 4.5:1".format(ratio), ratio >= 4.5)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun palettes() = listOf(
            arrayOf("edit", EditColors),
            arrayOf("effect", EffectColors),
            arrayOf("porcelain", PorcelainColors),
        )
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }
}
