package tech.idct.clipra.core.engine.render.transitions

import androidx.media3.common.util.GlProgram
import tech.idct.clipra.core.engine.render.Shaders
import tech.idct.clipra.core.model.Transitions

/** The GL program that joins the two clips of a transition; lives on the compositor's thread. */
internal class TransitionPass {
    private val builtIn = GlProgram(Shaders.VERTEX, Shaders.PRECISION + BUILT_IN_TRANSITIONS)

    /**
     * Binds the program for [type] and sets everything but the geometry. [region] is left,
     * bottom, width, height in texture coordinates.
     */
    fun bind(
        type: String,
        fromTexture: Int,
        toTexture: Int,
        progress: Float,
        region: FloatArray,
        aspect: Float,
        timeSeconds: Float,
    ): GlProgram {
        builtIn.use()
        builtIn.setSamplerTexIdUniform("uA", fromTexture, 0)
        builtIn.setSamplerTexIdUniform("uB", toTexture, 1)
        builtIn.setFloatUniform("uProgress", progress)
        builtIn.setIntUniform("uType", Transitions.all.indexOf(type))
        builtIn.setFloatsUniform("uRegion", region)
        builtIn.setFloatUniform("uAspect", aspect)
        builtIn.setFloatUniform("uTime", timeSeconds)
        return builtIn
    }

    fun release() = builtIn.delete()
}
