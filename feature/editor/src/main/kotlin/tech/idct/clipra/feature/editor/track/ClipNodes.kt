package tech.idct.clipra.feature.editor.track

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import tech.idct.clipra.feature.editor.timeline.clipDescription
import kotlin.math.roundToInt

/**
 * The clips for a screen reader: an empty box over each, which says what it is, chooses it, and
 * opens the clip's commands on a long press. They are there only while a reader is on.
 */
@Composable
internal fun ClipNodes(
    model: TrackModel,
    track: TrackState,
    selectedId: String?,
    linked: Set<String>,
    actions: TrackActions,
) {
    model.clips.forEach { clip ->
        key(clip.id) {
            val row = model.rows[clip.row]
            val description = clipDescription(
                model.project,
                clip.clip,
                row.number,
                clip.id == selectedId,
                clip.id in linked,
                clip.missing,
                clip.previewOnly,
            )
            Box(
                Modifier
                    .layout { measurable, _ ->
                        val left = track.x(clip.clip.startUs)
                        val from = left.coerceIn(0f, track.size.width)
                        val to = (left + track.width(clip.clip.durationUs))
                            .coerceIn(0f, track.size.width)
                        val placeable = measurable.measure(
                            Constraints.fixed(
                                ((to - from) * density).roundToInt(),
                                (row.kind.height * density).roundToInt(),
                            ),
                        )
                        layout(0, 0) {
                            placeable.place(
                                (from * density).roundToInt(),
                                (track.y(row.top) * density).roundToInt(),
                            )
                        }
                    }
                    .semantics {
                        contentDescription = description
                        selected = clip.id == selectedId
                        onClick {
                            actions.timeline.onSelect(clip.id)
                            true
                        }
                        onLongClick {
                            actions.onHold(clip.id, clip.clip.startUs, track.corner)
                            true
                        }
                    }
                    .testTag("clip:${clip.id}"),
            )
        }
    }
}
