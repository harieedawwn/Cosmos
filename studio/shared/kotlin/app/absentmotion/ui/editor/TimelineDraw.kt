package app.absentmotion.ui.editor

import app.absentmotion.model.Scene
import app.absentmotion.model.shownName
import app.absentmotion.model.defaultCameraId
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import app.absentmotion.model.parseColor
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import app.absentmotion.model.mediaUris
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.absentmotion.editor.MultiSelect
import app.absentmotion.model.LabelColour
import app.absentmotion.model.TimelineTracks
import app.absentmotion.model.Layer
import app.absentmotion.ui.theme.Am
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt


internal fun DrawScope.drawTimeline(view: TimelineView, measurer: TextMeasurer, styles: TimelineStyles, eye: Painter, eyeOff: Painter, locks: List<Painter>, outline: Path, pictures: Map<Long, StripPicture>, proxies: Map<String, Float>, proxied: Set<String>, appear: Float = 1f, note: String? = null, time: TimeScale = view.timeScale(), part: RowPart = RowPart.All, rows: (DrawScope.(TimeScale) -> Unit)? = null) {
    val state = view.state
    val fps = view.fps
    val step = TimelineMath.tickStep(fps, view.dpPerSecond)
    val desktop = false
    val cosmos = view.cosmosMode
    val side = view.cosmosSide
    if (cosmos && part != RowPart.Fixed) view.rowLabelBounds.clear()
    if (part == RowPart.All && !cosmos) {
        if (desktop) drawDeskRuler(view, time, measurer, styles)
        else {
            if (view.layers.isNotEmpty()) drawRuler(time, fps, state.scene.lastFrame, step)
            if (view.layers.isNotEmpty() && (state.scene.isElement || state.inGroup)) drawRetimeMarks(state.scene, time)
        }
        if (view.layers.isNotEmpty() && !state.inGroup) drawCacheBar(view, time, fps, if (desktop) view.headerWidth else 0f, view.rulerH)
    }
    val stripe = TimelineMath.frameTimeMs(2 * step, fps) * time.pxPerMs
    fun paint(row: Int, layer: Layer) {
        val live = layer.id == state.selectedId || view.tracks != null && layer.timingLocked
        if (part == RowPart.Moving && live) return
        val baseRowTime = view.timeFor(layer.id, time)
        val mainLifting = cosmos && view.mainLiftList.isNotEmpty()
        val slidePx = when {
            !mainLifting -> 0f
            layer.id == view.liftId -> view.mainLiftDx
            else -> (view.mainLiftOffsets[layer.id] ?: 0f) * baseRowTime.pxPerMs
        }
        val rowTime = if (slidePx != 0f) baseRowTime.slid(slidePx) else baseRowTime
        val barH = if (cosmos) view.rowBarHeight(row) else TrackHeight.toPx()
        val drawnTop = if (mainLifting && layer.id == view.liftId) view.shownTop(row, layer.id) - 4.dp.toPx() else view.shownTop(row, layer.id)
        if (part != RowPart.Live || live) drawRow(
            layer, layer.id == state.selectedId, drawnTop, rowTime, stripe, measurer, styles,
            if (layer.hidden) eyeOff else eye, locks.of(layer), outline, state.scene,
            if (part == RowPart.All || part == RowPart.Live) state.frame else -1,
            pictures[layer.id], view.keyFrames(layer), appear, view.keyFrame.takeIf { layer.id == view.keyId },
            view.limits[layer.id], view.headerWidth, layer.id == view.hoveredId,
            view.hoveredKey?.takeIf { it.first == layer.id }?.second, view.otherKeyFrames(layer),
            state.sourcePick?.let { layer.id in it.usable }, layer.usesMissing(state.missingMedia),
            view.tracks != null, part, cosmos, side, barH,
            onLabelBounds = if (cosmos && side == app.absentmotion.ui.theme.CosmosSide.Effect) { rect -> view.rowLabelBounds[layer.id] = rect } else null,
        )
        if (part == RowPart.Fixed || part == RowPart.Moving) return
        layer.mediaFill?.takeIf { it.video }?.uri?.let { uri ->
            val done = proxies[uri]
            if (done != null) drawProxyProgress(rowTime.x(layer.startTime.toFloat()), rowTime.x(layer.endTime + 1f), view.shownTop(row, layer.id), done)
            else if (uri in proxied) drawProxyBadge(rowTime.x(layer.startTime.toFloat()), rowTime.x(layer.endTime + 1f), view.shownTop(row, layer.id))
        }
    }
    clipRect(top = view.rulerH) {
        if (rows != null) return@clipRect rows(time)
        val tracks = view.tracks
        if (tracks != null) drawTracks(view, tracks, time, measurer, styles, eye, eyeOff, locks, outline, appear, part, ::paint)
        else for (row in view.visibleRows()) {
            val layer = view.layerAt(row) ?: continue
            if (layer.id == view.liftId) continue
            paint(row, layer)
        }
        if (desktop && tracks == null) {
            view.liftId?.let { id -> view.rowOf(id)?.let { row -> view.layerAt(row)?.let { layer ->
                drawLiftShadow(view.shownTop(row, id), view.rowH)
                paint(row, layer)
            } } }
        }
    }
    if (part != RowPart.All) return
    if (desktop) drawDeskFrame(view, time)
    view.snapAt?.let { frame ->
        val half = SnapLine.toPx() / 2
        val snapColor = if (cosmos) app.absentmotion.ui.theme.Am.side(side).accent else SnapColor
        drawRect(snapColor, Offset(time.x(state.scene.frameStart(frame).toFloat()) - half, if (cosmos) 0f else view.rulerH), Size(2 * half, size.height - if (cosmos) 0f else view.rulerH))
    }
    if (desktop) {
        view.rubber?.let { rect ->
            drawRect(Am.Accent.copy(alpha = 0.14f), rect.topLeft, rect.size)
            drawRect(Am.Accent, rect.topLeft, rect.size, style = Stroke(1.dp.toPx()))
        }
    }
    val marks = state.scene.bookmarks
    val onBookmark = marks.any { state.scene.frameAt(it) == state.frame }
    if (desktop) {
        clipRect(left = view.headerWidth) { drawMarks(state.scene.bookmarkMarks, time, outline, measurer); drawRangeMarks(time) }
        if (time.originX in view.headerWidth..size.width) drawPlayhead(time.originX, TimelineMath.timecode(state.playheadFrame, fps), measurer, styles, outline, onBookmark, view.headerWidth + PillInset.toPx(), note, cosmos)
    } else {
        if (!cosmos) {
            drawMarks(state.scene.bookmarkMarks, time, outline, measurer)
            drawRangeMarks(time)
        }
        drawPlayhead(time.originX, TimelineMath.timecode(state.playheadFrame, fps), measurer, styles, outline, onBookmark, note = note, cosmos = cosmos)
    }
}

