package tech.idct.clipra.core.data.mine

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import tech.idct.clipra.core.model.AspectRatio
import tech.idct.clipra.core.model.FrameRate

/** One value of [MyCosmos] on disk: a new one is a line in [Kept]. */
private class Entry(
    val read: MyCosmos.(Preferences) -> MyCosmos,
    val write: MutablePreferences.(MyCosmos) -> Unit,
)

/** Keeps a value under [key] while it is not the default, so a better default reaches everyone. */
private fun <V, K : Any> kept(
    key: Preferences.Key<K>,
    get: MyCosmos.() -> V,
    set: MyCosmos.(V) -> MyCosmos,
    toDisk: (V) -> K?,
    fromDisk: (K) -> V?,
) = Entry(
    read = { saved -> saved[key]?.let(fromDisk)?.let { set(it) } ?: this },
    write = { mine ->
        val value = mine.get()
        val disk = if (value == Defaults.get()) null else toDisk(value)
        if (disk == null) remove(key) else this[key] = disk
    },
)

private val Defaults = MyCosmos()

private fun flag(name: String, get: MyCosmos.() -> Boolean, set: MyCosmos.(Boolean) -> MyCosmos) =
    kept(booleanPreferencesKey("mine_$name"), get, set, { it }, { it })

private fun words(name: String, get: MyCosmos.() -> String?, set: MyCosmos.(String?) -> MyCosmos) =
    kept(stringPreferencesKey("mine_$name"), get, set, { it }, { it })

private inline fun <reified E : Enum<E>> choice(
    name: String,
    noinline get: MyCosmos.() -> E?,
    noinline set: MyCosmos.(E?) -> MyCosmos,
) = kept(stringPreferencesKey("mine_$name"), get, set, { it?.name }, { it.toEnum<E>() })

private inline fun <reified E : Enum<E>> String.toEnum(): E? =
    enumValues<E>().firstOrNull { it.name == this }

private fun ids(
    name: String,
    get: MyCosmos.() -> List<String>,
    set: MyCosmos.(List<String>) -> MyCosmos,
) = kept(stringPreferencesKey("mine_$name"), get, set, ::join, ::split)

private fun join(ids: List<String>): String = ids.joinToString(",")

private fun split(ids: String): List<String> = ids.split(',').filter { it.isNotEmpty() }

private val Kept: List<Entry> = listOf(
    choice<TrackHeight>("track_height", { trackHeight }) { copy(trackHeight = it!!) },
    choice<PadPace>("pad_pace", { padPace }) { copy(padPace = it!!) },
    flag("snapping", { snapping }) { copy(snapping = it) },
    flag("haptics", { haptics }) { copy(haptics = it) },
    flag("measures", { measures }) { copy(measures = it) },
    choice<AddSide>("add_side", { addSide }) { copy(addSide = it!!) },
    flag("gestures", { gestures }) { copy(gestures = it) },
    flag("hold_to_loop", { holdToLoop }) { copy(holdToLoop = it) },
    flag("jump_to_cut", { jumpToCut }) { copy(jumpToCut = it) },
    flag("recent_commands", { recentCommands }) { copy(recentCommands = it) },
    kept(
        intPreferencesKey("mine_photo_seconds"),
        { photoSeconds },
        { copy(photoSeconds = it) },
        { it },
        { it.takeIf { seconds -> seconds in 1..60 } },
    ),
    words("transition", { transition }) { copy(transition = it) },
    choice<AspectRatio>("ratio", { ratio }) { copy(ratio = it) },
    choice<FrameRate>("frame_rate", { frameRate }) { copy(frameRate = it) },
    choice<OpenIn>("open_in", { openIn }) { copy(openIn = it!!) },
    choice<PreviewLook>("preview", { preview }) { copy(preview = it!!) },
    words("edit_accent", { editAccent }) { copy(editAccent = it!!) },
    words("effect_accent", { effectAccent }) { copy(effectAccent = it!!) },
    flag("last_effect", { lastEffect }) { copy(lastEffect = it) },
    kept(
        stringPreferencesKey("mine_last_panels"),
        { lastPanels },
        { copy(lastPanels = it) },
        { map -> join(map.map { (kind, panel) -> "$kind=$panel" }) },
        { saved ->
            split(saved).filter { '=' in it }
                .associate { it.substringBefore('=') to it.substringAfter('=') }
        },
    ),
    ids("recent", { recent }) { copy(recent = it) },
) + Hold.entries.map { hold ->
    kept(
        floatPreferencesKey("mine_share_$hold"),
        { shares[hold] },
        { copy(shares = shares + (hold to it!!)) },
        { it },
        { it.takeIf { share -> share > 0f && share < 1f } },
    )
} + Bar.entries.map { bar ->
    kept(
        stringPreferencesKey("mine_bar_$bar"),
        { bars[bar] },
        { copy(bars = bars + (bar to it!!)) },
        { it?.let { saved -> join(saved.shown) + "|" + join(saved.hidden) } },
        { Arrangement(split(it.substringBefore('|')), split(it.substringAfter('|', ""))) },
    )
}

internal fun readMine(saved: Preferences): MyCosmos =
    Kept.fold(MyCosmos()) { mine, entry -> with(entry) { mine.read(saved) } }

internal fun MutablePreferences.writeMine(mine: MyCosmos) =
    Kept.forEach { with(it) { write(mine) } }
