package tech.idct.clipra.core.data.mine

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * The one place [MyCosmos] lives. A change is there for everyone at once and on disk a moment
 * later. Without a [disk] nothing outlives the app, as in tests and previews.
 */
class MyCosmosStore(private val disk: DataStore<Preferences>?, private val scope: CoroutineScope?) {
    private val mutable = MutableStateFlow(if (disk == null) MyCosmos() else null)

    /** Null until it has been read, a moment after the app starts: nothing is laid out before. */
    val state: StateFlow<MyCosmos?> = mutable.asStateFlow()

    /** What holds now; the defaults while it is still being read. */
    val now: MyCosmos get() = mutable.value ?: MyCosmos()

    init {
        if (disk != null) {
            scope!!.launch {
                val saved = try {
                    readMine(disk.data.first())
                } catch (_: IOException) {
                    MyCosmos()
                }
                mutable.value = saved
            }
        }
    }

    fun change(by: (MyCosmos) -> MyCosmos) {
        val before = mutable.value
        if (before == null) {
            // It must not write defaults over what is still being read.
            scope!!.launch {
                state.first { it != null }
                change(by)
            }
            return
        }
        val next = by(before)
        if (next == before) return
        mutable.value = next
        val disk = disk ?: return
        // What is written is what holds by then, so the last change always wins.
        scope!!.launch {
            try {
                disk.edit { it.writeMine(now) }
            } catch (_: IOException) {
                // A full phone: it holds until the app ends, and the next change tries again.
            }
        }
    }

    /** Everything as it came, also the bars and the line under the preview. */
    fun reset() = change { MyCosmos() }

    companion object {
        /** One that forgets, with the defaults. */
        fun unsaved(): MyCosmosStore = MyCosmosStore(null, null)
    }
}