private fun DrawScope.drawTracks(view: TimelineView, tracks: TimelineTracks, time: TimeScale, measurer: TextMeasurer, styles: TimelineStyles, eye: Painter, eyeOff: Painter, locks: List<Painter>, outline: Path, appear: Float, part: RowPart, paint: (Int, Layer) -> Unit) {
    val state = view.state
    val rows = view.visibleRows()
    val cosmos = view.cosmosMode
    val inset = if (cosmos) 0f else BarInset.toPx()
    val lifted = view.liftedIds
    val line = 1.dp.toPx()
    val still = part == RowPart.All || part == RowPart.Moving
    if (!cosmos && still && tracks.pictures in 1 until tracks.rows.size) drawRect(Am.Line, Offset(0f, view.rowTop(tracks.pictures) - line / 2), Size(size.width, line))
    val moving = view.liftId?.let { state.scene.layer(it) }
    val home = moving?.let { tracks.rowOf(it.id) }
    val target = view.liftTarget
    if (moving != null && home != null && target != null && home != target) {
        val top = view.rowTop(target)
        val h = view.rowBarHeight(target)
        val accent = if (cosmos) Am.side(view.cosmosSide).accent else Am.Accent
        if (tracks.blocked(state.scene, target, moving, lifted)) drawRect(accent, Offset(0f, (if (target < home) top else top + h) - line), Size(size.width, 2 * line))
        else drawRect(accent.copy(alpha = 0.14f), Offset(0f, top), Size(size.width, h))
    }
    if (!cosmos && still && !false && MultiSelect.active) for (row in rows) view.eachClip(row, time = time, width = size.width) { layer ->
        if (layer.id !in MultiSelect.ids || layer.id in lifted) return@eachClip
        val top = view.shownTop(row, layer.id)
        drawGrip(outline, time.x(layer.startTime.toFloat()), top + inset, top + view.rowBarHeight(row) - inset, start = true, appear, view.limits[layer.id] == true)
        drawGrip(outline, time.x(layer.endTime + 1f), top + inset, top + view.rowBarHeight(row) - inset, start = false, appear, view.limits[layer.id] == false)
    }
    if (part != RowPart.Fixed) for (row in rows) {
        var front: Layer? = null
        val rowBarH = view.rowBarHeight(row)
        view.eachClip(row, time = time, width = size.width) { layer ->
            if (layer.id in lifted) return@eachClip
            if (layer.id == state.selectedId) { front = layer; return@eachClip }
            val left = time.x(layer.startTime.toFloat())
            val right = time.x(layer.endTime + 1f)
            if (right - left >= ThinClip.toPx()) paint(row, layer)
            else if (still) {
                val fill = if (view.chosen(layer.id)) Color.White else if (layer.kind == "audio") Am.CosmosEdit.soundBar else if (layer.kind == "text") Am.CosmosEdit.titleBar else Am.LayerBar
                drawRect(fill, Offset(left, view.shownTop(row, layer.id) + inset), Size(max(right - left, line / 2), rowBarH - 2 * inset))
            }
        }
        front?.let { paint(row, it) }
    }
    for (id in lifted) {
        val row = tracks.rowOf(id) ?: continue
        val layer = state.scene.layer(id) ?: continue
        val mainLifting = cosmos && view.mainLiftList.isNotEmpty()
        val slidePx = if (mainLifting) view.mainLiftDx else 0f
        val top = view.shownTop(row, id) - if (mainLifting) 4.dp.toPx() else 0f
        val rowBarH = view.rowBarHeight(row)
        val left = time.x(layer.startTime.toFloat()) + slidePx
        val right = time.x(layer.endTime + 1f) + slidePx
        val step = LiftShadowStep.toPx()
        val r = if (cosmos) CosmosBarRadius.toPx() else BarRadius.toPx()
        if (!cosmos || mainLifting) {
            for (i in 1..3) drawRoundRect(Color.Black, Offset(left - i * step, top + inset - i * step + step), Size(right - left + 2 * i * step, rowBarH - 2 * inset + 2 * i * step), CornerRadius(r + i * step), alpha = LIFT_SHADOW_ALPHA * view.liftAmount)
        }
        paint(row, layer)
    }
    if (!cosmos && (part == RowPart.All || part == RowPart.Fixed)) for (row in rows) {
        val clips = tracks.rows[row].layers
        val locked = clips.all { it.timingLocked }
        val lock = locks[if (!locked) 0 else if (clips.all { it.locked }) 1 else 2]
        val shown = if (clips.all { it.hidden }) eyeOff else eye
        if (false) drawDeskHeader(view.trackName(row), shown === eyeOff, locked, null, view.trackChosen(row), false, view.rowTop(row), view.headerWidth, shown, lock, measurer, styles)
        else drawHeader(view.rowTop(row), shown, lock, locked, null, MultiSelect.active && view.trackChosen(row))
    }
}

private fun DrawScope.drawLiftShadow(top: Float, rowH: Float) {
    val step = LiftShadowStep.toPx()
    for (i in 1..4) {
        val alpha = LIFT_SHADOW_ALPHA * (5 - i)
        drawRect(Color.Black, Offset(0f, top - i * step), Size(size.width, step), alpha = alpha)
        drawRect(Color.Black, Offset(0f, top + rowH + (i - 1) * step), Size(size.width, step), alpha = alpha)
    }
}

private fun DrawScope.drawDeskFrame(view: TimelineView, time: TimeScale) {
    val headerWidth = view.headerWidth
    val end = max(time.x(view.state.scene.totalTime.toFloat()), headerWidth)
    if (end < size.width) drawRect(Am.PreviewBg.copy(alpha = 0.5f), Offset(end, view.rulerH), Size(size.width - end, size.height - view.rulerH))
    val line = 1.dp.toPx()
    drawRect(if (view.resizeHover || view.resizingHeader) Am.Accent else Am.Button, Offset(headerWidth - line, 0f), Size(line, size.height))
    val thick = 4.dp.toPx()
    val gap = 2.dp.toPx()
    val minThumb = 24.dp.toPx()
    val colour = Am.Inactive.copy(alpha = 0.7f)
    val viewH = view.rowsEnd - view.rulerH
    if (view.maxScroll > 0f) {
        val track = viewH - 2 * gap - thick
        val thumb = max(minThumb, track * viewH / (viewH + view.maxScroll))
        drawRoundRect(colour, Offset(size.width - thick - gap, view.rulerH + gap + (track - thumb) * view.scroll / view.maxScroll), Size(thick, thumb), CornerRadius(thick / 2))
    }
    if (view.panSpan < 0.995f) {
        val track = size.width - headerWidth - 2 * gap - thick
        val thumb = max(minThumb, track * view.panSpan)
        drawRoundRect(colour, Offset(headerWidth + gap + (track - thumb) * view.panFraction, size.height - thick - gap), Size(thumb, thick), CornerRadius(thick / 2))
    }
}

