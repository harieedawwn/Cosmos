package tech.idct.clipra.feature.editor.track

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

/** What a finger holds on the timeline. */
enum class Grab { TrimStart, TrimEnd, Move, Keyframe }

/** The layer of [row] being carried; [top] is where it is now, in dp under the ruler. */
@Stable
class RowOrder(val row: TrackRow) {
    var top by mutableFloatStateOf(row.top)
}

/** A clip being trimmed or moved: nothing in the project changes until the finger lifts. */
@Stable
class TrackDrag(
    val grab: Grab,
    val clip: TrackClip,
    /** Where the edge, the moved clip's start or the keyframe is before the drag. */
    val fromUs: Long = if (grab == Grab.TrimEnd) clip.clip.endUs else clip.clip.startUs,
) {
    /** Where it is now. */
    var timeUs by mutableLongStateOf(fromUs)

    /** The top of the moved clip, in dp under the ruler. */
    var top by mutableFloatStateOf(0f)

    /** What the edge has caught on; negative while it is free. */
    var snapUs by mutableLongStateOf(-1L)

    val startUs: Long
        get() = when (grab) {
            Grab.TrimStart, Grab.Move -> timeUs
            Grab.TrimEnd, Grab.Keyframe -> clip.clip.startUs
        }
    val endUs: Long
        get() = when (grab) {
            Grab.TrimStart, Grab.Keyframe -> clip.clip.endUs
            Grab.TrimEnd -> timeUs
            Grab.Move -> timeUs + clip.clip.durationUs
        }
}

/**
 * Where the timeline stands. The playhead is fixed in the middle and the clips run under it. The
 * playhead's time and the zoom are read through functions, by the drawing and by touches only,
 * so scrubbing, playing and zooming compose nothing.
 */
@Stable
class TrackState(
    val playheadUs: () -> Long,
    val dpPerSecond: () -> Float,
    val look: TrackLook = TrackLook.Tracks,
) {
    var drag by mutableStateOf<TrackDrag?>(null)

    /** A layer held by its name, on its way to another place. */
    var order by mutableStateOf<RowOrder?>(null)

    /** How far the rows are scrolled up, in dp. */
    var scroll by mutableFloatStateOf(0f)

    /** The view in dp, and its corner in the window's root in pixels. */
    var size by mutableStateOf(Size.Zero)
    var corner = Offset.Zero

    /** Where the playhead stands. */
    val middle: Float get() = (look.gutter + size.width) / 2

    /** Set while a frame is drawn: the time and zoom are read once, not for every clip's edge. */
    private var held = false
    private var heldUs = 0L
    private var heldDps = 0f

    val nowUs: Long get() = if (held) heldUs else playheadUs()
    val dpNow: Float get() = if (held) heldDps else dpPerSecond()

    /** Stands at [timeUs] and [dps] until [letGo], wherever the playhead goes. */
    fun holdAt(timeUs: Long, dps: Float) {
        heldUs = timeUs
        heldDps = dps
        held = true
    }

    fun letGo() {
        held = false
    }

    inline fun holding(draw: () -> Unit) {
        holdAt(playheadUs(), dpPerSecond())
        try {
            draw()
        } finally {
            letGo()
        }
    }

    fun x(timeUs: Long): Float = middle + (timeUs - nowUs) / 1_000_000f * dpNow

    fun width(durationUs: Long): Float = durationUs / 1_000_000f * dpNow

    fun time(x: Float): Long = nowUs + ((x - middle) / dpNow * 1_000_000).toLong()

    fun duration(dp: Float): Long = (dp / dpNow * 1_000_000).toLong()

    /** The y of a row in the view. */
    fun y(top: Float): Float = look.ruler + top - scroll

    /** The height of all rows, set with the model. */
    var rowsHeight = 0f

    val maxScroll: Float
        get() = (rowsHeight + BOTTOM - (size.height - look.ruler)).coerceAtLeast(0f)

    fun scrollBy(dp: Float) {
        scroll = (scroll + dp).coerceIn(0f, maxScroll)
    }

    /** Scrolls as little as it takes to show [row] whole, with a whole one of [rows] on top. */
    fun reveal(row: TrackRow, rows: List<TrackRow> = emptyList()) {
        val room = size.height - look.ruler
        if (room <= 0f) return
        val lowest = (row.bottom + BOTTOM - room).coerceAtLeast(0f)
        scroll =
            scroll.coerceIn(minOf(lowest, row.top), maxOf(lowest, row.top)).coerceIn(0f, maxScroll)
        if (scroll > 0f) {
            val whole = rows.filter { it.top >= scroll && it.top <= row.top }.minOfOrNull { it.top }
            scroll = (whole ?: scroll).coerceAtMost(maxScroll)
        }
    }

    private companion object {
        /** Free under the last row, so it can be reached. */
        const val BOTTOM = 12f
    }
}

/**
 * The row a moved clip would land on, if it may lie there: pictures anywhere but on a sound's
 * row, words not on the main track, sounds only among sounds. Taken well over the top row, or
 * under the last for a sound, it gets a layer of its own (null); anywhere else it stays on its
 * row.
 */
fun TrackModel.dropRow(drag: TrackDrag): TrackRow? {
    val clip = drag.clip
    val own = rows[clip.row]
    val middle = drag.top + own.height / 2
    val row = rowAt(middle)
    val sound = own.kind == RowKind.Sound
    val fits = row?.layer != null && !row.locked && when (row.kind) {
        RowKind.Sound -> sound
        RowKind.Main -> clip.clip.isPicture
        else -> !sound
    }
    return when {
        fits -> row
        sound && middle > height + OFF_ROWS -> null
        !sound && middle < -OFF_ROWS -> null
        else -> own
    }
}

/** The row whose place the carried layer would take. */
fun TrackModel.orderRow(order: RowOrder): TrackRow {
    val middle = order.top + order.row.height / 2
    return rows.minBy { kotlin.math.abs((it.top + it.bottom) / 2 - middle) }
}

private const val OFF_ROWS = 4f
