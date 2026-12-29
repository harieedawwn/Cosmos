package app.absentmotion.ui.cosmos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.ai.AiAction
import app.absentmotion.ai.AiTools
import app.absentmotion.audio.MAX_GAIN
import app.absentmotion.audio.gain
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.extractAudio
import app.absentmotion.editor.setGain
import app.absentmotion.ui.editor.effects.AiNoiseDialog
import app.absentmotion.ui.editor.effects.AiProgressDialog
import app.absentmotion.ui.editor.effects.AiStemsDialog
import app.absentmotion.ui.theme.CosmosSide
import kotlin.math.abs
import kotlin.math.roundToInt

private val VolumeAxis = CosmosPadAxis(
    range = 0f..(MAX_GAIN * 100f),
    default = 100f,
    unit = 1f,
    snaps = listOf(0f, 100f, 200f),
    step = 1f,
    unitsPerTick = 5f,
)

private val VolumePresets = listOf(0, 50, 100, 150, 200)

/**
 * Cosmos Volume panel matching the mock silhouette (300dp silk tray):
 * tabs as words (`Âm lượng`, `Lọc ồn`, `Tách`), right action `Cắt nhịp`,
 * centered 30sp percentage, gain-curve tick ruler, quick preset words, check icon.
 */
@Composable
internal fun CosmosVolumePanel(
    state: EditorState,
    side: CosmosSide = CosmosSide.Edit,
    onOpenBeatCut: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layer = state.selected ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ai = remember(state, context, scope) { AiTools(context.applicationContext, state, scope) }
    val percent = (layer.gain * 100f).roundToInt()
    val nearestPreset = VolumePresets.indexOfFirst { abs(it - percent) <= 2 }
    val isVideo = layer.mediaFill?.video == true

    Column(modifier.fillMaxSize()) {
        Spacer(Modifier.height(10.dp))
        CosmosPanelTabRow(
            tabs = listOf(
                stringResource(R.string.cosmos_sound_volume),
                stringResource(R.string.cosmos_sound_denoise),
                stringResource(if (isVideo) R.string.cosmos_cut_extract else R.string.cosmos_sound_stems),
            ),
            selectedIndex = 0,
            side = side,
            trailingLabel = stringResource(R.string.cosmos_sound_beat_cut),
            onSelect = { idx ->
                when (idx) {
                    1 -> ai.apply(AiAction.Noise)
                    2 -> if (isVideo) state.extractAudio(layer.id) else ai.apply(AiAction.Stems)
                }
            },
            onTrailingClick = onOpenBeatCut,
        )

        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CosmosRulerControl(
                    label = stringResource(R.string.cosmos_sound_volume),
                    value = percent.toFloat(),
                    axis = VolumeAxis,
                    format = { "${it.roundToInt()}%" },
                    side = side,
                    hapticsEnabled = state.settings.vibration,
                    onChange = { v -> state.setGain(v / 100f, "gain") },
                    onCommit = { v ->
                        state.setGain(v / 100f, "gain")
                        state.endGesture()
                    },
                )
                Spacer(Modifier.height(22.dp))
                CosmosWordSelector(
                    items = VolumePresets.map { "$it%" },
                    selectedIndex = nearestPreset,
                    side = side,
                    onSelect = { idx -> state.setGain(VolumePresets[idx] / 100f) },
                )
            }
        }

        CosmosPanelCheckFooter(side = side, onDone = onDone)
    }

    AiNoiseDialog(ai)
    AiStemsDialog(ai)
    AiProgressDialog(ai)
}