private fun DrawScope.drawDeskRuler(view: TimelineView, time: TimeScale, measurer: TextMeasurer, styles: TimelineStyles) {
    val headerWidth = view.headerWidth
    val rulerH = view.rulerH
    val fps = view.fps
    drawRect(Am.Panel, Offset.Zero, Size(headerWidth, size.height))
    drawRect(Am.Line, Offset(headerWidth, rulerH - 1.dp.toPx()), Size(size.width - headerWidth, 1.dp.toPx()))
    if (view.layers.isEmpty()) return
    val steps = view.rulerSteps()
    val first = floor(time.time(headerWidth) * fps / 1000f).toInt().coerceAtLeast(0) / steps.minor * steps.minor
    val last = ceil(time.time(size.width) * fps / 1000f).toInt()
    val width = TickWidth.toPx()
    clipRect(left = headerWidth) {
        var frame = first
        while (frame <= last) {
            val x = time.x(TimelineMath.frameTimeMs(frame, fps))
            if (frame % steps.major == 0) {
                drawRect(RulerMajor, Offset(x, 3.dp.toPx()), Size(width, rulerH - 4.dp.toPx()))
                val text = measurer.measure(view.rulerLabel(frame, steps.major), styles.ruler)
                drawText(text, topLeft = Offset(x + 4.dp.toPx(), 2.dp.toPx()))
            } else {
                val height = if (steps.major / steps.minor % 2 == 0 && frame % (steps.major / 2) == 0) 9.dp else 5.dp
                drawRect(RulerMinor, Offset(x, rulerH - 1.dp.toPx() - height.toPx()), Size(width, height.toPx()))
            }
            frame += steps.minor
        }
        if (view.state.scene.isElement || view.state.inGroup) drawRetimeMarks(view.state.scene, time)
    }
}

internal fun DrawScope.drawLifted(view: TimelineView, measurer: TextMeasurer, styles: TimelineStyles, eye: Painter, eyeOff: Painter, locks: List<Painter>, outline: Path, pictures: Map<Long, StripPicture>, appear: Float) {
    val id = view.liftId ?: return
    val row = view.rowOf(id) ?: return
    val layer = view.layerAt(row) ?: return
    val state = view.state
    val time = view.timeScale()
    val stripe = TimelineMath.frameTimeMs(2 * TimelineMath.tickStep(view.fps, view.dpPerSecond), view.fps) * time.pxPerMs
    val amount = view.liftAmount
    val rowH = view.rowH
    drawRect(Am.TimelineBg, alpha = LIFT_DIM * amount)
    translate(top = -view.rulerH) {
        val top = view.shownTop(row, id)
        val grow = 1 + (CLIP_LIFT - 1) * amount
        scale(grow, grow, Offset(size.width / 2, top + rowH / 2)) {
            val step = LiftShadowStep.toPx()
            for (i in 1..4) drawRect(Color.Black, Offset(-i * step, top - i * step + step), Size(size.width + 2 * i * step, rowH + 2 * i * step), alpha = LIFT_SHADOW_ALPHA * amount)
            drawRect(Am.TimelineBg, Offset(0f, top), Size(size.width, rowH), alpha = amount)
            drawRow(layer, id == state.selectedId, top, view.timeFor(id, time), stripe, measurer, styles, if (layer.hidden) eyeOff else eye, locks.of(layer), outline, state.scene, state.frame, pictures[id], view.keyFrames(layer), appear, headerWidth = view.headerWidth, hovered = id == view.hoveredId, usable = state.sourcePick?.let { id in it.usable }, missing = layer.usesMissing(state.missingMedia))
        }
    }
}

private fun List<Painter>.of(layer: Layer): Painter = this[if (layer.locked) 1 else if (layer.timingLocked) 2 else 0]

private fun DrawScope.drawProxyProgress(left: Float, right: Float, top: Float, done: Float) {
    val from = max(left, 0f)
    val to = min(right, size.width)
    if (from >= to) return
    val height = ProxyLineHeight.toPx()
    val y = top + (TrackHeight - BarInset).toPx() - height - ProxyLineInset.toPx()
    drawRect(Color.Black.copy(alpha = 0.35f), Offset(from, y), Size(to - from, height))
    drawRect(Am.Accent, Offset(from, y), Size((to - from) * done.coerceIn(0f, 1f), height))
}

private fun DrawScope.drawProxyBadge(left: Float, right: Float, top: Float) {
    val bottom = top + (TrackHeight - BarInset).toPx()
    val side = (TrackHeight - BarInset * 2).toPx() * 0.44f
    val x = min(right, size.width) - side - 8.dp.toPx()
    if (x < max(left, 0f) + side) return
    val y = bottom - side - 3.dp.toPx()
    drawRoundRect(Am.Accent, Offset(x, y), Size(side, side), CornerRadius(side * 0.25f))
    val stroke = max(1.2f, side * 0.13f)
    val stem = x + side * 0.36f
    val from = y + side * 0.24f
    val to = y + side * 0.78f
    val r = side * 0.15f
    val bowl = stem + side * 0.14f
    drawLine(Am.OnAccent, Offset(stem, from), Offset(stem, to), stroke, StrokeCap.Round)
    drawLine(Am.OnAccent, Offset(stem, from), Offset(bowl, from), stroke)
    drawLine(Am.OnAccent, Offset(stem, from + 2 * r), Offset(bowl, from + 2 * r), stroke)
    drawArc(Am.OnAccent, -90f, 180f, false, Offset(bowl - r, from), Size(2 * r, 2 * r), style = Stroke(stroke))
}

private fun DrawScope.drawRangeMarks(time: TimeScale) {
    for (ms in listOfNotNull(app.absentmotion.export.ExportMarks.inMs, app.absentmotion.export.ExportMarks.outMs)) {
        val x = time.x(ms.toFloat())
        if (x < -2.dp.toPx() || x > size.width + 2.dp.toPx()) continue
        drawRect(Am.Accent, Offset(x - 1.dp.toPx(), 0f), Size(2.dp.toPx(), size.height))
    }
}

