package tech.idct.clipra.core.engine.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The numbers over the preview say what happened. */
class PreviewWatchTest {
    private val watch = PreviewWatch()
    private val cuts = sequenceOf(0L, 1_000_000L, 2_000_000L)

    private fun play(fromMs: Long, toMs: Long, stepMs: Long = 40, late: Boolean = false) {
        for (ms in fromMs until toMs step stepMs) watch.onFrame(ms, ms * 1_000, late, cuts)
    }

    @Test
    fun picturesASecond() {
        assertNull(watch.reading().fps)
        watch.onPlay()
        play(0, 2_100)
        assertEquals(25, watch.reading().fps)
    }

    @Test
    fun anEditCountsFromItsFirstChangeToItsPicture() {
        watch.onEditShown(5)
        assertNull(watch.reading().editMs)
        watch.onEdit(100)
        watch.onEdit(120)
        watch.onEditShown(150)
        watch.onEditShown(900)
        assertEquals(50L, watch.reading().editMs)
    }

    @Test
    fun aCutStandsStillUntilItsOwnPictureIsThere() {
        watch.onPlay()
        play(0, 1_000)
        assertNull("No cut yet", watch.reading().cutMs)
        play(1_000, 1_200, late = true)
        play(1_200, 2_000)
        assertEquals(240L, watch.reading().cutMs)
        play(2_000, 3_000)
        assertEquals("The worst stays", 240L, watch.reading().cutMs)
        watch.onPlay()
        assertNull(watch.reading().cutMs)
    }

    @Test
    fun aLatePictureAwayFromACutIsNoCut() {
        watch.onPlay()
        play(0, 400)
        play(400, 800, late = true)
        play(800, 960)
        assertNull(watch.reading().cutMs)
    }
}
