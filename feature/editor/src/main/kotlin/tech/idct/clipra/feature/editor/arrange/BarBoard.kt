package tech.idct.clipra.feature.editor.arrange

import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateValueAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import tech.idct.clipra.core.data.mine.Arranged
import tech.idct.clipra.core.data.mine.Arrangement
import tech.idct.clipra.core.data.mine.Bar
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.feel.rememberHaptics
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.mine.LocalMine
import tech.idct.clipra.feature.editor.tools.BarItem
import tech.idct.clipra.feature.editor.tools.ToolFace
import tech.idct.clipra.feature.editor.tools.arranged
import tech.idct.clipra.feature.editor.tools.itemsOf

/**
 * The bar and its drawer: a tool is dragged between them, or goes to the other with a tap. With
 * little [room] in view the tools stand closer, so the drawer shows under them.
 */
@Composable
internal fun BarBoard(bar: Bar, room: Dp, onChange: (Arrangement) -> Unit, modifier: Modifier) {
    val close = room < LOW
    val density = LocalDensity.current
    // Closer together, large letters would break inside a word: there they have the usual size.
    val letters = if (close) Density(density.density, minOf(density.fontScale, 1f)) else density
    CompositionLocalProvider(LocalDensity provides letters) {
        Board(bar, if (close) CLOSE else CELL, onChange, modifier)
    }
}

@Composable
private fun Board(bar: Bar, least: Dp, onChange: (Arrangement) -> Unit, modifier: Modifier) {
    val mine = LocalMine.current
    val haptics = rememberHaptics()
    val items = remember(bar) { itemsOf(bar).associateBy { it.id } }
    val state = remember(bar) {
        val now = mine.arranged(bar)
        ArrangeState(Arranged(now.shown.map { it.id }, now.hidden.map { it.id }), onChange)
    }
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = (maxWidth / least).toInt().coerceIn(3, 10)
        val cell = maxWidth / columns
        val row = 37.dp + with(density) { LINES.toDp() }
        val label = 34.dp * density.fontScale.coerceAtLeast(1f)
        with(density) {
            SideEffect {
                state.columns = columns
                state.cell = cell.toPx()
                state.row = row.toPx()
                state.between = label.toPx()
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(with(density) { state.height.toDp() })
                .pointerInput(state) {
                    boardGestures(
                        toolAt = state::toolAt,
                        onTap = {
                            haptics.tick()
                            state.flip(it)
                        },
                        onPickUp = { id, at ->
                            haptics.hold()
                            state.pickUp(id, at)
                        },
                        onMove = { if (state.move(it)) haptics.tick() },
                        onDrop = state::drop,
                    )
                }
                .testTag("arrange-board"),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(with(density) { (state.drawerTop - state.between).toDp() })
                    .clip(ClipraTheme.shapes.card)
                    .background(ClipraTheme.colors.trayControl),
            )
            Text(
                text = stringResource(R.string.editor_arrange_drawer),
                style = ClipraTheme.typography.sectionLabel,
                color = ClipraTheme.colors.textSecondary,
                modifier = Modifier.offset {
                    Offset(4.dp.toPx(), state.drawerTop - state.between + 11.dp.toPx()).round()
                },
            )
            items.values.forEach { item ->
                key(item.id) { Tile(item, state, Modifier.size(cell, row)) }
            }
        }
    }
}

/** A tool in its place, or under the finger that holds it. */
@Composable
private fun Tile(item: BarItem, state: ArrangeState, modifier: Modifier) {
    val held = state.held == item.id
    val shown = item.id in state.shown
    val place by animateValueAsState(
        targetValue = state.place(item.id),
        typeConverter = Offset.VectorConverter,
        animationSpec = tween(Feel.PANEL_MS),
        label = "place",
    )
    val out = stringResource(R.string.editor_arrange_show)
    val away = stringResource(R.string.editor_arrange_hide)
    val earlier = stringResource(R.string.editor_arrange_earlier)
    val later = stringResource(R.string.editor_arrange_later)
    ToolFace(
        stringResource(item.label),
        item.icon,
        modifier
            .zIndex(if (held) 1f else 0f)
            .offset { (if (held) state.finger + state.grip else place).round() }
            .graphicsLayer {
                val scale = if (held) 1.12f else 1f
                scaleX = scale
                scaleY = scale
                alpha = if (shown || held) 1f else 0.72f
            }
            .then(
                if (held) {
                    Modifier.background(
                        ClipraTheme.colors.surfaceRaised,
                        ClipraTheme.shapes.segment,
                    )
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick(if (shown) away else out) { state.flip(item.id).let { true } }
                if (shown) {
                    customActions = listOf(
                        CustomAccessibilityAction(earlier) { state.step(item.id, -1).let { true } },
                        CustomAccessibilityAction(later) { state.step(item.id, 1).let { true } },
                    )
                }
            }
            .testTag("arrange:${item.id}"),
    )
}

private val CELL = 64.dp
private val CLOSE = 48.dp
private val LOW = 230.dp