private fun DrawScope.drawMarks(marks: List<Scene.Mark>, time: TimeScale, outline: Path, measurer: TextMeasurer) {
    fun shade(mark: Scene.Mark) = mark.colour?.let(::parseColor)?.let { Color(it) } ?: BookmarkColor
    for (mark in marks) drawBookmark(time.x(mark.t.toFloat()), outline, shade(mark).copy(alpha = BOOKMARK_ALPHA))
    val named = marks.filter { it.name.isNotEmpty() }
    for ((i, mark) in named.withIndex()) {
        val x = time.x(mark.t.toFloat())
        if (x < -10.dp.toPx() || x > size.width) continue
        val next = named.getOrNull(i + 1)?.let { time.x(it.t.toFloat()) } ?: Float.MAX_VALUE
        val room = minOf(next, size.width) - x - 8.dp.toPx()
        if (room < 24.dp.toPx()) continue
        val laid = measurer.measure(mark.name, TextStyle(color = shade(mark), fontSize = 9.sp), TextOverflow.Ellipsis, false, 1, constraints = Constraints(maxWidth = room.toInt()))
        drawRoundRect(Color.Black.copy(alpha = 0.65f), Offset(x + 3.dp.toPx(), 1.dp.toPx()), Size(laid.size.width + 4.dp.toPx(), laid.size.height.toFloat()), CornerRadius(3.dp.toPx()))
        drawText(laid, topLeft = Offset(x + 5.dp.toPx(), 1.dp.toPx()))
    }
}

private fun DrawScope.drawBookmark(x: Float, outline: Path, colour: Color) {
    if (x < -10.dp.toPx() || x > size.width + 10.dp.toPx()) return
    val half = BookmarkLineWidth.toPx() / 2
    drawRect(colour, Offset(x - half, 0f), Size(2 * half, RulerHeight.toPx()))
    outline.rewind()
    if (false) {
        val side = 7.dp.toPx()
        val bottom = 11.dp.toPx()
        outline.moveTo(x + half, 1.dp.toPx())
        outline.lineTo(x + half, bottom)
        outline.quadraticTo(x + half - side * 0.85f, bottom, x + half - side, 1.dp.toPx())
    } else {
        outline.moveTo(x + half, BookmarkFlagTop.toPx())
        outline.lineTo(x + half, BookmarkFlagBottom.toPx())
        outline.lineTo(x + half - BookmarkFlagSide.toPx(), BookmarkFlagBottom.toPx())
    }
    outline.close()
    drawPath(outline, colour)
}

private fun DrawScope.drawCacheBar(view: TimelineView, time: TimeScale, fps: Int, left: Float, rulerH: Float) {
    val runs = view.cacheRuns()
    if (runs.isEmpty()) return
    val height = CacheBarHeight.toPx()
    val top = rulerH - height - 1.dp.toPx()
    clipRect(left = left) {
        for (run in runs) {
            val start = time.x(TimelineMath.frameTimeMs(run.first, fps))
            val end = time.x(TimelineMath.frameTimeMs(run.last + 1, fps))
            if (end < left || start > size.width) continue
            drawRect(CacheBarColor, Offset(start, top), Size(end - start, height))
        }
    }
}

private fun DrawScope.drawRuler(time: TimeScale, fps: Int, lastFrame: Int, tickFrames: Int) {
    val width = TickWidth.toPx()
    val colour = TickColor
    val firstSecond = floor(time.time(0f) / 1000f).toInt().coerceAtLeast(0)
    val lastSecond = min(floor(time.time(size.width) / 1000f).toInt(), lastFrame / fps)
    for (second in firstSecond..lastSecond) {
        for (i in 0 until fps step tickFrames) {
            val frame = second * fps + i
            if (frame > lastFrame) return
            val height = when {
                i == 0 -> TickSecond
                i * 2 == fps -> TickHalfSecond
                else -> TickShort
            }
            drawRect(colour, Offset(time.x(TimelineMath.frameTimeMs(frame, fps)), 0f), Size(width, height.toPx()))
        }
    }
}

private fun DrawScope.drawRetimeMarks(scene: Scene, time: TimeScale) {
    val width = TickWidth.toPx()
    val flag = TickShort.toPx()
    fun mark(ms: Int, direction: Float) {
        val x = time.x(scene.frameTime(scene.frameAt(ms)).toFloat())
        drawLine(RetimeMarkColor, Offset(x, 0f), Offset(x, flag * 2), width)
        drawLine(RetimeMarkColor, Offset(x, 0f), Offset(x + direction * flag / 2, 0f), width)
    }
    if (scene.retimeIn > 0) mark(scene.retimeIn, 1f)
    if (scene.retimeOut > 0) mark(scene.retimeOut, -1f)
}

