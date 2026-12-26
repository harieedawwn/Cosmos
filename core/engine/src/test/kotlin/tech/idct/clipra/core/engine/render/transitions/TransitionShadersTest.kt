package tech.idct.clipra.core.engine.render.transitions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.idct.clipra.core.model.Transitions
import java.io.File

class TransitionShadersTest {
    @Test
    fun `every own shader has an id in the list`() {
        val own = TransitionShaders.map { it.id }
        assertEquals(own.size, own.toSet().size)
        assertTrue(Transitions.all.containsAll(own))
        assertEquals(Transitions.all.size, Transitions.all.toSet().size)
    }

    @Test
    fun `every id without its own shader has its number in the built-in one`() {
        val own = TransitionShaders.map { it.id }.toSet()
        assertEquals(Transitions.all.toSet() - own, BUILT_IN_ORDER.toSet())
        for (id in BUILT_IN_ORDER) {
            val number = builtInIndex(id)
            assertTrue(id, "uType == $number)" in BUILT_IN_TRANSITIONS)
        }
        assertEquals(17, builtInIndex("glitch"))
    }

    @Test
    fun `own shaders show only A at progress 0 and only B at 1`() {
        for (shader in TransitionShaders) {
            val source = transitionSource(shader.id)
            assertTrue(
                shader.id,
                "uProgress <= 0.0) {\n            gl_FragColor = texture2D(uA" in source,
            )
            assertTrue(
                shader.id,
                "uProgress >= 1.0) {\n            gl_FragColor = texture2D(uB" in source,
            )
        }
    }

    /** Writes every program for `tools/transition_sheet.py`, which draws and compares them. */
    @Test
    fun `writes the programs for the golden image check`() {
        val folder = File("build/transitions").apply { mkdirs() }
        Transitions.all.forEachIndexed { index, id ->
            val type = if (programKey(id).isEmpty()) builtInIndex(id) else -1
            File(folder, "%02d-%s.frag".format(index, id))
                .writeText("// uType=$type\n" + transitionSource(id))
        }
    }
}
