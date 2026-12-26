package tech.idct.clipra.core.engine.render.transitions

import java.util.concurrent.atomic.AtomicBoolean

/**
 * The transition list asks here for the preview to compile every transition with its next
 * frame, so none compiles while it first plays. One request compiles once.
 */
object TransitionWarmUp {
    private val asked = AtomicBoolean()

    fun request() = asked.set(true)

    internal fun take(): Boolean = asked.getAndSet(false)
}
