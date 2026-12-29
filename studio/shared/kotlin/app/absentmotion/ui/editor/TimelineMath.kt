package app.absentmotion.ui.editor

import app.absentmotion.model.withEdgeMotions
import app.absentmotion.model.Scene
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.input.pointer.PointerInputChange
import app.absentmotion.model.Layer
import app.absentmotion.ai.trimmedClip
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt


internal fun TimelineMath.released(end: PointerInputChange?): Boolean = end == null || !end.isConsumed

internal object TimelineMath {
    fun timeToX(timeMs: Float, nowMs: Float, originX: Float, pxPerMs: Float): Float = originX + (timeMs - nowMs) * pxPerMs

    fun xToTime(x: Float, nowMs: Float, originX: Float, pxPerMs: Float): Float = nowMs + (x - originX) / pxPerMs

    fun frameTimeMs(frame: Int, fps: Int): Float = frame * 1000f / fps

    fun glidePage(time: TimeScale, width: Int): TimeScale =
        TimeScale((floor(time.nowMs * time.pxPerMs / width) + 0.5f) * width / time.pxPerMs, width.toFloat(), time.pxPerMs)

    fun panFraction(x: Float, trackStart: Float, track: Float, thumb: Float, grab: Float): Float {
        val free = (track - thumb).coerceAtLeast(1f)
        return ((x - grab - trackStart) / free).coerceIn(0f, 1f)
    }

    fun nearestFrame(timeMs: Float, fps: Int): Int = (timeMs * fps / 1000f).roundToInt()

    fun timecode(frame: Int, fps: Int): String {
        fun two(n: Int) = n.toString().padStart(2, '0')
        return "${two(frame / fps / 60)}:${two(frame / fps % 60)}:${two(frame % fps)}"
    }

    fun keyPercent(offsetMs: Int, spanMs: Int, locale: java.util.Locale): String = "(" + String.format(locale, "%.1f", offsetMs * 100.0 / spanMs) + "%)"

    fun tickStep(fps: Int, dpPerSecond: Float): Int =
        (1..fps).firstOrNull { fps % it == 0 && it * dpPerSecond / fps >= MIN_TICK_GAP_DP } ?: fps

    fun rowsBottom(height: Float, panelTop: Float?, barHeight: Float): Float = min(panelTop ?: height, height - barHeight)

    fun maxScroll(rows: Int, rowH: Float, top: Float, bottom: Float): Float = max(0f, rows * rowH - (bottom - top))

    fun slid(startMs: Float, visibleMs: Float, maxMs: Float, later: Boolean): Float =
        (startMs + visibleMs / (if (later) 4f else -4f)).coerceIn(0f, maxMs.coerceAtLeast(0f))

    fun centredScroll(row: Int, rowH: Float, top: Float, bottom: Float): Float = (row + 0.5f) * rowH - (bottom - top) / 2

    fun visibleRows(rows: Int, rowH: Float, top: Float, bottom: Float, scroll: Float): IntRange =
        max(0, floor(scroll / rowH).toInt())..min(rows - 1, ceil((bottom - top + scroll) / rowH).toInt() - 1)

    fun aboveAddMenu(y: Float, height: Float, menu: Float, ruler: Float): Boolean = y >= 0f && y < minOf(height - menu, ruler)

    fun snapFrame(wantedMs: Float, targets: Collection<Int>, fps: Int, zoneMs: Float): Int? {
        val best = targets.minByOrNull { abs(frameTimeMs(it, fps) - wantedMs) } ?: return null
        return best.takeIf { abs(frameTimeMs(it, fps) - wantedMs) <= zoneMs }
    }

    fun bookmarkFrames(scene: Scene): Set<Int> = scene.bookmarks.mapTo(HashSet()) { scene.frameAt(it) }

    fun scrubSnapTargets(scene: Scene, desk: Boolean, enabled: Boolean): Set<Int> = if (desk || !enabled) emptySet() else bookmarkFrames(scene)

    fun scrubTarget(wantedMs: Float, bookmarks: Collection<Int>, fps: Int, zoneMs: Float, lastFrame: Int): MoveTarget {
        val limit = lastFrame + 1
        val clamped = wantedMs.coerceIn(0f, frameTimeMs(limit, fps))
        var best = -1
        var bestGap = Float.POSITIVE_INFINITY
        for (frame in bookmarks) {
            if (frame !in 0..limit) continue
            val gap = abs(frameTimeMs(frame, fps) - clamped)
            if (gap <= zoneMs && gap < bestGap) {
                best = frame
                bestGap = gap
            }
        }
        return if (best >= 0) MoveTarget(best, best) else MoveTarget(nearestFrame(clamped, fps).coerceIn(0, limit), null)
    }