private fun DrawScope.drawRow(
    layer: Layer, selected: Boolean, top: Float, time: TimeScale, stripe: Float,
    measurer: TextMeasurer, styles: TimelineStyles, eye: Painter, lock: Painter, outline: Path, scene: Scene, frame: Int, picture: StripPicture?, keyFrames: List<Int>, appear: Float = 1f, held: Int? = null, limit: Boolean? = null, headerWidth: Float = 0f, hovered: Boolean = false, hoverKey: Int? = null, otherKeys: List<Int> = emptyList(), usable: Boolean? = null, missing: Boolean = false, track: Boolean = false, part: RowPart = RowPart.All,
    cosmos: Boolean = false, cosmosSide: app.absentmotion.ui.theme.CosmosSide = app.absentmotion.ui.theme.CosmosSide.Edit, barH: Float = TrackHeight.toPx(),
    onLabelBounds: ((Rect) -> Unit)? = null,
) {
    val barTop = if (cosmos) top else top + BarInset.toPx()
    val barBottom = if (cosmos) top + barH else top + (TrackHeight - BarInset).toPx()
    val centre = (barTop + barBottom) / 2f
    val left = time.x(layer.startTime.toFloat())
    val gapPx = if (cosmos) CosmosClipGap.toPx() else ClipGap.toPx()
    val right = time.x(layer.endTime + 1f) - if (track) gapPx else 0f
    val chosen = selected || layer.id in MultiSelect.ids

    if (part == RowPart.Fixed) {
        if (!cosmos && !false) drawRowEnds(layer, chosen, top, eye, lock)
        return
    }
    if (!cosmos && !track && layer.kind == "camera" && layer.id == scene.defaultCameraId) drawRect(CameraBar.copy(alpha = 0.1f), Offset(0f, top), Size(size.width, TrackHeight.toPx()))
    if (false && !track && chosen) drawRect(Color.Black, Offset(headerWidth, top), Size(size.width - headerWidth, TrackHeight.toPx()), alpha = SelectedRowShade)
    val palette = Am.side(cosmosSide)
    val isMedia = layer.kind != "audio" && layer.kind != "text" && layer.kind != "shape" && layer.kind != "nullobj" && layer.kind != "camera" && layer.kind != "light"
    if (layer.kind == "audio") drawAudioBar(outline, layer, left, right, barTop, barBottom, time.pxPerMs, cosmos = cosmos)
    else drawBar(outline, left, right, barTop, barBottom, stripe, picture, layer.startTime, time.pxPerMs, layer.kind == "text", layer.kind == "camera", cosmos = cosmos, cosmosSide = cosmosSide, mediaPlaceholder = cosmos && isMedia)
    if (!cosmos) layer.labelColour?.let { drawTagCorner(outline, left, barTop, (barBottom - barTop) / 2, Color(it.start)) }
    val mediaLabel = picture != null || (cosmos && isMedia && track)
    val labelStyle = if (mediaLabel || missing) styles.mediaLabel else if (layer.kind == "audio") styles.audioLabel else styles.label
    val labelLeft = if (cosmos) max(left, 0f) else if (false) max(left, headerWidth) else left
    val showLabel = if (cosmos) {
        missing || layer.kind == "text" || (cosmosSide == app.absentmotion.ui.theme.CosmosSide.Effect && layer.kind != "audio") || (cosmosSide == app.absentmotion.ui.theme.CosmosSide.Effect && layer.kind == "audio")
    } else {
        missing || layer.kind != "audio" || app.absentmotion.library.TimelineRows.audioNames
    }
    if (showLabel) {
        val textLeft = if (missing && right > left) drawMissingBar(outline, left, right, barTop, barBottom, labelLeft) else labelLeft
        val keyLimit = if (cosmos && cosmosSide == app.absentmotion.ui.theme.CosmosSide.Effect && keyFrames.isNotEmpty()) {
            val firstKeyX = keyFrames.asSequence()
                .map { time.x(scene.frameStart(it).toFloat()) }
                .filter { it > textLeft + 14.dp.toPx() && it < right }
                .minOrNull()
            firstKeyX?.let { it - CosmosKeyframeSize.toPx() / 2f - 4.dp.toPx() } ?: right
        } else right
        val textWidth = drawLabel(layer.shownName(), measurer, textLeft, min(right, keyLimit), barTop, barBottom, labelStyle, backdrop = mediaLabel && !cosmos, cosmos = cosmos)
        if (onLabelBounds != null && right > left) {
            val hitLeft = max(left, 0f)
            val hitRight = min(right, max(hitLeft + max(textWidth + 18.dp.toPx(), 48.dp.toPx()), hitLeft + 24.dp.toPx()))
            if (hitRight > hitLeft) onLabelBounds(Rect(hitLeft, barTop, hitRight, barBottom))
        }
    }
    if (cosmos && cosmosSide == app.absentmotion.ui.theme.CosmosSide.Effect) {
        drawKeyframes(keyFrames, scene, selected, frame, time, left, right, centre, outline, appear, held, hoverKey, cosmos = true, cosmosSide = cosmosSide)
    } else if (!cosmos) {
        drawOtherKeys(otherKeys, scene, time, left, right, centre, outline)
        drawKeyframes(keyFrames, scene, selected, frame, time, left, right, centre, outline, appear, held, hoverKey)
    }
    if (cosmos) {
        if (layer.hidden) drawRoundRect(palette.ground, Offset(left, barTop), Size(max(0f, right - left), barBottom - barTop), CornerRadius(CosmosBarRadius.toPx()), alpha = HIDDEN_ALPHA)
        if (chosen && right > left) {
            val strokeW = 2.dp.toPx()
            val insetStroke = strokeW / 2f
            val r = CosmosBarRadius.toPx()
            drawRoundRect(
                color = if (limit != null) LimitColor else palette.text,
                topLeft = Offset(max(left, 0f) + insetStroke, barTop + insetStroke),
                size = Size((min(right, size.width) - max(left, 0f) - strokeW).coerceAtLeast(1f), (barBottom - barTop - strokeW).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(r),
                style = Stroke(strokeW),
            )
        }
        if (layer.timingLocked && right - left > PictureClip.toPx()) {
            val icon = lock.intrinsicSize * 0.65f
            translate(min(right, size.width) - icon.width - 6.dp.toPx(), centre - icon.height / 2) { with(lock) { draw(icon, alpha = 0.7f) } }
        }
    } else if (track) {
        if (layer.hidden) drawRect(Am.TimelineBg, Offset(left, barTop), Size(max(0f, right - left), barBottom - barTop), alpha = HIDDEN_ALPHA)
        if (layer.timingLocked && right - left > PictureClip.toPx()) {
            val icon = lock.intrinsicSize * 0.7f
            translate(min(right, size.width) - icon.width - 4.dp.toPx(), centre - icon.height / 2) { with(lock) { draw(icon) } }
        }
        if (false || chosen) drawDeskClipFrame(left, right, barTop, barBottom, headerWidth, chosen, hovered, limit)
        if (selected && !false) {
            drawGrip(outline, left, barTop, barBottom, start = true, appear, limit == true)
            drawGrip(outline, right, barTop, barBottom, start = false, appear, limit == false)
        }
    } else if (false) {
        drawDeskClipFrame(left, right, barTop, barBottom, headerWidth, chosen, hovered, limit)
        drawDeskHeader(layer.shownName(), layer.hidden, layer.locked || layer.timingLocked, layer.labelColour, chosen, hovered, top, headerWidth, eye, lock, measurer, styles, layer.node["clippingMask"] == "true")
    } else {
        if (chosen) {
            drawGrip(outline, left, barTop, barBottom, start = true, appear, limit == true)
            drawGrip(outline, right, barTop, barBottom, start = false, appear, limit == false)
        }
        if (part == RowPart.All) drawRowEnds(layer, chosen, top, eye, lock)
    }
    if (usable == false) drawRect(if (cosmos) palette.ground else Am.TimelineBg, Offset(if (track) left else 0f, top), Size(if (track) max(0f, right - left) else size.width, barBottom - barTop), alpha = 0.7f)
    else if (usable == true && right > left) drawRoundRect(if (cosmos) palette.accent else Am.Accent, Offset(left + 1.dp.toPx(), barTop + 1.dp.toPx()), Size(right - left - 2.dp.toPx(), barBottom - barTop - 2.dp.toPx()), CornerRadius((if (cosmos) CosmosBarRadius else BarRadius).toPx()), style = Stroke(2.dp.toPx()))
}

private fun DrawScope.drawRowEnds(layer: Layer, chosen: Boolean, top: Float, eye: Painter, lock: Painter) {
    if (!chosen) drawGrabLines(Offset(size.width - HandleInset.toPx(), top + TrackHeight.toPx() / 2))
    drawHeader(top, eye, lock, layer.locked || layer.timingLocked, layer.labelColour, layer.id in MultiSelect.ids, layer.node["clippingMask"] == "true")
}

private fun DrawScope.drawDeskClipFrame(left: Float, right: Float, top: Float, bottom: Float, headerWidth: Float, chosen: Boolean, hovered: Boolean, limit: Boolean?) {
    val from = max(left, headerWidth)
    val to = min(right, size.width)
    if (to <= from || !chosen && !hovered) return
    val stroke = (if (chosen) 2.dp else 1.dp).toPx()
    val inset = stroke / 2
    drawRoundRect(if (chosen) Am.SelectionBorder else Color.White.copy(alpha = 0.65f), Offset(from + inset, top + inset), Size(to - from - stroke, bottom - top - stroke), CornerRadius(BarRadius.toPx()), style = Stroke(stroke))
    if (!chosen || !false) return
    val width = 3.dp.toPx()
    val height = (bottom - top) * 0.5f
    for (i in 0..1) {
        val start = i == 0
        val edge = if (start) left else right
        if (edge < headerWidth || edge > size.width) continue
        val x = if (start) edge + 3.dp.toPx() else edge - 3.dp.toPx() - width
        drawRoundRect(if (limit == start) LimitColor else Am.SelectionHandle, Offset(x, (top + bottom - height) / 2), Size(width, height), CornerRadius(width / 2))
    }
}

private fun DrawScope.drawDeskHeader(name: String, hidden: Boolean, locked: Boolean, tag: LabelColour?, chosen: Boolean, hovered: Boolean, top: Float, width: Float, eye: Painter, lock: Painter, measurer: TextMeasurer, styles: TimelineStyles, clipped: Boolean = false) {
    val height = TrackHeight.toPx()
    drawRect(Am.TimelineBg, Offset(0f, top), Size(width, height))
    val pillHeight = height - HeaderInset.toPx() * 2
    val pillTop = Offset(-pillHeight, top + HeaderInset.toPx())
    val trim = if (clipped) DeskClipTrim.toPx() else 0f
    val pill = Size(width - 2.dp.toPx() - trim + pillHeight, pillHeight)
    if (clipped) drawClipHook(width - 2.dp.toPx() - trim + 1.dp.toPx(), top + height / 2)
    val radius = CornerRadius(pillHeight / 2)
    drawRoundRect(HeaderFill, pillTop, pill, radius)
    if (chosen) drawRoundRect(Am.Accent.copy(alpha = 0.28f), pillTop, pill, radius)
    else if (hovered) drawRoundRect(Am.Field, pillTop, pill, radius)
    drawRoundRect(HeaderEdge, pillTop, pill, radius, style = Stroke(0.5.dp.toPx()))
    if (chosen) drawRect(Am.Accent, Offset(0f, pillTop.y), Size(3.dp.toPx(), pillHeight))
    tag?.let { drawRect(Color(it.start), Offset(0f, pillTop.y), Size(3.dp.toPx(), pillHeight)) }
    val icon = eye.intrinsicSize
    translate(EyeCentre.toPx() - icon.width / 2, top + (height - icon.height) / 2) { with(eye) { draw(icon) } }
    drawPadlock(lock, locked, top, height)
    val left = (ThumbLeft + ThumbSize + 4.dp).toPx()
    val room = (width - trim - left - pillHeight / 2 - 4.dp.toPx()).toInt()
    if (room < 1) return
    val text = measurer.measure(name, if (hidden) styles.hiddenHeader else styles.header, TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = room))
    drawText(text, topLeft = Offset(left, top + (height - text.size.height) / 2))
}

