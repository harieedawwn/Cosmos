package tech.idct.clipra.feature.editor.arrange

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import tech.idct.clipra.core.data.mine.Arranged
import tech.idct.clipra.core.data.mine.Arrangement
import tech.idct.clipra.core.data.mine.Bar
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.feel.rememberHaptics
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.mine.LocalMine
import tech.idct.clipra.feature.editor.tools.BarItem
import tech.idct.clipra.feature.editor.tools.ToolFace
import tech.idct.clipra.feature.editor.tools.arranged
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The column and the line of each petal, clockwise from the top, where they stand in rows. */
private val ROWS = listOf(1 to 0, 2 to 0, 2 to 1, 1 to 1, 0 to 1, 0 to 0)

/**
 * The six petals where they open, and the drawer. A petal always stands in each place, so tools
 * change places: one is dragged onto another, or both are tapped. Where the flower is higher than
 * the [room] in view, they stand in two rows: the upper three over the lower three.
 */
@Composable
internal fun PetalBoard(bar: Bar, room: Dp, onChange: (Arrangement) -> Unit, modifier: Modifier) {
    val now = LocalMine.current.arranged(bar)
    val haptics = rememberHaptics()
    var picked by remember { mutableStateOf<String?>(null) }
    var finger by remember { mutableStateOf<Offset?>(null) }
    val swap by rememberUpdatedState { from: String, to: String ->
        if (from != to) {
            haptics.tick()
            onChange(Arranged(now.shown.map { it.id }, now.hidden.map { it.id }).swapped(from, to))
        }
    }
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val row = 37.dp + with(density) { LINES.toDp() }
        val columns = (maxWidth / 64.dp).toInt().coerceIn(3, 10)
        val cell = maxWidth / columns
        val around = 40.dp + row / 2
        val rows = around * 2 + row > room
        val flower = if (rows) row * 2 else around * 2 + row
        val top = flower + 34.dp * density.fontScale.coerceAtLeast(1f)
        val lines = (now.hidden.size + columns - 1) / columns
        val places = remember(now.shown, now.hidden, maxWidth, rows, density) {
            with(density) {
                val middle = Offset(maxWidth.toPx() / 2, flower.toPx() / 2)
                val half = Offset(cell.toPx() / 2, row.toPx() / 2)
                now.shown.mapIndexed { i, item ->
                    if (rows) {
                        val (column, line) = ROWS[i % ROWS.size]
                        val third = maxWidth.toPx() / 3
                        val x = third * (column + 0.5f) - half.x
                        return@mapIndexed item.id to Offset(x, line * row.toPx())
                    }
                    // Clockwise from the top, as the flower opens.
                    val angle = (i * 60 - 90) * PI / 180
                    val way = Offset(cos(angle).toFloat() * 1.12f, sin(angle).toFloat())
                    item.id to middle + way * around.toPx() - half
                }.toMap() + now.hidden.mapIndexed { i, item ->
                    val at = Offset(i % columns * cell.toPx(), i / columns * row.toPx())
                    item.id to at + Offset(0f, top.toPx())
                }
            }
        }
        val current by rememberUpdatedState(places)
        val size = with(density) { Offset(cell.toPx(), row.toPx()) }
        val toolAt = { at: Offset ->
            current.entries.firstOrNull { (_, place) ->
                val from = at - place
                from.x >= 0 && from.x < size.x && from.y >= 0 && from.y < size.y
            }?.key
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(top + row * lines)
                .pointerInput(bar, size) {
                    boardGestures(
                        toolAt = toolAt,
                        onTap = { id ->
                            val first = picked
                            picked = if (first == null) id else null
                            if (first != null) swap(first, id)
                        },
                        onPickUp = { id, at ->
                            haptics.hold()
                            if (picked == null) {
                                picked = id
                                finger = at
                            }
                        },
                        onMove = { if (finger != null) finger = it },
                        onDrop = {
                            val to = finger?.let(toolAt)
                            val from = picked
                            if (finger != null) picked = null
                            finger = null
                            if (from != null && to != null) swap(from, to)
                        },
                    )
                }
                .testTag("petal-board"),
        ) {
            Text(
                text = stringResource(R.string.editor_arrange_drawer),
                style = ClipraTheme.typography.sectionLabel,
                color = ClipraTheme.colors.textSecondary,
                modifier = Modifier.offset(4.dp, flower + 11.dp),
            )
            (now.shown + now.hidden).forEach { item ->
                key(item.id) {
                    val held = picked == item.id
                    Petal(
                        item,
                        held,
                        open = item in now.shown,
                        Modifier
                            .zIndex(if (held) 1f else 0f)
                            .offset {
                                val at = finger.takeIf { held }?.let { it - size / 2f }
                                (at ?: places.getValue(item.id)).round()
                            }
                            .size(cell, row)
                            .semantics(mergeDescendants = true) {
                                role = Role.Button
                                selected = held
                                onClick {
                                    val first = picked
                                    picked = if (first == null) item.id else null
                                    if (first != null) swap(first, item.id)
                                    true
                                }
                            }
                            .testTag("arrange:${item.id}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun Petal(item: BarItem, held: Boolean, open: Boolean, modifier: Modifier) {
    val colors = ClipraTheme.colors
    val ground = when {
        held -> Modifier.background(colors.accentSelectedBorder, ClipraTheme.shapes.card)
        open -> Modifier.background(colors.trayControl, CircleShape)
        else -> Modifier.graphicsLayer { alpha = 0.72f }
    }
    ToolFace(stringResource(item.label), item.icon, modifier.then(ground))
}
