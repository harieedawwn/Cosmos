package tech.idct.clipra.feature.editor.track

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.theme.ClipraColors
import tech.idct.clipra.core.designsystem.theme.ClipraTypography
import tech.idct.clipra.core.model.ClipType

/** Draws the layers' names beside their bars: what each holds, and whether it is hidden or locked. */
class GutterPainter(
    private val colors: ClipraColors,
    private val type: ClipraTypography,
    private val measurer: TextMeasurer,
    private val kinds: Map<ClipType, VectorPainter>,
    private val hidden: VectorPainter,
    private val locked: VectorPainter,
) {
    private class Name(val words: String, val room: Int, val text: TextLayoutResult)

    private val names = HashMap<String, Name>()

    fun DrawScope.draw(model: TrackModel, state: TrackState, choice: TrackChoice) {
        val chosen = model.clip(choice.selectedId)?.row
        val order = state.order
        clipRect(top = model.look.ruler * density) {
            for (i in model.rows.indices) {
                val row = model.rows[i]
                if (order?.row?.number == row.number) continue
                drawName(row, state.y(row.top), i == chosen, carried = false)
            }
            if (order != null) {
                drawTarget(model, state, order)
                drawName(order.row, state.y(order.top), chosen = true, carried = true)
            }
        }
    }

    private fun DrawScope.drawName(row: TrackRow, y: Float, chosen: Boolean, carried: Boolean) {
        val layer = row.layer ?: return
        val first = row.clips.firstOrNull() ?: return
        val top = y * density
        val height = row.height * density
        val width = TrackLook.Layers.gutter * density
        if (top > size.height || top + height < 0) return
        if (chosen) {
            drawRoundRect(
                color = if (carried) colors.surfaceRaised else colors.trayControl,
                topLeft = Offset(4 * density, top),
                size = Size(width - 8 * density, height),
                cornerRadius = CornerRadius(TrackPainter.CORNER * density),
            )
        }
        val tint = if (row.faint) colors.textDisabled else colors.textPrimary
        kinds[first.clip.type]?.let { icon(it, 12f, top, height, KIND, tint) }
        var end = TrackLook.Layers.gutter - 6f
        if (row.locked) {
            icon(locked, end - SIGN, top, height, SIGN, colors.textSecondary)
            end -= SIGN + 6
        }
        if (row.faint) {
            icon(hidden, end - SIGN, top, height, SIGN, colors.textSecondary)
            end -= SIGN + 6
        }
        val room = ((end - NAME_AT) * density).toInt().coerceAtLeast(1)
        val text = name(layer.id, first.label, room)
        val at = Offset(NAME_AT * density, top + (height - text.size.height) / 2)
        drawText(text, color = tint, topLeft = at)
    }

    private fun name(id: String, words: String, room: Int): TextLayoutResult {
        names[id]?.takeIf { it.words == words && it.room == room }?.let { return it.text }
        // A long name goes on two smaller lines, which a row has room for.
        val line = measurer.measure(words, type.clipTitle, softWrap = false, maxLines = 1)
        val text = if (line.size.width <= room) {
            line
        } else {
            measurer.measure(
                text = words,
                style = type.clipTitle.copy(fontSize = 11.sp, lineHeight = 13.sp),
                overflow = TextOverflow.Ellipsis,
                maxLines = 2,
                constraints = Constraints(maxWidth = room),
            )
        }
        names[id] = Name(words, room, text)
        return text
    }

    private fun DrawScope.icon(
        painter: VectorPainter,
        x: Float,
        top: Float,
        height: Float,
        dp: Float,
        tint: Color,
    ) {
        val side = dp * density
        translate(x * density, top + (height - side) / 2) {
            with(painter) { draw(Size(side, side), colorFilter = ColorFilter.tint(tint)) }
        }
    }

    /** Where the carried layer would go: a line over or under the row whose place it takes. */
    private fun DrawScope.drawTarget(model: TrackModel, state: TrackState, order: RowOrder) {
        val target = model.orderRow(order)
        if (target.number == order.row.number) return
        val over = target.top < order.row.top
        val edge = if (over) {
            target.top - TrackModel.ROW_GAP / 2
        } else {
            target.bottom + TrackModel.ROW_GAP / 2
        }
        val y = state.y(edge) * density
        drawLine(
            colors.accent,
            Offset(8 * density, y),
            Offset(size.width - 8 * density, y),
            2 * density,
            StrokeCap.Round,
        )
    }

    private companion object {
        const val KIND = 18f
        const val SIGN = 14f
        const val NAME_AT = 34f
    }
}

@Composable
internal fun rememberGutterPainter(measurer: TextMeasurer): GutterPainter {
    val colors = ClipraTheme.colors
    val type = ClipraTheme.typography
    val kinds = ClipType.entries.associateWith { painter(kindIcon(it)) }
    val hidden = painter(ClipraIcons.Hidden)
    val locked = painter(ClipraIcons.Lock)
    return remember(colors, type, measurer) {
        GutterPainter(colors, type, measurer, kinds, hidden, locked)
    }
}

@Composable
private fun painter(icon: Int): VectorPainter =
    rememberVectorPainter(ImageVector.vectorResource(icon))

private fun kindIcon(type: ClipType): Int = when (type) {
    ClipType.Video -> ClipraIcons.Video
    ClipType.Photo -> ClipraIcons.Image
    ClipType.Text, ClipType.TextCard -> ClipraIcons.Text
    ClipType.Caption -> ClipraIcons.Captions
    ClipType.Audio -> ClipraIcons.Music
    ClipType.Adjustment -> ClipraIcons.Color
    ClipType.Shape -> ClipraIcons.Shape
}
