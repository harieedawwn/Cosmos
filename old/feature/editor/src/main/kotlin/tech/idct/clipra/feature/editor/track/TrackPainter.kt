package tech.idct.clipra.feature.editor.track

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import tech.idct.clipra.core.designsystem.theme.ClipraColors
import tech.idct.clipra.core.designsystem.theme.ClipraTypography
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.feature.editor.timeline.isVoiceover
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** What the timeline shows besides the clips: which one is chosen and which go along with it. */
class TrackChoice(val selectedId: String?, val linked: Set<String>)

/**
 * Draws the phone's timeline. Texts are measured and paths are built when a clip first needs
 * them and kept, so a frame of a drag only moves what is there. All sizes here are dp, times the
 * density at the moment of drawing.
 */
class TrackPainter(
    private val colors: ClipraColors,
    type: ClipraTypography,
    measurer: TextMeasurer,
    internal val pictures: TrackPictures,
    missingText: String,
    originalMissingText: String,
    private val gutter: GutterPainter? = null,
) {
    private val outlines = HashMap<String, Outline>()
    private val marks = TrackMarks(colors)
    private val words = TrackWords(colors, type, measurer, missingText, originalMissingText)
    private var strokes: Strokes? = null

    private class Outline(var width: Float, var height: Float, val path: Path)

    /** The lines round a chosen clip and round what goes along with it, at one density. */
    private class Strokes(val density: Float) {
        val chosen = Stroke(2 * density)
        val linked = Stroke(
            width = 1.5f * density,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5 * density, 4 * density)),
        )
    }

    fun DrawScope.draw(model: TrackModel, state: TrackState, choice: TrackChoice) {
        // Read here, so a frame that arrives draws again and composes nothing.
        pictures.version
        val drag = state.drag
        val ruler = model.look.ruler
        val left = model.look.gutter * density
        if (ruler > 0) clipRect(left = left) { with(words) { drawRuler(state, left) } }
        clipRect(left = left, top = ruler * density) {
            model.rows.forEach { row -> drawRowGround(row, state, drag, model) }
            eachClip(model, choice) { row, clip ->
                drawClip(model, row, clip, state, choice, drag)
            }
            with(marks) { model.rows.forEach { row -> drawCuts(row, state) } }
            chosen(model, choice)?.let {
                drawClip(model, model.rows[it.row], it, state, choice, drag)
                if (model.look != TrackLook.Strip) {
                    with(marks) { drawHandles(model.rows[it.row], it, state, drag) }
                }
            }
            if (drag != null && drag.snapUs >= 0) {
                val x = state.x(drag.snapUs) * density
                drawLine(colors.accent, Offset(x, 0f), Offset(x, size.height), 1.5f * density)
            }
        }
        drawFixed(model, state, choice)
    }

    /** What a sheet of the timeline holds: all that only moves along with the time. */
    internal fun DrawScope.drawSheet(model: TrackModel, state: TrackState, choice: TrackChoice) {
        val ruler = model.look.ruler
        // Beside the names a time is whole or not there, which depends on where it stands.
        if (rulerMoves(model)) clipRect { with(words) { drawRuler(state, 0f) } }
        clipRect(top = ruler * density) {
            eachClip(model, choice) { row, clip ->
                drawClip(model, row, clip, state, choice, null, Part.Sheet)
            }
            with(marks) { for (i in model.rows.indices) drawCuts(model.rows[i], state) }
            chosen(model, choice)?.let {
                drawClip(model, model.rows[it.row], it, state, choice, null, Part.Sheet)
            }
        }
    }

    /** What follows the view or the playhead, drawn over the sheets in every frame. */
    internal fun DrawScope.drawOver(model: TrackModel, state: TrackState, choice: TrackChoice) {
        val ruler = model.look.ruler
        val left = model.look.gutter * density
        if (ruler > 0 && !rulerMoves(model)) {
            clipRect(left = left) { with(words) { drawRuler(state, left) } }
        }
        clipRect(left = left, top = ruler * density) {
            eachClip(model, choice) { row, clip ->
                if (hasLabel(model, clip) || marksFollow(model, clip)) {
                    drawClip(model, row, clip, state, choice, null, Part.Over)
                }
            }
            chosen(model, choice)?.let {
                drawClip(model, model.rows[it.row], it, state, choice, null, Part.Over)
                if (model.look != TrackLook.Strip) {
                    with(marks) { drawHandles(model.rows[it.row], it, state, null) }
                }
            }
        }
        drawFixed(model, state, choice)
    }

    private fun rulerMoves(model: TrackModel) = model.look.ruler > 0 && model.look.gutter == 0f

    private fun hasLabel(model: TrackModel, track: TrackClip): Boolean {
        val warning = track.missing || track.previewOnly
        if (warning) return true
        if (track.clip.isPicture || track.clip.type == ClipType.Audio) return false
        return model.look == TrackLook.Tracks
    }

    /** Its keyframes light up at the playhead, or lie over its words. */
    private fun marksFollow(model: TrackModel, track: TrackClip): Boolean =
        track.keyframesUs.isNotEmpty() &&
            (model.look != TrackLook.Tracks || hasLabel(model, track))

    private inline fun eachClip(
        model: TrackModel,
        choice: TrackChoice,
        draw: (TrackRow, TrackClip) -> Unit,
    ) {
        for (i in model.rows.indices) {
            val row = model.rows[i]
            for (n in row.clips.indices) {
                val clip = row.clips[n]
                if (clip.id != choice.selectedId) draw(row, clip)
            }
        }
    }

    private fun chosen(model: TrackModel, choice: TrackChoice): TrackClip? {
        val id = choice.selectedId ?: return null
        for (i in model.clips.indices) if (model.clips[i].id == id) return model.clips[i]
        return null
    }

    /** The names at the left and the playhead: they stand while the clips run. */
    private fun DrawScope.drawFixed(model: TrackModel, state: TrackState, choice: TrackChoice) {
        val ruler = model.look.ruler
        gutter?.let { with(it) { draw(model, state, choice) } }
        val middle = state.middle * density
        drawLine(
            color = colors.textPrimary,
            start = Offset(middle, (ruler - 4).coerceAtLeast(0f) * density),
            end = Offset(middle, size.height - (if (ruler > 0) 6 else 0) * density),
            strokeWidth = 2 * density,
            cap = StrokeCap.Round,
        )
    }

    /** Where a moved clip would land: the row lights up, and a line shows its place on the main. */
    private fun DrawScope.drawRowGround(
        row: TrackRow,
        state: TrackState,
        drag: TrackDrag?,
        model: TrackModel,
    ) {
        if (drag?.grab != Grab.Move) return
        if (model.dropRow(drag) !== row) return
        val top = state.y(row.top) * density
        val height = row.height * density
        drawRect(colors.textPrimary, Offset(0f, top), Size(size.width, height), alpha = 0.06f)
        if (row.kind != RowKind.Main) return
        val onMain = model.rows[drag.clip.row] === row
        val edge = leadingEdge(drag.clip.clip, drag.startUs, onMain)
        var at = 0L
        for (i in row.clips.indices) {
            val clip = row.clips[i].clip
            if (clip.id == drag.clip.id) continue
            if (edge < clip.startUs + clip.durationUs / 2) {
                at = clip.startUs
                break
            }
            at = clip.endUs
        }
        val x = state.x(at) * density
        drawLine(
            colors.accent,
            Offset(x, top - 3 * density),
            Offset(x, top + height + 3 * density),
            3 * density,
            StrokeCap.Round,
        )
    }

    private fun DrawScope.drawClip(
        model: TrackModel,
        row: TrackRow,
        track: TrackClip,
        state: TrackState,
        choice: TrackChoice,
        drag: TrackDrag?,
        part: Part = Part.All,
    ) {
        val held = drag?.takeIf { it.clip.id == track.id }
        val moved = held != null && held.grab == Grab.Move
        val startUs = held?.startUs ?: track.clip.startUs
        val endUs = held?.endUs ?: track.clip.endUs
        val left = state.x(startUs) * density
        val width = (state.width(endUs - startUs) * density - GAP * density)
            .coerceAtLeast(MIN_WIDTH * density)
        if (left > size.width || left + width < 0) return
        val top = state.y(if (moved) held!!.top else row.top) * density
        val height = row.height * density
        val outline = outline(track.id, width, height, density)
        val selected = track.id == choice.selectedId
        val alpha = if (row.faint) 0.4f else 1f
        translate(left, top) {
            val length = endUs - startUs
            if (part == Part.Over) {
                clipRect(right = width, bottom = height) {
                    drawWords(model, row, track, left, width, height, length, selected)
                }
            } else {
                clipPath(outline) {
                    // What is trimmed away or brought back shifts the pictures with the edge.
                    val shift = (state.x(track.clip.startUs) - state.x(startUs)) * density
                    val from = if (held?.grab == Grab.TrimStart) shift else 0f
                    drawGround(model.project, track, state, from, left, width, height, alpha)
                    drawBeats(track, state, startUs, height)
                    if (part == Part.All) {
                        val measured = selected && !moved
                        drawWords(model, row, track, left, width, height, length, measured)
                    }
                }
            }
            val strokes = strokes?.takeIf { it.density == density }
                ?: Strokes(density).also { strokes = it }
            if (selected && part != Part.Sheet) {
                drawPath(outline, colors.accent, style = strokes.chosen)
            } else if (!selected && part != Part.Over && track.id in choice.linked) {
                drawPath(outline, colors.accent, style = strokes.linked)
            }
        }
        if (moved) return
        val follows = selected || marksFollow(model, track)
        if (part != Part.All && follows != (part == Part.Over)) return
        with(marks) {
            val y = if (model.look == TrackLook.Tracks) {
                top + height - (keyframeRadius(selected) + 3) * density
            } else {
                top + height / 2
            }
            drawKeyframes(track, state, y, selected, held)
        }
    }

    /** The clip's colour and what it shows on it: its pictures, its sound or its stripes. */
    private fun DrawScope.drawGround(
        project: Project,
        track: TrackClip,
        state: TrackState,
        from: Float,
        left: Float,
        width: Float,
        height: Float,
        alpha: Float,
    ) {
        drawRect(ground(project, track.clip), Offset.Zero, Size(width, height), alpha)
        when {
            track.missing && !track.previewOnly -> Unit

            track.clip.isPicture ->
                drawFrames(project, track, state, from, left, width, height, alpha)

            track.clip.type == ClipType.Audio ->
                drawBars(project, track, state, from, left, width, height, alpha)

            track.clip.type == ClipType.Adjustment -> drawHatch(left, width, height)
        }
    }

    /** The words on a clip, and the length of a chosen one: they stay in sight as it passes. */
    private fun DrawScope.drawWords(
        model: TrackModel,
        row: TrackRow,
        track: TrackClip,
        left: Float,
        width: Float,
        height: Float,
        durationUs: Long,
        measured: Boolean,
    ) {
        if (model.look != TrackLook.Tracks && !track.missing && !track.previewOnly) return
        val alpha = if (row.faint) 0.4f else 1f
        with(words) {
            drawLabel(track, left, width, height, alpha)
            if (measured && row.kind == RowKind.Main) drawLength(durationUs, left, width)
        }
    }

    /** The clip's rounded shape; the same path is written again while its width changes. */
    private fun outline(id: String, width: Float, height: Float, density: Float): Path {
        val outline = outlines.getOrPut(id) { Outline(0f, 0f, Path()) }
        if (outline.width != width || outline.height != height) {
            val radius = CornerRadius(minOf(CORNER * density, width / 2))
            outline.path.rewind()
            outline.path.addRoundRect(RoundRect(0f, 0f, width, height, radius))
            outline.width = width
            outline.height = height
        }
        return outline.path
    }

    private fun ground(project: Project, clip: Clip): Color = when (clip.type) {
        ClipType.Video -> colors.surfaceRaised
        ClipType.Photo -> colors.surfaceRaised
        ClipType.Text, ClipType.TextCard -> colors.clip.text
        ClipType.Caption -> colors.clip.caption
        ClipType.Audio -> if (project.isVoiceover(clip)) colors.clip.voice else colors.clip.music
        ClipType.Adjustment -> colors.clip.adjustmentStripeA
        ClipType.Shape -> colors.clip.shape
    }

    private fun DrawScope.drawFrames(
        project: Project,
        track: TrackClip,
        state: TrackState,
        from: Float,
        left: Float,
        width: Float,
        height: Float,
        alpha: Float,
    ) {
        val size = track.clip.source?.let { project.asset(it.mediaId) }?.displaySize ?: return
        if (size.height <= 0) return
        val aspect = (size.width.toFloat() / size.height).coerceIn(0.5f, 2f)
        val tile = height * aspect
        val tileDp = tile / density
        val dps = state.dpPerSecond()
        val first = floor((maxOf(0f, -left) - from) / tile).toInt().coerceAtLeast(0)
        val last = ceil((minOf(width, this.size.width - left) - from) / tile).toInt()
        for (i in first until last) {
            val picture = pictures.frame(track.clip, i, tileDp, dps) ?: continue
            // As much of the picture as fills the tile, from its middle.
            val scale = maxOf(tile / picture.width, height / picture.height)
            val w = (tile / scale).roundToInt().coerceIn(1, picture.width)
            val h = (height / scale).roundToInt().coerceIn(1, picture.height)
            drawImage(
                image = picture,
                srcOffset = IntOffset((picture.width - w) / 2, (picture.height - h) / 2),
                srcSize = IntSize(w, h),
                dstOffset = IntOffset((from + i * tile).roundToInt(), 0),
                dstSize = IntSize(ceil(tile).toInt() + 1, height.roundToInt()),
                alpha = alpha,
            )
        }
    }

    private fun DrawScope.drawBars(
        project: Project,
        track: TrackClip,
        state: TrackState,
        from: Float,
        left: Float,
        width: Float,
        height: Float,
        alpha: Float,
    ) {
        val muted = track.clip.audio.volume == 0f
        val color = when {
            muted -> colors.textDisabled
            project.isVoiceover(track.clip) -> colors.clip.voiceWave
            else -> colors.clip.musicWave
        }
        val dps = state.dpPerSecond()
        val bars = pictures.bars(track.clip, dps)
        val pitch = TrackPictures.BAR_DP * density * if (bars == null) 1f else dps / bars.zoom
        val first = floor((maxOf(0f, -left) - from) / pitch).toInt().coerceAtLeast(0)
        val last = ceil((minOf(width, size.width - left) - from) / pitch).toInt()
        val tallest = height / 2 - 4 * density
        for (i in first until last) {
            // Until the sound was read, a row of dots stands for it.
            val peak = bars?.heights?.let { if (i < it.size) it[i] else 0f } ?: 0f
            val half = maxOf(1f * density, peak * tallest)
            val x = from + (i + 0.5f) * pitch
            drawLine(
                color,
                Offset(x, height / 2 - half),
                Offset(x, height / 2 + half),
                2 * density,
                StrokeCap.Round,
                alpha = alpha,
            )
        }
    }

    /** An adjustment clip has no picture: stripes over its colour. */
    private fun DrawScope.drawHatch(left: Float, width: Float, height: Float) {
        val step = 8 * density
        var x = floor(maxOf(0f, -left) / step) * step - height
        val end = minOf(width, size.width - left)
        while (x < end) {
            val top = Offset(x + height, 0f)
            drawLine(colors.clip.adjustmentStripeB, Offset(x, height), top, 3 * density)
            x += step
        }
    }

    private fun DrawScope.drawBeats(
        track: TrackClip,
        state: TrackState,
        startUs: Long,
        height: Float,
    ) {
        for (i in track.beatsUs.indices) {
            val x = state.width(track.beatsUs[i] - startUs) * density
            drawCircle(colors.clip.beatMarker, 1.75f * density, Offset(x, height - 5 * density))
        }
    }

    /** All of a clip, or the part of it that a sheet holds, or what is drawn over the sheets. */
    private enum class Part { All, Sheet, Over }

    companion object {
        /** Between two clips that touch. */
        const val GAP = 3f
        const val CORNER = 9f
        private const val MIN_WIDTH = 3f
    }
}