internal fun Layer.usesMissing(missing: Set<String>) = missing.isNotEmpty() && node.mediaUris().any { it in missing }

private val MissingShade = Color(0xF0595959)

private fun DrawScope.drawMissingBar(outline: Path, left: Float, right: Float, top: Float, bottom: Float, labelLeft: Float): Float {
    outline.rewind()
    outline.addRoundRect(RoundRect(left, top, right, bottom, CornerRadius(BarRadius.toPx())))
    clipPath(outline) { drawRect(MissingShade, Offset(left, top), Size(right - left, bottom - top)) }
    val r = (bottom - top) * 0.22f
    val c = Offset(max(labelLeft, left) + 6.dp.toPx() + r, (top + bottom) / 2)
    drawNoEntry(c, r)
    return c.x + r + 2.dp.toPx()
}

internal fun DrawScope.drawNoEntry(c: Offset, r: Float) {
    val w = max(1.5f, r * 0.3f)
    drawCircle(Color.White, r, c, style = Stroke(w))
    drawLine(Color.White, Offset(c.x - r * 1.2f, c.y + r * 1.2f), Offset(c.x + r * 1.2f, c.y - r * 1.2f), w, StrokeCap.Round)
}

private fun DrawScope.drawBar(
    outline: Path, left: Float, right: Float, top: Float, bottom: Float, stripe: Float,
    picture: StripPicture?, startTime: Int, pxPerMs: Float, text: Boolean = false, camera: Boolean = false,
    cosmos: Boolean = false, cosmosSide: app.absentmotion.ui.theme.CosmosSide = app.absentmotion.ui.theme.CosmosSide.Edit,
    mediaPlaceholder: Boolean = false,
) {
    val radius = (if (cosmos) CosmosBarRadius else BarRadius).toPx()
    val from = max(left, -2 * radius)
    val to = min(right, size.width + 2 * radius)
    if (from >= to) return
    if (!cosmos) drawRect(BarShadow, Offset(from, bottom - radius), Size(to - from, radius + BarShadowHeight.toPx()))
    outline.rewind()
    outline.addRoundRect(RoundRect(from, top, to, bottom, CornerRadius(radius)))
    val fill = when {
        cosmos && cosmosSide == app.absentmotion.ui.theme.CosmosSide.Effect -> Am.CosmosEffect.titleBar
        cosmos && text -> Am.CosmosEdit.titleBar
        cosmos && mediaPlaceholder -> Am.CosmosEdit.trayTint
        cosmos -> Am.CosmosEdit.titleBar
        camera -> CameraBar
        text -> TextBar
        else -> Am.LayerBar
    }
    clipPath(outline) {
        drawRect(fill, Offset(from, top), Size(to - from, bottom - top))
        if (picture != null) {
            val tileHeight = (bottom - top).roundToInt().coerceAtLeast(1)
            val tileWidth = (tileHeight.toFloat() * picture.size.width / picture.size.height).roundToInt().coerceAtLeast(1)
            var x = left + tileWidth * floor((from - left) / tileWidth)
            while (x < to) {
                val projectTime = startTime + (x - left) / pxPerMs
                val frame = picture.frames.lastOrNull { it.first <= projectTime + 1 }?.second
                val bitmap = frame ?: picture.bitmap
                drawImage(bitmap, srcOffset = if (frame == null) picture.offset else IntOffset.Zero,
                    srcSize = if (frame == null) picture.size else IntSize(bitmap.width, bitmap.height),
                    dstOffset = IntOffset(x.roundToInt(), top.roundToInt()), dstSize = IntSize(tileWidth, tileHeight))
                x += tileWidth
            }
        }
    }
}

