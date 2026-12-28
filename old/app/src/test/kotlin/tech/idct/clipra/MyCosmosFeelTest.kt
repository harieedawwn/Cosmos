package tech.idct.clipra

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import tech.idct.clipra.core.data.mine.MyCosmos
import tech.idct.clipra.core.data.mine.PadPace
import tech.idct.clipra.core.data.mine.PreviewLook
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.feel.PadFeel
import tech.idct.clipra.core.designsystem.theme.Accents
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.designsystem.theme.cosmosColors
import tech.idct.clipra.core.engine.preview.PreviewTuning

/** The choices that the pad, the fingers, the colours and the preview read for themselves. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class)
class MyCosmosFeelTest {
    @After
    fun back() = MyCosmos().apply()

    @Test
    fun eachIsThereAtOnceAndGoesWithAReset() {
        val usual = cosmosColors(CosmosMode.Edit, porcelain = false).accent
        MyCosmos(
            haptics = false,
            padPace = PadPace.Slow,
            preview = PreviewLook.Light,
            editAccent = "amber",
            effectAccent = "sky",
        ).apply()
        assertEquals(false, Feel.haptics)
        assertTrue(Feel.pad.midGain < PadFeel().midGain)
        assertEquals(PreviewTuning.Quality.Light, PreviewTuning.quality)
        assertEquals(
            Accents.find(CosmosMode.Edit, "amber").color,
            cosmosColors(CosmosMode.Edit, porcelain = false).accent,
        )
        assertEquals(
            Accents.find(CosmosMode.Effect, "sky").color,
            cosmosColors(CosmosMode.Effect, porcelain = false).accent,
        )
        MyCosmos(padPace = PadPace.Fast).apply()
        assertTrue(Feel.pad.midGain > PadFeel().midGain)

        MyCosmos().apply()
        assertEquals(true, Feel.haptics)
        assertEquals(PadFeel(), Feel.pad)
        assertEquals(PreviewTuning.Quality.Auto, PreviewTuning.quality)
        assertEquals(usual, cosmosColors(CosmosMode.Edit, porcelain = false).accent)
    }
}
