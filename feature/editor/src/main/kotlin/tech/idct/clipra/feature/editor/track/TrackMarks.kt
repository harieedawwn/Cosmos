package tech.idct.clipra.feature.editor.track

import tech.idct.clipra.core.model.Keyframes
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import tech.idct.clipra.core.designsystem.theme.ClipraColors

/** What lies over the clips: keyframes, transitions on cuts, and the chosen clip's handles. */
internal class TrackMarks(private val colors: ClipraColors) {
    private val diamond = Path()
    private val edge = Path()

    /** White, with a dark edge, so it shows on any picture. */
    fun DrawScope.drawKeyframes(
        track: TrackClip,
        state: TrackState,
        y: Float,
        selected: Boolean,
        held: TrackDrag?,
    ) {
        if (track.keyframesUs.isEmpty()) return
        val r = keyframeRadius(selected) * density
        diamond.diamond(r)
        edge.diamond(r + 2 * density)
        for (i in track.keyframesUs.indices) {
            val time = track.keyframesUs[i]
            val at = state.playheadUs()
            val dragged = held?.grab == Grab.Keyframe && held.fromUs == time
            val x = state.x(if (dragged) held.timeUs else time) * density
            if (x < -r || x > size.width + r) continue
            translate(x, y) {
                drawPath(edge, colors.background)
                val here = kotlin.math.abs(at - time) <= Keyframes.SNAP_US
                val lit = here && state.look != TrackLook.Tracks
                drawPath(diamond, if (lit) colors.accent else colors.textPrimary)
            }
        }
    }

    /** A transition is a small white tile on its cut. */
    fun DrawScope.drawCuts(row: TrackRow, state: TrackState) {
        for (i in row.clips.indices) {
            val clip = row.clips[i]
            if (!clip.transition) continue
            val x = state.x(clip.clip.endUs) * density - GAP / 2 * density
            if (x < -CUT * density || x > size.width + CUT * density) continue
            val y = state.y(row.top + row.height / 2) * density
            val half = CUT / 2 * density
            drawRoundRect(
                colors.textPrimary,
                Offset(x - half, y - half),
                Size(2 * half, 2 * half),
                CornerRadius(7 * density),
            )
            // Two arrowheads meeting: one picture becomes the other.
            val left = x - ARROW * density
            val right = x + ARROW * density
            val top = y - ARROW * density
            val bottom = y + ARROW * density
            stroke(left, top, right, bottom)
            stroke(left, bottom, right, top)
            stroke(left, top, left, bottom)
            stroke(right, top, right, bottom)
        }
    }

    private fun DrawScope.stroke(x0: Float, y0: Float, x1: Float, y1: Float) = drawLine(
        colors.onAccent,
        Offset(x0, y0),
        Offset(x1, y1),
        2 * density,
        StrokeCap.Round,
    )

    /** The two trim handles outside the chosen clip, and the grip that moves it in its middle. */
    fun DrawScope.drawHandles(
        row: TrackRow,
        track: TrackClip,
        state: TrackState,
        drag: TrackDrag?,
    ) {
        if (row.locked || drag?.grab == Grab.Move || drag?.grab == Grab.Keyframe) return
        val left = state.x(drag?.startUs ?: track.clip.startUs) * density
        val right = state.x(drag?.endUs ?: track.clip.endUs) * density - GAP * density
        val top = state.y(row.top) * density
        val height = row.height * density
        drawHandle(left - HANDLE * density, top, height)
        drawHandle(right, top, height)
        val grip = gripX(state, track) ?: return
        if (drag != null) return
        val y = top + height / 2
        val x = grip * density
        drawRoundRect(
            colors.background,
            Offset(x - GRIP / 2 * density, y - 10 * density),
            Size(GRIP * density, 20 * density),
            CornerRadius(10 * density),
            alpha = 0.72f,
        )
        for (column in -1..1) {
            for (line in 0..1) {
                val at = Offset(x + column * 6 * density, y + (line * 6 - 3) * density)
                drawCircle(colors.textPrimary, 1.5f * density, at)
            }
        }
    }

    private fun DrawScope.drawHandle(x: Float, top: Float, height: Float) {
        drawRoundRect(
            colors.accent,
            Offset(x, top),
            Size(HANDLE * density, height),
            CornerRadius(5 * density),
        )
        val middle = x + HANDLE / 2 * density
        drawLine(
            colors.onAccent,
            Offset(middle, top + height / 2 - 6 * density),
            Offset(middle, top + height / 2 + 6 * density),
            2 * density,
            StrokeCap.Round,
        )
    }

    private fun Path.diamond(r: Float) {
        rewind()
        moveTo(0f, -r)
        lineTo(r, 0f)
        lineTo(0f, r)
        lineTo(-r, 0f)
        close()
    }

    /** How far a keyframe reaches from its middle, in dp. */
    fun keyframeRadius(selected: Boolean) = if (selected) KEYFRAME else KEYFRAME * 0.75f

    companion object {
        const val GAP = TrackPainter.GAP
        const val HANDLE = 14f
        const val GRIP = 34f
        const val CUT = 22f
        const val KEYFRAME = 6.5f
        private const val ARROW = 5f
    }
}

/** The middle of a chosen clip's part in view, in dp; null where a grip has no room. */
internal fun gripX(state: TrackState, track: TrackClip): Float? {
    if (state.look != TrackLook.Tracks) return null
    val left = maxOf(0f, state.x(track.clip.startUs))
    val right = minOf(state.size.width, state.x(track.clip.endUs))
    return if (right - left < 2 * TrackMarks.GRIP) null else (left + right) / 2
}
