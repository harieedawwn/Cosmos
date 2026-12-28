package tech.idct.clipra.core.engine.preview

import java.util.concurrent.atomic.AtomicInteger

/**
 * What the preview had to do, in counts, which are the same on every machine
 * (docs/spec/smoothness.md). Safe to call from any thread.
 */
object PreviewMeter {
    private val compositionsBuilt = AtomicInteger()
    private val shadersCompiled = AtomicInteger()
    private val decodersOpened = AtomicInteger()

    /** The counts at one moment; [minus] gives what happened between two. */
    data class Counts(val compositions: Int, val shaders: Int, val decoders: Int) {
        operator fun minus(before: Counts) = Counts(
            compositions - before.compositions,
            shaders - before.shaders,
            decoders - before.decoders,
        )
    }

    fun counts() = Counts(compositionsBuilt.get(), shadersCompiled.get(), decodersOpened.get())

    internal fun compositionBuilt() {
        compositionsBuilt.incrementAndGet()
    }

    internal fun shaderCompiled() {
        shadersCompiled.incrementAndGet()
    }

    internal fun decoderOpened() {
        decodersOpened.incrementAndGet()
    }
}