private fun DrawScope.drawKeyframes(
    frames: List<Int>, scene: Scene, selected: Boolean, frame: Int, time: TimeScale,
    left: Float, right: Float, centre: Float, outline: Path, appear: Float = 1f, held: Int? = null, hoverKey: Int? = null,
    cosmos: Boolean = false, cosmosSide: app.absentmotion.ui.theme.CosmosSide = app.absentmotion.ui.theme.CosmosSide.Edit,
) {
    if (frames.isEmpty()) return
    val grabbed = held?.let { h -> frames.minByOrNull { abs(it - h) } }
    clipRect(left = max(left, 0f), right = min(right, size.width)) {
        for (keyFrame in frames) {
            val x = time.x(scene.frameStart(keyFrame).toFloat())
            val maxReach = if (cosmos) CosmosKeyframeSize.toPx() else KeyHere.width.toPx()
            if (x < -maxReach || x > size.width + maxReach) continue
            val here = selected && (keyFrame == frame || keyFrame == grabbed)
            if (cosmos) {
                val half = CosmosKeyframeSize.toPx() / 2f
                outline.rewind()
                outline.moveTo(x, centre - half)
                outline.lineTo(x + half, centre)
                outline.lineTo(x, centre + half)
                outline.lineTo(x - half, centre)
                outline.close()
                val palette = Am.side(cosmosSide)
                drawPath(outline, palette.keyframe)
                drawPath(outline, palette.keyframeEdge, style = Stroke(1.5.dp.toPx()))
                continue
            }
            val grow = (if (selected) 0.7f + 0.3f * appear else 1f) * if (false && keyFrame == hoverKey) 1.25f else 1f
            val half = (if (here) KeyHere else if (selected) KeyOther else KeyFaint).let { Offset(it.width.toPx() / 2 * grow, it.height.toPx() / 2 * grow) }
            outline.rewind()
            outline.moveTo(x, centre - half.y)
            outline.lineTo(x + half.x, centre)
            outline.lineTo(x, centre + half.y)
            outline.lineTo(x - half.x, centre)
            outline.close()
            if (!selected) {
                drawPath(outline, Am.KeyDiamond.copy(alpha = 0.7f))
                continue
            }
            drawPath(outline, Color.Black, style = Stroke(1.4.dp.toPx()))
            drawPath(outline, if (here) Am.Accent else Am.KeyDiamond)
        }
    }
}

private fun DrawScope.drawOtherKeys(frames: List<Int>, scene: Scene, time: TimeScale, left: Float, right: Float, centre: Float, outline: Path) {
    if (frames.isEmpty()) return
    val half = Offset(KeyFaint.width.toPx() / 2, KeyFaint.height.toPx() / 2)
    clipRect(left = max(left, 0f), right = min(right, size.width)) {
        for (keyFrame in frames) {
            val x = time.x(scene.frameStart(keyFrame).toFloat())
            if (x < -half.x || x > size.width + half.x) continue
            outline.rewind()
            outline.moveTo(x, centre - half.y)
            outline.lineTo(x + half.x, centre)
            outline.lineTo(x, centre + half.y)
            outline.lineTo(x - half.x, centre)
            outline.close()
            drawPath(outline, Am.KeyDiamond.copy(alpha = 0.4f))
        }
    }
}

private fun DrawScope.drawTagCorner(outline: Path, left: Float, top: Float, side: Float, colour: Color) {
    outline.rewind()
    outline.moveTo(left, top + side)
    outline.lineTo(left, top)
    outline.lineTo(left + side, top)
    outline.close()
    drawPath(outline, colour)
}

private fun DrawScope.drawLabel(label: String, measurer: TextMeasurer, left: Float, right: Float, top: Float, bottom: Float, style: TextStyle, backdrop: Boolean = false, cosmos: Boolean = false): Float {
    val inset = if (cosmos) 9.dp.toPx() else LabelInset.toPx()
    val room = min((right - left - 2 * inset).toInt(), MaxLabel.roundToPx())
    if (room < 1 || left + inset > size.width || left + inset + room < 0) return 0f
    val whole = measurer.measure(label, style, TextOverflow.Ellipsis, maxLines = 1)
    val text = if (whole.size.width <= room) whole else measurer.measure(label, style, TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = room))
    val textTop = (top + bottom - text.size.height) / 2
    if (backdrop) drawRoundRect(Color.Black.copy(alpha = 0.65f), Offset(left + inset - 3.dp.toPx(), textTop), Size(text.size.width + 6.dp.toPx(), text.size.height.toFloat()), CornerRadius(3.dp.toPx()))
    drawText(text, topLeft = Offset(left + inset, textTop))
    return text.size.width.toFloat()
}

private fun DrawScope.drawGrip(outline: Path, edge: Float, top: Float, bottom: Float, start: Boolean, appear: Float = 1f, limit: Boolean = false) {
    val width = (GripZone - GripGap * 2).toPx()
    val left = if (start) edge - GripGap.toPx() - width else edge + GripGap.toPx()
    if (left > size.width || left + width < 0) return
    val far = CornerRadius((bottom - top) / 2)
    val near = CornerRadius(1.dp.toPx())
    val rect = Rect(left, top, left + width, bottom)
    outline.rewind()
    outline.addRoundRect(
        if (start) RoundRect(rect, topLeft = far, bottomLeft = far, topRight = near, bottomRight = near)
        else RoundRect(rect, topLeft = near, bottomLeft = near, topRight = far, bottomRight = far),
    )
    drawPath(outline, if (limit) LimitColor else GripColor, alpha = appear)

    val centre = rect.center
    val reach = 1.95.dp.toPx() * if (start) 1 else -1
    val rise = 4.1.dp.toPx()
    val tip = Offset(centre.x - reach, centre.y)
    for (side in intArrayOf(-1, 1)) {
        drawLine(Am.TimelineBg, Offset(centre.x + reach, centre.y + side * rise), tip, 1.5.dp.toPx(), StrokeCap.Round, alpha = appear)
    }
}

