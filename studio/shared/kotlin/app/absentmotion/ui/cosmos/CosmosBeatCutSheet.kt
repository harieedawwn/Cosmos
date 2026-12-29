package app.absentmotion.ui.cosmos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.audio.soundUri
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.MainTrack
import app.absentmotion.editor.analyzeLayerBeats
import app.absentmotion.model.shownName
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import kotlinx.coroutines.CancellationException

private val BeatSteps = listOf(1, 2, 4, 8)

/**
 * Cosmos "Cắt theo nhịp" panel inside the 300dp silk tray (docs/phases/P23-edit.md):
 * picks an audio track, analyzes beats via [analyzeLayerBeats] (`ai/BeatModel` or `audio/Beats`),
 * lets user choose every 1, 2, 4 or 8 beats, and cuts main-track clips in one undo step.
 */
@Composable
internal fun CosmosBeatCutPanel(
    state: EditorState,
    side: CosmosSide = CosmosSide.Edit,
    onAddMusic: () -> Unit = {},
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = Am.side(side)
    val audioClips = remember(state.scene.node) {
        state.scene.layers.filter { it.soundUri != null }
    }
    var audioIdx by remember(audioClips.size) {
        val selectedPos = audioClips.indexOfFirst { it.id == state.selectedId }
        mutableIntStateOf(selectedPos.coerceAtLeast(0))
    }
    var stepIdx by remember { mutableIntStateOf(1) } // Default: 2 beats
    var beatTimes by remember { mutableStateOf<List<Double>>(emptyList()) }
    var analyzing by remember { mutableStateOf(false) }

    val audio = audioClips.getOrNull(audioIdx)
    LaunchedEffect(audio?.id, audio?.startTime, audio?.endTime) {
        if (audio == null) {
            beatTimes = emptyList()
            analyzing = false
            return@LaunchedEffect
        }
        analyzing = true
        try {
            val analysis = analyzeLayerBeats(context, state.scene, audio)
            val hits = analysis.pick().map { audio.startTime + it.atMs }
            beatTimes = hits
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            beatTimes = emptyList()
        } finally {
            analyzing = false
        }
    }

    val every = BeatSteps[stepIdx]
    val steppedCount = if (beatTimes.isEmpty()) 0 else ((beatTimes.size - 1) / every + 1)

    Column(modifier.fillMaxSize()) {
        Spacer(Modifier.height(10.dp))
        CosmosPanelTabRow(
            tabs = if (audioClips.isEmpty()) {
                listOf(stringResource(R.string.cosmos_sound_beat_cut))
            } else {
                audioClips.map { it.shownName() }
            },
            selectedIndex = audioIdx.coerceIn(0, maxOf(0, audioClips.lastIndex)),
            side = side,
            trailingLabel = if (beatTimes.isNotEmpty()) stringResource(R.string.cosmos_beat_apply) else null,
            trailingActive = beatTimes.isNotEmpty(),
            onSelect = { if (audioClips.isNotEmpty()) audioIdx = it },
            onTrailingClick = {
                if (beatTimes.isNotEmpty()) {
                    state.edit { MainTrack.cutOnBeats(it, beatTimes, every) }
                    onDone()
                }
            },
        )

        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                audio == null -> CosmosStateInline(
                    state = CosmosNoticeState.NoSound,
                    side = side,
                    onAction = onAddMusic,
                )
                analyzing -> Text(
                    stringResource(R.string.cosmos_beat_analyzing),
                    color = palette.second,
                    style = CosmosType.Tab,
                )
                else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$steppedCount",
                        color = palette.text,
                        style = CosmosType.Value,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(26.dp))
                    CosmosWordSelector(
                        items = listOf(
                            stringResource(R.string.cosmos_beat_every_1),
                            stringResource(R.string.cosmos_beat_every_2),
                            stringResource(R.string.cosmos_beat_every_4),
                            stringResource(R.string.cosmos_beat_every_8),
                        ),
                        selectedIndex = stepIdx,
                        side = side,
                        onSelect = { stepIdx = it },
                    )
                }
            }
        }

        CosmosPanelCheckFooter(
            side = side,
            onDone = {
                if (beatTimes.isNotEmpty()) {
                    state.edit { MainTrack.cutOnBeats(it, beatTimes, every) }
                }
                onDone()
            },
        )
    }
}
