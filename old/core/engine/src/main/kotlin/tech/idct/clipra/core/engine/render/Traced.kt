package tech.idct.clipra.core.engine.render

import android.os.Trace

/** Runs [block] as the section [name] of a system trace; it costs nothing while none is taken. */
internal inline fun <T> trace(name: String, block: () -> T): T {
    Trace.beginSection(name)
    try {
        return block()
    } finally {
        Trace.endSection()
    }
}