private fun DrawScope.drawGrabLines(centre: Offset) {
    val half = 4.dp.toPx()
    for (line in -1..1) {
        val y = centre.y + line * 2.85.dp.toPx()
        drawLine(HandleColor, Offset(centre.x - half, y), Offset(centre.x + half, y), 0.7.dp.toPx())
    }
}

private fun DrawScope.drawPadlock(lock: Painter, locked: Boolean, top: Float, height: Float) {
    val icon = lock.intrinsicSize
    if (lockReveal > 0f) translate(LockCentre.toPx() - icon.width / 2, top + (height - icon.height) / 2) { with(lock) { draw(icon, alpha = lockReveal) } }
    if (locked && lockReveal < 1f) {
        val small = icon * 0.7f
        translate((ThumbLeft + ThumbSize).toPx() - small.width * 0.6f, top + height / 2) { with(lock) { draw(small, alpha = 1f - lockReveal) } }
    }
}

private fun DrawScope.drawHeader(top: Float, eye: Painter, lock: Painter, locked: Boolean, tag: LabelColour?, checked: Boolean, clipped: Boolean = false) {
    val height = (TrackHeight - HeaderInset * 2).toPx()
    val topLeft = Offset(-height, top + HeaderInset.toPx())
    val trim = if (clipped) ClipTrim.toPx() else 0f
    val pill = Size(HeaderWidth.toPx() + height - trim, height)
    if (clipped) drawClipHook(HeaderWidth.toPx() - trim + 1.dp.toPx(), top + TrackHeight.toPx() / 2)
    val radius = CornerRadius(height / 2)
    drawRoundRect(if (checked) Am.Accent else HeaderFill, topLeft, pill, radius)
    drawRoundRect(HeaderEdge, topLeft, pill, radius, style = Stroke(0.5.dp.toPx()))
    if (tag != null) drawRect(Color(tag.start), Offset(0f, topLeft.y + 0.7.dp.toPx()), Size(TagStripWidth.toPx(), height - 1.8.dp.toPx()))
    drawPadlock(lock, locked, top, TrackHeight.toPx())
    if (MultiSelect.active) {
        if (checked) {
            val centre = Offset(EyeCentre.toPx(), top + TrackHeight.toPx() / 2)
            drawCircle(HeaderFill, 7.5.dp.toPx(), centre)
            val path = Path().apply {
                moveTo(centre.x - 3.5.dp.toPx(), centre.y)
                lineTo(centre.x - 1.dp.toPx(), centre.y + 2.5.dp.toPx())
                lineTo(centre.x + 4.dp.toPx(), centre.y - 3.dp.toPx())
            }
            drawPath(path, Am.Accent, style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round))
        }
        return
    }
    val icon = eye.intrinsicSize
    translate(EyeCentre.toPx() - icon.width / 2, top + (TrackHeight.toPx() - icon.height) / 2) {
        with(eye) { draw(icon) }
    }
}

private val hookPath = Path()

private fun DrawScope.drawClipHook(x: Float, y: Float) {
    val bend = 3.dp.toPx()
    val end = x + 8.dp.toPx()
    val tip = y + 11.dp.toPx()
    val head = 3.dp.toPx()
    val hook = hookPath.apply {
        rewind()
        moveTo(x, y)
        lineTo(end - bend, y)
        quadraticTo(end, y, end, y + bend)
        lineTo(end, tip)
        moveTo(end - head, tip - head)
        lineTo(end, tip)
        lineTo(end + head, tip - head)
    }
    drawPath(hook, Color.Black.copy(alpha = 0.45f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(hook, Am.OnDark, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawPlayhead(originX: Float, timecode: String, measurer: TextMeasurer, styles: TimelineStyles, outline: Path, onBookmark: Boolean, minLeft: Float = Float.NEGATIVE_INFINITY, note: String? = null, cosmos: Boolean = false) {
    val width = PlayheadWidth.toPx()
    drawRect(if (onBookmark) BookmarkColor else if (cosmos) Color.White else Am.OnDark, Offset(originX, 0f), Size(width, size.height))
    if (onBookmark) {
        val centre = originX + width / 2
        outline.rewind()
        if (false) {
            val peak = 5.dp.toPx()
            val tip = 11.dp.toPx()
            outline.moveTo(centre - peak, 0f)
            outline.lineTo(centre + peak, 0f)
            outline.quadraticTo(centre + peak, tip * 0.65f, centre, tip)
            outline.quadraticTo(centre - peak, tip * 0.65f, centre - peak, 0f)
        } else {
            outline.moveTo(centre, 0f)
            outline.lineTo(centre + BookmarkPeakHalf.toPx(), BookmarkFlagBottom.toPx())
            outline.lineTo(centre - BookmarkPeakHalf.toPx(), BookmarkFlagBottom.toPx())
        }
        outline.close()
        drawPath(outline, BookmarkColor)
    }
    if (cosmos) return

    val left = maxOf(minLeft, originX + (width - PillWidth.toPx()) / 2)
    val right = left + PillWidth.toPx()
    val top = PillTop.toPx()
    val bottom = top + PillHeight.toPx()
    val notch = PillNotch.toPx()
    val round = (if (false) 4.dp else 1.dp).toPx()
    outline.rewind()
    outline.moveTo(left + notch, top)
    outline.lineTo(right - round, top)
    outline.quadraticTo(right, top, right, top + round)
    outline.lineTo(right, bottom - round)
    outline.quadraticTo(right, bottom, right - round, bottom)
    outline.lineTo(left + round, bottom)
    outline.quadraticTo(left, bottom, left, bottom - round)
    outline.lineTo(left, top + notch)
    outline.close()
    drawPath(outline, PillColor)
    if (onBookmark) clipPath(outline) { drawPath(outline, BookmarkColor, style = Stroke(2 * PillOutline.toPx())) }

    if (note != null) {
        val text = measurer.measure(note, styles.keyNote, maxLines = 1)
        val noteLeft = right + NoteGap.toPx()
        drawRoundRect(PillColor, Offset(noteLeft, top), Size(text.size.width + 2 * NotePad.toPx(), bottom - top), CornerRadius(round))
        drawText(text, topLeft = Offset(noteLeft + NotePad.toPx(), (top + bottom - text.size.height) / 2))
    }

    val glyphs = timecode.map { measurer.measure(it.toString(), styles.timecode) }
    var x = (left + right - glyphs.sumOf { it.multiParagraph.intrinsics.maxIntrinsicWidth.toDouble() }.toFloat()) / 2
    for (glyph in glyphs) {
        drawText(glyph, topLeft = Offset(x, (top + bottom - glyph.size.height) / 2))
        x += glyph.multiParagraph.intrinsics.maxIntrinsicWidth
    }
}
