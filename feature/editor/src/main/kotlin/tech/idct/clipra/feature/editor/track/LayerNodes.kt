package tech.idct.clipra.feature.editor.track

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import tech.idct.clipra.feature.editor.R

/** The layers' names for a screen reader, with what holding and tapping them does. */
@Composable
internal fun LayerNodes(model: TrackModel, track: TrackState, actions: TrackActions) {
    val up = stringResource(R.string.editor_layer_up)
    val down = stringResource(R.string.editor_layer_down)
    model.rows.forEach { row ->
        val layer = row.layer ?: return@forEach
        key(layer.id) {
            val name = stringResource(
                R.string.editor_layer_row,
                row.clips.firstOrNull()?.label.orEmpty(),
                row.number,
            )
            val hide = stringResource(
                if (layer.hidden) R.string.editor_layer_show else R.string.editor_layer_hide,
            )
            val lock = stringResource(
                if (layer.locked) R.string.editor_layer_unlock else R.string.editor_layer_lock,
            )
            val commands = buildList {
                if (row.number < model.project.layers.size) {
                    add(command(up) { actions.layers.onMove(layer.id, row.number) })
                }
                if (row.number > 1) {
                    add(command(down) { actions.layers.onMove(layer.id, row.number - 2) })
                }
                add(command(hide) { actions.layers.onHidden(layer.id, !layer.hidden) })
                add(command(lock) { actions.layers.onLocked(layer.id, !layer.locked) })
            }
            Box(
                Modifier
                    .layout { measurable, _ ->
                        val placeable = measurable.measure(
                            Constraints.fixed(
                                (track.look.gutter * density).roundToInt(),
                                (row.height * density).roundToInt(),
                            ),
                        )
                        layout(0, 0) {
                            placeable.place(0, (track.y(row.top) * density).roundToInt())
                        }
                    }
                    .semantics {
                        contentDescription = name
                        customActions = commands
                    }
                    .testTag("layer:${layer.id}"),
            )
        }
    }
}

private fun command(label: String, run: () -> Unit) = CustomAccessibilityAction(label) {
    run()
    true
}
