package tech.idct.clipra.feature.editor

import java.io.File

/**
 * Deletes this file while an editor may be looking at it. Windows refuses to delete a file that
 * is open, and the editor opens its media off the main thread at any time: a plain
 * [File.delete] now and then only returned false, and the test then waited for what never came.
 */
internal fun File.deleteOnceFree() {
    repeat(500) {
        if (delete() || !exists()) return
        Thread.sleep(10)
    }
    error("Something keeps $this open")
}
