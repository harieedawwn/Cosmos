package app.absentmotion.ui.cosmos

import app.absentmotion.export.ExportKind
import app.absentmotion.export.ExportSettings
import app.absentmotion.export.estimateBytes
import app.absentmotion.export.formatBytes
import app.absentmotion.model.Scene
import app.absentmotion.ui.theme.CosmosSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CosmosP21Test {
    @Test fun touchOnOrangeReturnsEditSide() {
        assertEquals(CosmosSide.Edit, SilkMask.sideAt(22f / 360f, 42f / 466.7f))
        assertEquals(CosmosSide.Edit, SilkMask.sideAt(50f / 360f, 290f / 466.7f))
        assertEquals(CosmosSide.Edit, SilkMask.sideAt(120f / 360f, 320f / 466.7f))
    }

    @Test fun touchOnVioletReturnsEffectSide() {
        assertEquals(CosmosSide.Effect, SilkMask.sideAt(210f / 360f, 180f / 466.7f))
        assertEquals(CosmosSide.Effect, SilkMask.sideAt(270f / 360f, 195f / 466.7f))
        assertEquals(CosmosSide.Effect, SilkMask.sideAt(195f / 360f, 240f / 466.7f))
    }

    @Test fun touchOnCreamReturnsNull() {
        assertNull(SilkMask.sideAt(300f / 360f, 400f / 466.7f))
        assertNull(SilkMask.sideAt(50f / 360f, 430f / 466.7f))
        assertNull(SilkMask.sideAt(-0.1f, 0.5f))
        assertNull(SilkMask.sideAt(1.0f, 0.5f))
    }

    @Test fun silkLabelsStayInsideTheirColourAtRegularAndLargeFont() {
        // 360dp reference coordinates converted to normalized (u, v) on 360x466.67 silk
        val silkH = 360f * SilkMask.ASPECT
        assertTrue(SilkMask.isInside(CosmosSide.Edit, 22f / 360f, 280f / silkH, 118f / 360f, 344f / silkH))
        assertTrue(SilkMask.isInside(CosmosSide.Effect, 182f / 360f, 166f / silkH, 286f / 360f, 232f / silkH))
        assertTrue(SilkMask.isInside(CosmosSide.Edit, 22f / 360f, 42f / silkH, 84f / 360f, 62f / silkH))
        assertTrue(SilkMask.isInside(CosmosSide.Edit, 318f / 360f, 42f / silkH, 340f / 360f, 64f / silkH))
    }

    @Test fun displayedExportSizeEqualsEstimateBytes() {
        val scene = Scene.parse("""<scene title="Test" width="1080" height="1920" fps="30" totalTime="12000" bgcolor="#ff000000"/>""")
        val s1080 = ExportSettings(shortSide = 1080, fps = 30, quality = 0.5f)
        val s4k = ExportSettings(shortSide = 2160, fps = 30, quality = 0.5f)

        val expected1080 = estimateBytes(ExportKind.Video, scene, s1080, hasAudio = true)
        val actual1080 = cosmosEstimateBytes(scene, s1080, hasAudio = true)
        assertEquals(expected1080, actual1080)
        assertEquals(formatBytes(expected1080), cosmosFormatBytes(actual1080))

        val expected4k = estimateBytes(ExportKind.Video, scene, s4k, hasAudio = false)
        val actual4k = cosmosEstimateBytes(scene, s4k, hasAudio = false)
        assertEquals(expected4k, actual4k)
        assertTrue(actual4k > actual1080)
    }

    @Test fun shortDurationAndCardWidthMatchSpec() {
        assertEquals("0:24", formatShortDuration(24_000))
        assertEquals("0:41", formatShortDuration(41_000))
        assertEquals("1:05", formatShortDuration(65_000))
        assertEquals("1:02:03", formatShortDuration(3_723_000))

        assertEquals(118.125f, projectCardWidthDp(1080, 1920), 0.1f)
        assertEquals(168f, projectCardWidthDp(1080, 1350), 0.1f)
        assertEquals(200f, projectCardWidthDp(1920, 1080), 0.1f)
        assertEquals(118f, projectCardWidthDp(900, 3000), 0.1f)
        assertEquals(200f, projectCardWidthDp(4000, 1000), 0.1f)
    }
}
