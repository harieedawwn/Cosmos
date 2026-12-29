package app.absentmotion.ui.cosmos

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType

internal val ValuePanelCheckHeight = 64.dp
internal val ValuePanelCheckBottomPad = 20.dp
internal val ValuePanelHeaderHeight = 44.dp
internal val ValuePanelTopPad = 10.dp

/**
 * Keyframe controls at the top right of every keyframeable Cosmos [ValuePanel]:
 * diamond toggles a keyframe at the playhead; when at least one keyframe exists,
 * previous and next arrows sit beside it for one-tap jumping.
 */
data class ValuePanelKeyframes(
    val onKeyframe: Boolean,
    val count: Int,
    val canPrev: Boolean,
    val canNext: Boolean,
    val onToggle: () -> Unit,
    val onPrev: () -> Unit,
    val onNext: () -> Unit,
    val enabled: Boolean = true,
)

/**
 * The single shared panel form across Cosmos Edit and Effect (P24, docs/DESIGN.md):
 * - Top word tabs at 22dp side margin
 * - Right keyframe diamond (+ prev/next arrows once keyed) OR a trailing word action
 * - Fixed middle zone for pad, ruler, curve handles, or compact option rows
 * - Optional curve strip right above the footer (38dp + 8dp spacing)
 * - Check icon always anchored at the exact same bottom spot (`bottom - 42dp`).
 */
@Composable
internal fun ValuePanel(
    tabs: List<String>,
    selectedIndex: Int,
    side: CosmosSide,
    onSelectTab: (Int) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    keyframes: ValuePanelKeyframes? = null,
    trailingLabel: String? = null,
    trailingActive: Boolean = false,
    onTrailingClick: (() -> Unit)? = null,
    bottomStrip: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        Spacer(Modifier.height(ValuePanelTopPad))
        ValuePanelHeader(
            tabs = tabs,
            selectedIndex = selectedIndex,
            side = side,
            onSelectTab = onSelectTab,
            keyframes = keyframes,
            trailingLabel = trailingLabel,
            trailingActive = trailingActive,
            onTrailingClick = onTrailingClick,
        )
        Box(
            Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center,
            content = content,
        )
        if (bottomStrip != null) {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                bottomStrip()
            }
        }
        ValuePanelCheckFooter(side = side, onDone = onDone)
    }
}