    fun moveTarget(wantedMs: Float, spanMs: Float, spanFrames: Int, targets: Collection<Int>, fps: Int, zoneMs: Float): MoveTarget {
        val snapped = listOf(0f to 0, spanMs to spanFrames).flatMap { (offsetMs, offsetFrames) ->
            targets.map { hit -> Triple(hit - offsetFrames, hit, abs(frameTimeMs(hit, fps) - wantedMs - offsetMs)) }
        }.filter { it.first >= 0 && it.third <= zoneMs }.minByOrNull { it.third }
        return snapped?.let { MoveTarget(it.first, it.second) } ?: MoveTarget(nearestFrame(wantedMs, fps).coerceAtLeast(0), null)
    }

    fun movedStart(scene: Scene, layer: Layer, frame: Int): Int =
        if (frame == scene.firstShownFrame(layer.startTime)) layer.startTime else scene.frameStart(frame)

    fun snapTargets(scene: Scene, skip: Long, playhead: Int): Set<Int> = snapTargets(scene, setOf(skip), playhead)

    fun snapTargets(scene: Scene, skip: Set<Long>, playhead: Int): Set<Int> = buildSet {
        add(playhead)
        scene.bookmarks.forEach { add(scene.firstShownFrame(it)) }
        for (layer in scene.layers) if (layer.id !in skip) {
            add(scene.firstShownFrame(layer.startTime))
            add(scene.lastShownFrame(layer.endTime) + 1)
            layer.keyframeTimes().forEach { add(scene.frameAt(it)) }
        }
    }

    fun groupTarget(scene: Scene, grabbed: Layer, others: List<Layer>, found: MoveTarget): MoveTarget {
        if (others.isEmpty()) return found
        val first = scene.firstShownFrame(grabbed.startTime)
        val lowest = minOf(first, others.minOf { scene.firstShownFrame(it.startTime) })
        return if (found.frame - first >= -lowest) found else MoveTarget(first - lowest, null)
    }

    fun movedClips(scene: Scene, grabbed: Layer, others: List<Layer>, frame: Int): Scene {
        val shift = frame - scene.firstShownFrame(grabbed.startTime)
        return (listOf(grabbed) + others).fold(scene) { acc, layer ->
            acc.update(layer.id) { acc.movedClip(layer, movedStart(acc, layer, acc.firstShownFrame(layer.startTime) + shift)) }
        }
    }

    fun edgeMs(layer: Layer, start: Boolean): Float = (if (start) layer.startTime else layer.endTime + 1).toFloat()

    fun trimmedEdge(from: Scene, base: Layer, start: Boolean, wantedMs: Float): EdgeTrim {
        val frame = nearestFrame(wantedMs, from.fps)
        val edge = if (start) frame.coerceIn(0, from.lastShownFrame(base.endTime).coerceAtLeast(0)) else (frame - 1).coerceAtLeast(from.firstShownFrame(base.startTime)) + 1
        val time = if (start) from.frameStart(edge) else from.frameEnd(edge - 1)
        val trimmed = from.withEdgeMotions(base, if (start) from.trimmedClip(base, time, base.endTime) else from.trimmedClip(base, base.startTime, time))
        return EdgeTrim(trimmed, edge, time, if (start) trimmed.startTime > time else trimmed.endTime < time)
    }

    fun trimmedEdges(from: Scene, grabbed: Layer, others: List<Layer>, start: Boolean, wantedMs: Float): List<EdgeTrim> {
        val anchor = edgeMs(grabbed, start)
        return (listOf(grabbed) + others).map { trimmedEdge(from, it, start, wantedMs + (edgeMs(it, start) - anchor)) }
    }
}

internal data class MoveTarget(val frame: Int, val snap: Int?)

internal class EdgeTrim(val layer: Layer, val edge: Int, val time: Int, val limited: Boolean)

internal data class StripWindow(val rows: IntRange, val fromMs: Float, val toMs: Float, val clips: List<Long>? = null)

internal enum class RowPart { All, Moving, Live, Fixed }

internal data class TimeScale(val nowMs: Float, val originX: Float, val pxPerMs: Float) {
    fun x(timeMs: Float) = TimelineMath.timeToX(timeMs, nowMs, originX, pxPerMs)
    fun time(x: Float) = TimelineMath.xToTime(x, nowMs, originX, pxPerMs)
    fun slid(dx: Float) = TimeScale(nowMs, originX + dx, pxPerMs)
}

internal sealed interface Hit {
    data object Ruler : Hit
    data object Corner : Hit
    data object Empty : Hit

    data object Readout : Hit
    data class Eye(val id: Long) : Hit
    data class Lock(val id: Long) : Hit
    data class Locked(val id: Long) : Hit

    data class Bar(val id: Long) : Hit
    data class Key(val id: Long, val frame: Int) : Hit
    data class Header(val id: Long) : Hit
    data class Grip(val id: Long, val start: Boolean) : Hit
    data class Handle(val id: Long) : Hit
    data class Row(val id: Long) : Hit
    data class Track(val row: Int) : Hit
    data class LayerName(val id: Long, val at: androidx.compose.ui.geometry.Offset) : Hit
}

internal enum class Drag(val edit: Boolean = false) { Scrub, Scroll, Pan, Pinch, Spent, Select, TrimStart(true), TrimEnd(true), Reorder(true), Lift(true), Key(true) }

