package tech.idct.clipra.core.engine.render.transitions

import androidx.annotation.OptIn
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.UnstableApi
import tech.idct.clipra.core.engine.render.Shaders
import tech.idct.clipra.core.engine.render.compile
import tech.idct.clipra.core.model.Transitions

/** The GL program that joins the two clips of a transition; lives on a compositor's thread. */
@OptIn(UnstableApi::class)
internal class TransitionPass {
    private var fades: GlProgram? = null

    /** Binds the program for [type] and sets everything but the geometry. */
    fun bind(type: String, fromTexture: Int, toTexture: Int, progress: Float): GlProgram {
        val program = fades ?: compile(Shaders.VERTEX, FADES).also { fades = it }
        program.use()
        program.setSamplerTexIdUniform("uA", fromTexture, 0)
        program.setSamplerTexIdUniform("uB", toTexture, 1)
        program.setFloatUniform("uProgress", progress)
        program.setIntUniform("uThroughBlack", if (type == Transitions.FADE_BLACK) 1 else 0)
        return program
    }

    fun release() {
        fades?.delete()
        fades = null
    }
}
