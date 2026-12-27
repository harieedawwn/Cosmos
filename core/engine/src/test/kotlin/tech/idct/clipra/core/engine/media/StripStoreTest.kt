package tech.idct.clipra.core.engine.media

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class StripStoreTest {
    private val store = StripStore<String>(3)

    @Test
    fun theNearestPictureAtMostAStepAway() {
        store.put("a", 1, "one")
        store.put("a", 2, "two")

        assertEquals("one", store.nearest("a", 1_400_000)?.picture)
        assertEquals("two", store.nearest("a", 1_600_000)?.picture)
        assertEquals("one", store.nearest("a", 200_000)?.picture)
        assertEquals(2_000_000L, store.nearest("a", 2_900_000)?.timeUs)
        assertNull(store.nearest("a", 3_100_000))
        assertNull(store.nearest("b", 1_000_000))
    }

    @Test
    fun oldPicturesGo() {
        repeat(5) { store.put("a", it, "$it") }

        assertNull(store.nearest("a", 0))
        store.clear()
        assertNull(store.nearest("a", 4_000_000))
    }

    /** A real frame that is as near stays: a stand-in never covers it. */
    @Test
    fun aStandInOnlyWhereItIsNearerThanTheRealFrame() {
        assertTrue(StripStore.standsIn(2_000_000, null, 2_400_000))
        assertTrue(StripStore.standsIn(2_000_000, 500_000, 2_400_000))
        assertFalse(StripStore.standsIn(2_000_000, 2_300_000, 2_400_000))
        assertFalse(StripStore.standsIn(2_000_000, 2_800_000, 2_400_000))
    }
}
