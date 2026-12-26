package tech.idct.clipra.core.engine.render.transitions

import androidx.media3.common.util.GlProgram
import tech.idct.clipra.core.engine.render.Shaders

/** The GL programs that join the two clips of a transition; lives on a compositor's thread. */
internal class TransitionPass {
    private val programs = HashMap<String, GlProgram>()

    /** Compiles every program when the transition list has asked for it. */
    fun warmUpIfAsked() {
        if (TransitionWarmUp.take()) TransitionShaders.forEach { program(it.id) }
    }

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
        val program = program(type)
        program.use()
        program.setSamplerTexIdUniform("uA", fromTexture, 0)
        program.setSamplerTexIdUniform("uB", toTexture, 1)
        program.setFloatUniform("uProgress", progress)
        program.setFloatsUniform("uRegion", region)
        if (usesRatio(type)) program.setFloatUniform("uAspect", aspect)
        if (programKey(type).isEmpty()) {
            program.setIntUniform("uType", builtInIndex(type))
            program.setFloatUniform("uTime", timeSeconds)
        }
        return program
    }

    fun release() {
        programs.values.forEach { it.delete() }
        programs.clear()
    }

    private fun program(type: String): GlProgram = programs.getOrPut(programKey(type)) {
        GlProgram(Shaders.VERTEX, transitionSource(type))
    }
}
