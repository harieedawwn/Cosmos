package app.absentmotion.ui.cosmos

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.absentmotion.R
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.FullColor
import app.absentmotion.editor.KeyTarget
import app.absentmotion.model.PropRef
import app.absentmotion.model.formatColor
import app.absentmotion.ui.theme.CosmosSide

/**
 * Cosmos Fill colour panel inside [ValuePanel] (P24):
 * flat colour swatches + full picker trigger, keyframe diamond on the right.
 */
@Composable
internal fun CosmosFillPanel(
    state: EditorState,
    side: CosmosSide = CosmosSide.Effect,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layer = state.selected ?: return
    val target = KeyTarget(PropRef.FillColor, formatColor(layer.fillColor), "color")
    SideEffect { state.keyTarget = target }

    ValuePanel(
        tabs = listOf(stringResource(R.string.cosmos_border_color)),
        selectedIndex = 0,
        side = side,
        onSelectTab = {},
        onDone = onDone,
        keyframes = cosmosKeyframesOf(state, layer, target),
        modifier = modifier,
    ) {
        CosmosColorSwatchRow(
            selectedArgb = layer.fillColor,
            side = side,
            onPick = { argb -> state.editSelected { it.withFill("color", argb) } },
            onMore = {
                state.fullColor = FullColor(layer.fillColor) { c, drag ->
                    state.editSelected(if (drag) "cosmos-fill-c" else null) { it.withFill("color", c) }
                }
            },
        )
    }
}
