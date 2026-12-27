package tech.idct.clipra.feature.editor.track

import android.util.SparseArray
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import tech.idct.clipra.core.designsystem.theme.ClipraColors
import tech.idct.clipra.core.designsystem.theme.ClipraTypography
import tech.idct.clipra.core.model.ClipType

/** The words of the timeline: the ruler's times, names on clips, and the chosen clip's length. */
internal class TrackWords(
    private val colors: ClipraColors,
    private val type: ClipraTypography,
    private val measurer: TextMeasurer,
    private val missingText: String,
    private val originalMissingText: String,
) {
    private val labels = HashMap<String, TextLayoutResult>()
    private val ruler = SparseArray<TextLayoutResult>()
    private var length: Pair<Long, TextLayoutResult>? = null

    fun DrawScope.drawRuler(state: TrackState, left: Float) {
        val dps = state.dpPerSecond()
        val step = RULER_STEPS.firstOrNull { it / 1000f * dps >= LABEL_GAP } ?: RULER_STEPS.last()
        val first = (state.time(0f) / 1000 / step - 1).coerceAtLeast(0).toInt()
        val last = (state.time(state.size.width) / 1000 / step + 1).toInt()
        for (n in first..last) {
            val ms = n * step
            val text = ruler[ms] ?: measurer.measure(
                if (ms % 1000 == 0) clockTime(ms * 1000L) else clockTenths(ms * 1000L),
                type.meta.copy(color = colors.textTertiary),
            ).also { ruler.put(ms, it) }
            val x = state.x(ms * 1000L) * density
            val middle = TrackModel.RULER / 2 * density
            // Beside the names a time is there whole or not at all.
            if (left > 0 && x - text.size.width / 2f < left) continue
            val corner = Offset(x - text.size.width / 2f, middle - text.size.height / 2f)
            drawText(text, topLeft = corner)
            val dot = state.x(ms * 1000L + step * 500L) * density
            drawCircle(colors.borderStrong, 1.25f * density, Offset(dot, middle))
        }
    }

    /** Words on what has no picture, and what is wrong on what is missing. */
    fun DrawScope.drawLabel(
        track: TrackClip,
        left: Float,
        width: Float,
        height: Float,
        alpha: Float,
    ) {
        val warning = track.missing || track.previewOnly
        if (!warning && (track.clip.isPicture || track.clip.type == ClipType.Audio)) return
        val text = label(track, warning)
        if (text.size.width == 0) return
        val y = (height - text.size.height) / 2
        // It stays in sight while its clip passes under the left edge.
        val room = (width - text.size.width - 10 * density).coerceAtLeast(10 * density)
        val x = (8 * density - left).coerceIn(10 * density, room)
        if (warning) {
            drawRoundRect(
                colors.background,
                Offset(x - 6 * density, y - 2 * density),
                Size(text.size.width + 12 * density, text.size.height + 4 * density),
                CornerRadius(6 * density),
                alpha = 0.85f,
            )
        }
        drawText(text, topLeft = Offset(x, y), alpha = alpha)
    }

    private fun label(track: TrackClip, warning: Boolean): TextLayoutResult {
        val words = when {
            track.previewOnly -> originalMissingText
            track.missing -> missingText
            else -> track.label
        }
        labels[track.id]?.let { if (it.layoutInput.text.text == words) return it }
        val color = when {
            warning -> colors.danger
            track.clip.type == ClipType.Text -> colors.clip.onText
            track.clip.type == ClipType.TextCard -> colors.clip.onText
            track.clip.type == ClipType.Shape -> colors.clip.onText
            else -> colors.textPrimary
        }
        val style = type.clipTitle.copy(color = color)
        return measurer.measure(words, style, maxLines = 1, softWrap = false)
            .also { labels[track.id] = it }
    }

    /** The chosen clip's length, which runs along while it is trimmed. */
    fun DrawScope.drawLength(us: Long, left: Float, width: Float) {
        if (width < 64 * density) return
        val tenths = us / 100_000
        val text = length?.takeIf { it.first == tenths }?.second ?: measurer.measure(
            secondsText(us),
            type.clipLabel.copy(color = colors.textPrimary),
        ).also { length = tenths to it }
        val right = minOf(width, size.width - left) - 8 * density
        val at = Offset(right - text.size.width, 5 * density)
        drawRoundRect(
            colors.background,
            Offset(at.x - 5 * density, at.y - 1 * density),
            Size(text.size.width + 10 * density, text.size.height + 2 * density),
            CornerRadius(6 * density),
            alpha = 0.72f,
        )
        drawText(text, topLeft = at)
    }

    private companion object {
        const val LABEL_GAP = 56f

        /** Steps between the ruler's times, in ms. */
        val RULER_STEPS = intArrayOf(
            500,
            1000,
            2000,
            5000,
            10_000,
            15_000,
            30_000,
            60_000,
            120_000,
            300_000,
            600_000,
        )
    }
}
