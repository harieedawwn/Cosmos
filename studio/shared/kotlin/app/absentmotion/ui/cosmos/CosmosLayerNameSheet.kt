package app.absentmotion.ui.cosmos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.absentmotion.R
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.MultiSelect
import app.absentmotion.editor.toggleHidden
import app.absentmotion.editor.toggleLock
import app.absentmotion.model.shownName
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType

/**
 * Compact dark sheet opened by tapping a layer's name in Effect mode (P22).
 * Exposes hide/show, lock/unlock, reorder (up/down/front/back), and "Thêm" (full LayerMenu).
 */
@Composable
internal fun CosmosLayerNameSheet(
    state: EditorState,
    layerId: Long,
    onDismiss: () -> Unit,
    onOpenFullMenu: () -> Unit,
    onOpenParent: () -> Unit = {},
) {
    val layer = state.scene.layer(layerId) ?: run {
        onDismiss()
        return
    }
    val palette = Am.side(CosmosSide.Effect)
    val layers = state.scene.layers
    val index = layers.indexOfFirst { it.id == layerId }
    val canMoveUp = index in 0 until layers.lastIndex
    val canMoveDown = index > 0

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.trayTint)
                .padding(vertical = 12.dp),
        ) {
            Text(
                layer.shownName(),
                color = palette.text,
                style = CosmosType.Section,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = CosmosSideMargin, vertical = 10.dp),
            )
            SheetActionRow(
                label = stringResource(if (layer.hidden) R.string.cosmos_layer_show else R.string.cosmos_layer_hide),
                color = palette.text,
            ) {
                state.toggleHidden(layerId)
                onDismiss()
            }
            SheetActionRow(
                label = stringResource(if (layer.locked || layer.timingLocked) R.string.cosmos_layer_unlock else R.string.cosmos_layer_lock),
                color = palette.text,
            ) {
                state.toggleLock(layerId)
                onDismiss()
            }
            Spacer(Modifier.height(8.dp))
            SheetActionRow(
                label = stringResource(R.string.cosmos_layer_move_up),
                color = if (canMoveUp) palette.text else palette.off,
                enabled = canMoveUp,
            ) {
                state.edit { it.reorder(layerId, index + 1) }
                onDismiss()
            }
            SheetActionRow(
                label = stringResource(R.string.cosmos_layer_move_down),
                color = if (canMoveDown) palette.text else palette.off,
                enabled = canMoveDown,
            ) {
                state.edit { it.reorder(layerId, index - 1) }
                onDismiss()
            }
            SheetActionRow(
                label = stringResource(R.string.cosmos_layer_to_front),
                color = if (canMoveUp) palette.text else palette.off,
                enabled = canMoveUp,
            ) {
                state.edit { it.reorder(layerId, layers.lastIndex) }
                onDismiss()
            }
            SheetActionRow(
                label = stringResource(R.string.cosmos_layer_to_back),
                color = if (canMoveDown) palette.text else palette.off,
                enabled = canMoveDown,
            ) {
                state.edit { it.reorder(layerId, 0) }
                onDismiss()
            }
            Spacer(Modifier.height(8.dp))
            SheetActionRow(
                label = stringResource(R.string.structure_link_parent),
                color = palette.text,
                enabled = !layer.locked,
            ) {
                MultiSelect.clear()
                state.selectedId = layerId
                onDismiss()
                onOpenParent()
            }
            SheetActionRow(
                label = stringResource(R.string.cosmos_layer_more),
                color = palette.accentSoft,
            ) {
                if (!layer.locked) {
                    MultiSelect.clear()
                    state.selectedId = layerId
                }
                onDismiss()
                onOpenFullMenu()
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    label: String,
    color: androidx.compose.ui.graphics.Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = CosmosSideMargin),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = color, style = CosmosType.Row, maxLines = 1)
        }
    }
}
