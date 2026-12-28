package tech.idct.clipra.core.engine.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which decoder a clip gets, and which goes when the phone has no more. */
class DecoderPoolTest {
    private class Decoder(val name: String, var placeUs: Long = 0)

    private val released = ArrayList<String>()
    private val pool = DecoderPool<Decoder>({ it.placeUs }) { released += it.name }
    private val file = DecoderPool.Source("/a.mp4")
    private val other = DecoderPool.Source("/b.mp4")

    private fun open(user: String, source: DecoderPool.Source, name: String, placeUs: Long = 0) =
        Decoder(name, placeUs).also { pool.put(user, source, it) }

    @Test
    fun theNextClipOfAFileTakesTheDecoderNearestToItsStart() {
        open("1", file, "far", 9_000_000)
        val near = open("2", file, "near", 2_000_000)
        open("3", other, "another file", 2_000_000)
        assertNull("In use", pool.take("4", file, 2_000_000))
        pool.park(emptySet())
        assertSame(near, pool.take("4", file, 2_000_000))
        assertSame(near, pool.of("4", file))
        assertEquals(emptyList<String>(), released)
    }

    @Test
    fun anEditedFileLetsGoOfTheOldOne() {
        open("1", file, "original")
        assertNull(pool.of("1", other))
        assertEquals(listOf("original"), released)
    }

    @Test
    fun roomComesFromTheLongestParkedAndNeverFromTheScreen() {
        open("1", file, "first")
        open("2", other, "second")
        open("3", file, "ahead")
        open("4", file, "shown")
        pool.park(setOf("2", "3", "4"))
        pool.park(setOf("3", "4"))
        assertTrue(pool.makeRoom(4))
        assertEquals(listOf("first"), released)
        assertTrue(pool.makeRoom(3))
        assertEquals(listOf("first", "second"), released)
        assertFalse("One opened ahead takes nobody's", pool.makeRoom(2))
        assertTrue("One on screen comes first", pool.makeRoom(2, playing = setOf("4")))
        assertFalse(pool.makeRoom(1, playing = setOf("4")))
        assertEquals(listOf("first", "second", "ahead"), released)
        assertEquals(1, pool.size)
    }
}
