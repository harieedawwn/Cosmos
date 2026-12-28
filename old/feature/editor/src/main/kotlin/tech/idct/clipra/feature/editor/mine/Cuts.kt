package tech.idct.clipra.feature.editor.mine

import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Transitions
import tech.idct.clipra.core.model.cuts
import tech.idct.clipra.core.model.edit.SetTransition
import tech.idct.clipra.core.model.transitionOn
import tech.idct.clipra.feature.editor.track.mainTrack

/** The nearest place after (or before) [fromUs] where a clip of the main track begins or ends. */
internal fun Project.nextCut(fromUs: Long, later: Boolean): Long? {
    val clips = mainTrack?.clips?.ifEmpty { null } ?: layers.flatMap { it.clips }
    val places = clips.flatMap { listOf(it.startUs, it.endUs) } + 0L
    return if (later) {
        places.filter { it > fromUs + SAME_US }.minOrNull()
    } else {
        places.filter { it < fromUs - SAME_US }.maxOrNull()
    }
}

/** This project with transition [type] on the main track's cuts that [before] didn't have. */
internal fun Project.withNewCutsJoined(before: Project, type: String?): Project {
    if (type == null || !Transitions.isTransition(type)) return this
    val main = mainTrack?.takeIf { !it.locked } ?: return this
    val old = before.cuts().map { it.from.id to it.to.id }.toSet()
    return cuts()
        .filter { it.layerId == main.id && (it.from.id to it.to.id) !in old }
        .filter { transitionOn(it) == null }
        .fold(this) { joined, cut -> SetTransition(main.id, cut.timeUs, type).apply(joined) }
}

/** Closer than this the playhead stands on the cut already. */
private const val SAME_US = 20_000L