@Composable
internal fun ValuePanelHeader(
    tabs: List<String>,
    selectedIndex: Int,
    side: CosmosSide,
    onSelectTab: (Int) -> Unit,
    keyframes: ValuePanelKeyframes? = null,
    trailingLabel: String? = null,
    trailingActive: Boolean = false,
    onTrailingClick: (() -> Unit)? = null,
) {
    val palette = Am.side(side)
    val tabGap = when {
        tabs.size >= 5 -> 14.dp
        keyframes != null && keyframes.count > 0 -> 16.dp
        else -> 18.dp
    }
    val endPad = if (keyframes != null) 8.dp else 22.dp
    Row(
        Modifier
            .fillMaxWidth()
            .height(ValuePanelHeaderHeight)
            .padding(start = 22.dp, end = endPad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .padding(end = if (keyframes != null || trailingLabel != null) 10.dp else 0.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(tabGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { idx, label ->
                val active = idx == selectedIndex
                val source = remember { MutableInteractionSource() }
                Text(
                    text = label,
                    color = if (active) palette.text else palette.second,
                    style = CosmosType.Tab.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium),
                    maxLines = 1,
                    modifier = Modifier
                        .clickable(source, null, role = Role.Tab) { onSelectTab(idx) }
                        .padding(vertical = 8.dp)
                        .semantics { selected = active },
                )
            }
        }
        if (keyframes != null) {
            ValueKeyframeCluster(keyframes, side)
        } else if (trailingLabel != null && onTrailingClick != null) {
            val source = remember { MutableInteractionSource() }
            Text(
                text = trailingLabel,
                color = if (trailingActive) palette.accent else palette.accentSoft,
                style = CosmosType.Tab,
                maxLines = 1,
                modifier = Modifier
                    .clickable(source, null, role = Role.Button, onClick = onTrailingClick)
                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun ValueKeyframeCluster(
    kf: ValuePanelKeyframes,
    side: CosmosSide,
) {
    val palette = Am.side(side)
    val prevDesc = stringResource(R.string.cosmos_kf_prev)
    val nextDesc = stringResource(R.string.cosmos_kf_next)
    val toggleDesc = stringResource(if (kf.onKeyframe) R.string.a11y_remove_keyframe else R.string.a11y_add_keyframe)

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (kf.count > 0) {
            val prevColor = if (kf.canPrev && kf.enabled) palette.text else palette.off
            val prevSource = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .size(width = 36.dp, height = 44.dp)
                    .clickable(prevSource, null, enabled = kf.canPrev && kf.enabled, role = Role.Button, onClick = kf.onPrev)
                    .semantics { contentDescription = prevDesc }
                    .testTag("cosmos-kf-prev"),
                contentAlignment = Alignment.Center,
            ) {
                KeyframeChevron(next = false, color = prevColor)
            }
        }
        val toggleSource = remember { MutableInteractionSource() }
        val diamondColor = if (kf.enabled) palette.text else palette.off
        Box(
            Modifier
                .size(44.dp)
                .clickable(toggleSource, null, enabled = kf.enabled, role = Role.Button, onClick = kf.onToggle)
                .semantics { contentDescription = toggleDesc }
                .testTag("cosmos-kf-toggle"),
            contentAlignment = Alignment.Center,
        ) {
            KeyframeDiamondIcon(
                onKeyframe = kf.onKeyframe,
                color = diamondColor,
                cutout = palette.ground,
            )
        }
        if (kf.count > 0) {
            val nextColor = if (kf.canNext && kf.enabled) palette.text else palette.off
            val nextSource = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .size(width = 36.dp, height = 44.dp)
                    .clickable(nextSource, null, enabled = kf.canNext && kf.enabled, role = Role.Button, onClick = kf.onNext)
                    .semantics { contentDescription = nextDesc }
                    .testTag("cosmos-kf-next"),
                contentAlignment = Alignment.Center,
            ) {
                KeyframeChevron(next = true, color = nextColor)
            }
        }
    }
}

@Composable
internal fun KeyframeDiamondIcon(
    onKeyframe: Boolean,
    color: Color,
    cutout: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.size(22.dp)) {
        val u = size.minDimension / 24f
        val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(12f * u, 4f * u)
            lineTo(20f * u, 12f * u)
            lineTo(12f * u, 20f * u)
            lineTo(4f * u, 12f * u)
            close()
        }
        if (onKeyframe) {
            drawPath(path, color)
            drawLine(cutout, androidx.compose.ui.geometry.Offset(9f * u, 12f * u), androidx.compose.ui.geometry.Offset(15f * u, 12f * u), 1.6.dp.toPx(), StrokeCap.Round)
        } else {
            drawPath(path, color, style = stroke)
            drawLine(color, androidx.compose.ui.geometry.Offset(12f * u, 9f * u), androidx.compose.ui.geometry.Offset(12f * u, 15f * u), 1.6.dp.toPx(), StrokeCap.Round)
            drawLine(color, androidx.compose.ui.geometry.Offset(9f * u, 12f * u), androidx.compose.ui.geometry.Offset(15f * u, 12f * u), 1.6.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
private fun KeyframeChevron(next: Boolean, color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val u = size.minDimension / 24f
        val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            if (next) {
                moveTo(10f * u, 7.5f * u)
                lineTo(14.5f * u, 12f * u)
                lineTo(10f * u, 16.5f * u)
            } else {
                moveTo(14f * u, 7.5f * u)
                lineTo(9.5f * u, 12f * u)
                lineTo(14f * u, 16.5f * u)
            }
        }
        drawPath(p, color, style = stroke)
    }
}

@Composable
internal fun ValuePanelCheckFooter(
    side: CosmosSide,
    onDone: () -> Unit,
) {
    val palette = Am.side(side)
    val source = remember { MutableInteractionSource() }
    val doneDesc = stringResource(R.string.cosmos_done)
    Box(
        Modifier
            .fillMaxWidth()
            .height(ValuePanelCheckHeight)
            .padding(bottom = ValuePanelCheckBottomPad),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(CosmosTouchSize)
                .clickable(source, null, role = Role.Button, onClick = onDone)
                .semantics { contentDescription = doneDesc }
                .testTag("cosmos-panel-done"),
            contentAlignment = Alignment.Center,
        ) {
            CosmosCheckIcon(palette.text)
        }
    }
}

/**
 * Compact 30dp focused layer bar with rotated white keyframe diamonds right above the Effect silk tray
 * (matching docs/ref/mock/mock.html line 49). Reads playhead inside the draw block only.
 */
@Composable
internal fun CosmosFocusedKeyframeBar(
    state: app.absentmotion.editor.EditorState,
    side: CosmosSide,
    modifier: Modifier = Modifier,
) {
    val layer = state.selected ?: return
    val ref = state.keyTarget?.ref ?: return
    val keys = layer.keyframes(ref)
    if (keys.isEmpty() || side != CosmosSide.Effect) return
    val palette = Am.side(side)
    val label = layer.label.ifBlank { layer.kind }
    val spanMs = (layer.endTime - layer.startTime).coerceAtLeast(1)

    Box(
        modifier
            .fillMaxWidth()
            .height(42.dp)
            .padding(horizontal = 34.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.layout.Row(
            Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(7.dp))
                .background(palette.titleBar),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = palette.onTitleBar,
                style = CosmosType.Detail.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 10.dp, end = 8.dp).widthIn(max = 104.dp),
            )
            Box(Modifier.weight(1f).fillMaxHeight())
        }
        Canvas(Modifier.fillMaxWidth().height(30.dp)) {
            val playU = ((state.sampleMs - layer.startTime).toFloat() / spanMs).coerceIn(0f, 1f)
            val half = 5.dp.toPx()
            val cy = size.height / 2f
            val startX = 112.dp.toPx().coerceAtMost(size.width * 0.45f)
            val usableW = (size.width - startX - 14.dp.toPx()).coerceAtLeast(1f)
            keys.forEach { kf ->
                val x = startX + kf.t.coerceIn(0f, 1f) * usableW
                val diamond = Path().apply {
                    moveTo(x, cy - half)
                    lineTo(x + half, cy)
                    lineTo(x, cy + half)
                    lineTo(x - half, cy)
                    close()
                }
                drawPath(diamond, palette.keyframe)
                drawPath(diamond, palette.keyframeEdge, style = Stroke(1.5.dp.toPx()))
            }
            val px = startX + playU * usableW
            drawLine(
                color = palette.text,
                start = androidx.compose.ui.geometry.Offset(px, -6.dp.toPx()),
                end = androidx.compose.ui.geometry.Offset(px, size.height + 6.dp.toPx()),
                strokeWidth = 1.5.dp.toPx(),
            )
        }
    }
}
