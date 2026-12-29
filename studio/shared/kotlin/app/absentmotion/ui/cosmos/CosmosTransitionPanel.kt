package app.absentmotion.ui.cosmos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.editor.EditorState
import app.absentmotion.model.MOTION_MAX_MS
import app.absentmotion.model.MOTION_MIN_MS
import app.absentmotion.model.MotionSlot
import app.absentmotion.model.TransitionKind
import app.absentmotion.model.motion
import app.absentmotion.model.withTransition
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import kotlin.math.roundToInt

private val DurationAxis = CosmosPadAxis(
    range = MOTION_MIN_MS.toFloat()..MOTION_MAX_MS.toFloat(),
    default = 500f,
    unit = 50f,
    snaps = listOf(300f, 500f, 1000f),
    step = 50f,
    unitsPerTick = 25f,
)

/**
 * Cosmos Transition panel inside the 300dp silk tray (docs/spec/product.md):
 * `Mờ dần` and `Qua màn đen` first, all other engine transitions behind `Thêm`.
 */
@Composable
internal fun CosmosTransitionPanel(
    state: EditorState,
    cut: Pair<Long, Long>?,
    side: CosmosSide = CosmosSide.Edit,
    onOpenMore: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = Am.side(side)
    if (cut == null) {
        Column(modifier.fillMaxSize()) {
            Spacer(Modifier.height(10.dp))
            CosmosPanelTabRow(
                tabs = listOf(stringResource(R.string.cosmos_tool_transition)),
                selectedIndex = 0,
                side = side,
                onSelect = {},
            )
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.cosmos_transition_no_cut),
                    color = palette.second,
                    style = CosmosType.Tab,
                )
            }
            CosmosPanelCheckFooter(side = side, onDone = onDone)
        }
        return
    }

    val (aId, bId) = cut
    val record = state.scene.layer(bId)?.motion(MotionSlot.In)?.takeIf { it.transition && it.partner == aId }
    val current = TransitionKind.of(record?.id)
    var ms by remember(aId, bId) { mutableIntStateOf(record?.ms ?: 500) }
    val choices = listOf<TransitionKind?>(null, TransitionKind.CrossDissolve, TransitionKind.DipBlack)
    val selectedIdx = choices.indexOf(current).coerceAtLeast(0)

    fun apply(kind: TransitionKind?, lengthMs: Int, key: Any? = null) {
        state.edit(key) { s -> s.withTransition(aId, bId, kind, lengthMs).scene }
    }

    Column(modifier.fillMaxSize()) {
        Spacer(Modifier.height(10.dp))
        CosmosPanelTabRow(
            tabs = listOf(
                stringResource(R.string.cosmos_transition_none),
                stringResource(R.string.cosmos_transition_fade),
                stringResource(R.string.cosmos_transition_black),
            ),
            selectedIndex = selectedIdx,
            side = side,
            trailingLabel = stringResource(R.string.cosmos_layer_more),
            onSelect = { idx ->
                val kind = choices[idx]
                apply(kind, ms)
            },
            onTrailingClick = onOpenMore,
        )

        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            CosmosRulerControl(
                label = stringResource(R.string.cosmos_transition_duration),
                value = ms.toFloat(),
                axis = DurationAxis,
                format = { "${(it / 1000f).let { s -> if (s >= 1f) String.format(java.util.Locale.US, "%.1fs", s) else "${it.roundToInt()} ms" }}" },
                side = side,
                hapticsEnabled = state.settings.vibration,
                onChange = { v ->
                    ms = v.roundToInt()
                    if (current != null) apply(current, ms, "cosmos-transition")
                },
                onCommit = { v ->
                    ms = v.roundToInt()
                    if (current != null) apply(current, ms, "cosmos-transition")
                    state.endGesture()
                },
            )
        }

        CosmosPanelCheckFooter(side = side, onDone = onDone)
    }
}
