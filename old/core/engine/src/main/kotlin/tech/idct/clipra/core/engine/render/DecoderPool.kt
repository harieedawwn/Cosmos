package tech.idct.clipra.core.engine.render

import kotlin.math.abs

/**
 * The preview's open decoders. Each belongs to a [Source] and a place in it, not to a clip: a clip
 * that ends leaves its decoder parked, and the next clip of the same file takes it, best of all
 * one that stands right where the clip begins, as after a split. Use it on one thread.
 */
internal class DecoderPool<T : Any>(
    /** Where in its file a decoder stands. */
    private val placeOf: (T) -> Long,
    private val release: (T) -> Unit,
) {
    /** A file, and for a copy laid out back to front the media time that its start stands for. */
    data class Source(val path: String, val mirrorUs: Long? = null)

    private class Entry<T>(val source: Source, val decoder: T, var user: String?) {
        /** Who parked it. */
        var before: String? = null
    }

    /** Parked ones in the order they were left. */
    private val entries = ArrayList<Entry<T>>()

    val size: Int get() = entries.size

    /** [user]'s decoder. One of another file, from before an edit, is let go of. */
    fun of(user: String, source: Source): T? {
        val held = entries.firstOrNull { it.user == user } ?: return null
        if (held.source == source) return held.decoder
        drop(user)
        return null
    }

    /** The decoder [user] parked, while nobody else has it. */
    fun leftBy(user: String): T? =
        entries.lastOrNull { it.user == null && it.before == user }?.decoder

    /** Gives [user] a parked decoder of [source], the one nearest to [atUs] if there are several. */
    fun take(user: String, source: Source, atUs: Long): T? {
        val found = entries.filter { it.user == null && it.source == source }
            .minByOrNull { abs(placeOf(it.decoder) - atUs) } ?: return null
        found.user = user
        return found.decoder
    }

    fun put(user: String, source: Source, decoder: T) {
        entries += Entry(source, decoder, user)
    }

    /** Parks the decoders of everyone but [users]. */
    fun park(users: Set<String>) {
        val left = entries.filter { it.user != null && it.user !in users }
        entries.removeAll(left.toSet())
        left.forEach {
            it.before = it.user
            it.user = null
        }
        entries += left
    }

    /**
     * Lets go of decoders until fewer than [most] are left: parked ones, the longest parked first,
     * and then those opened ahead, which belong to nobody in [playing]. Whether that was enough.
     */
    fun makeRoom(most: Int, playing: Set<String>? = null): Boolean {
        while (entries.size >= most) {
            val spare = entries.firstOrNull { it.user == null }
                ?: entries.lastOrNull { playing != null && it.user !in playing }
                ?: return false
            entries -= spare
            release(spare.decoder)
        }
        return true
    }

    /** Lets go of the parked ones, as when the phone has no decoder left for a clip on screen. */
    fun dropParked() {
        val parked = entries.filter { it.user == null }
        entries.removeAll(parked.toSet())
        parked.forEach { release(it.decoder) }
    }

    /** Lets go of [user]'s decoder. */
    fun drop(user: String) {
        val held = entries.firstOrNull { it.user == user } ?: return
        entries -= held
        release(held.decoder)
    }

    /** Takes all of them out, for the caller to let go of. */
    fun clear(): List<T> = entries.map { it.decoder }.also { entries.clear() }
}
