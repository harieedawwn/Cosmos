package app.absentmotion.ui.cosmos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.ai.AiAction
import app.absentmotion.ai.AiTools
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.MainTrack
import app.absentmotion.editor.setVideoSpeed
import app.absentmotion.model.FASTEST_SPEED
import app.absentmotion.model.SLOWEST_SPEED
import app.absentmotion.model.layerSpeed
import app.absentmotion.ui.editor.effects.AiProgressDialog
import app.absentmotion.ui.editor.effects.AiSmoothDialog
import app.absentmotion.ui.editor.panels.SpeedPanel
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import java.util.Locale
import kotlin.math.abs

private enum class CosmosSpeedTab { Normal, Curve, Smooth }

private val SpeedAxis = CosmosPadAxis(
    range = maxOf(0.1f, SLOWEST_SPEED)..minOf(10f, FASTEST_SPEED),
    default = 1f,
    unit = 0.05f,
    snaps = listOf(0.5f, 1f, 2f),
    step = 0.05f,
    unitsPerTick = 0.1f,
)

private val SpeedPresets = listOf(0.5f, 1f, 1.5f, 2f)

/**
 * Cosmos Speed panel matching the mock silhouette (300dp silk tray):
 * tabs as words (`Thường`, `Đường cong`, `Mượt`), right action `Đảo ngược`,
 * centered 30sp speed value, gain-curve tick ruler, quick speed words, check icon.
 */
@Composable
internal fun CosmosSpeedPanel(
    state: EditorState,
    side: CosmosSide = CosmosSide.Edit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layer = state.selected ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ai = remember(state, context, scope) { AiTools(context.applicationContext, state, scope) }
    var tab by remember { mutableStateOf(CosmosSpeedTab.Normal) }
    var fullCurve by remember { mutableStateOf(false) }

    if (fullCurve) {
        Column(modifier.fillMaxSize()) {
            SpeedPanel(state, layer, Modifier.fillMaxWidth().weight(1f))
            CosmosPanelCheckFooter(side = side, onDone = { fullCurve = false })
        }
        return
    }

    val currentSpeed = layer.layerSpeed().coerceIn(SpeedAxis.range.start, SpeedAxis.range.endInclusive)
    val nearestPreset = SpeedPresets.indexOfFirst { abs(it - currentSpeed) < 0.03f }
    val palette = Am.side(side)

    fun applySpeed(next: Float, commit: Boolean) {
        state.setVideoSpeed(next, layer)
        if (commit) {
            state.endGesture()
            if (side == CosmosSide.Edit && MainTrack.contains(state.scene, layer.id)) {
                state.edit { MainTrack.closeGaps(it) }
            }
        }
    }

    Column(modifier.fillMaxSize()) {
        Spacer(Modifier.height(10.dp))
        CosmosPanelTabRow(
            tabs = listOf(
                stringResource(R.string.cosmos_speed_normal),
                stringResource(R.string.cosmos_speed_curve),
                stringResource(R.string.cosmos_speed_smooth),
            ),
            selectedIndex = tab.ordinal,
            side = side,
            trailingLabel = stringResource(R.string.cosmos_cut_reverse),
            onSelect = { idx ->
                val chosen = CosmosSpeedTab.entries[idx]
                if (chosen == CosmosSpeedTab.Smooth) ai.askSmooth()
                else tab = chosen
            },
            onTrailingClick = { ai.apply(AiAction.Reverse) },
        )

        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when (tab) {
                CosmosSpeedTab.Normal, CosmosSpeedTab.Smooth -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CosmosRulerControl(
                        label = stringResource(R.string.cosmos_cut_speed),
                        value = currentSpeed,
                        axis = SpeedAxis,
                        format = ::formatSpeed,
                        side = side,
                        hapticsEnabled = state.settings.vibration,
                        onChange = { v -> applySpeed(v, commit = false) },
                        onCommit = { v -> applySpeed(v, commit = true) },
                    )
                    Spacer(Modifier.height(22.dp))
                    CosmosWordSelector(
                        items = SpeedPresets.map(::formatSpeed),
                        selectedIndex = nearestPreset,
                        side = side,
                        onSelect = { idx -> applySpeed(SpeedPresets[idx], commit = true) },
                    )
                }
                CosmosSpeedTab.Curve -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.cosmos_speed_curve),
                        color = palette.text,
                        style = CosmosType.Value,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(24.dp))
                    Text(
                        text = stringResource(R.string.cosmos_speed_custom_curve),
                        color = palette.accentSoft,
                        style = CosmosType.Tab,
                        modifier = Modifier
                            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { fullCurve = true }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }

        CosmosPanelCheckFooter(side = side, onDone = onDone)
    }

    AiSmoothDialog(ai, state.scene)
    AiProgressDialog(ai)
}

private fun formatSpeed(speed: Float): String {
    val clean = (speed * 20f).toInt() / 20f
    return if (abs(clean - clean.toInt()) < 0.01f) "${clean.toInt()}×"
    else String.format(Locale.US, "%.2f", clean).trimEnd('0').trimEnd('.') + "×"
}
