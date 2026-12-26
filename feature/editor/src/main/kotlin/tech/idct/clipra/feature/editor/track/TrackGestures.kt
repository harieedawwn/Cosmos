package tech.idct.clipra.feature.editor.track

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import tech.idct.clipra.core.designsystem.feel.Feel
import kotlin.math.abs
import kotlin.math.hypot

/** What the timeline does with a finger. Places are dp in the view unless they say otherwise. */
interface TrackTouch {
    val model: TrackModel
    val selectedId: String?

    fun tap(hit: TrackHit)

    fun seek(timeUs: Long)

    fun zoom(factor: Float)

    /** A clip was held: opens the petals at [root], pixels in the window's root. */
    fun hold(clip: TrackClip, timeUs: Long, root: Offset)

    fun holdMoved(root: Offset)

    fun holdReleased()

    fun holdCancelled()

    fun grab(drag: TrackDrag)

    /** The finger, holding [drag], is over [timeUs]; [top] is where the clip's top would be. */
    fun dragged(drag: TrackDrag, timeUs: Long, top: Float)

    fun dropped(drag: TrackDrag, cancelled: Boolean)

    /** A layer was held by its name, and follows the finger to another place. */
    fun carry(order: RowOrder)

    fun carried(order: RowOrder, top: Float)

    fun put(order: RowOrder, cancelled: Boolean)
}

/**
 * Every gesture of the timeline in one place: drag to scrub, with a fling; pinch to zoom; drag up
 * or down to scroll the rows; a handle trims; the grip moves; holding a clip opens the petals and
 * the same finger goes on to choose one.
 */
suspend fun PointerInputScope.trackGestures(state: TrackState, touch: () -> TrackTouch) =
    coroutineScope {
        var fling: Job? = null
        awaitEachGesture {
            val down = awaitFirstDown()
            fling?.cancel()
            down.consume()
            val on = touch()
            val at = down.position / density
            val hit = on.model.hit(at.x, at.y, state, on.selectedId)
            when (val start = awaitStart(down, hit, state)) {
                Start.Tap -> on.tap(hit)

                Start.Lost -> Unit

                Start.Hold -> if (hit is TrackHit.Name) {
                    followOrder(down.id, at.y, RowOrder(hit.row), on)
                } else {
                    hit.clip()?.let { clip ->
                        on.hold(clip, state.time(at.x), state.corner + down.position)
                        followHold(down.id, state, on)
                    }
                }

                Start.Pinch -> pinch(state, on)

                is Start.Drag -> {
                    val grab = when (hit) {
                        is TrackHit.Trim -> TrackDrag(hit.grab, hit.clip)

                        is TrackHit.Grip -> TrackDrag(Grab.Move, hit.clip)

                        is TrackHit.Keyframe -> TrackDrag(Grab.Keyframe, hit.clip, hit.timeUs)
                            .takeIf {
                                hit.clip.id == on.selectedId || state.look != TrackLook.Tracks
                            }

                        else -> null
                    }?.takeIf { !on.model.rows[it.clip.row].locked }
                    when {
                        grab != null -> followDrag(down.id, start.at / density, grab, state, on)
                        start.vertical -> scrollRows(down.id, state)
                        else -> fling = scrub(down.id, state, on, this@coroutineScope)
                    }
                }
            }
        }
    }

private sealed interface Start {
    data object Tap : Start

    data object Hold : Start

    data object Pinch : Start

    /** Something else took the finger. */
    data object Lost : Start

    /** It moves; [at] is where it is by now, in pixels. */
    class Drag(val vertical: Boolean, val at: Offset) : Start
}

private fun TrackHit.clip(): TrackClip? = when (this) {
    is TrackHit.OnClip -> clip

    is TrackHit.Grip -> clip

    is TrackHit.Missing -> clip

    is TrackHit.Keyframe -> clip

    is TrackHit.Trim, is TrackHit.Transition, is TrackHit.Name, is TrackHit.Flag,
    TrackHit.Nothing,
    -> null
}

/** What the finger that just came down turns out to do. */
private suspend fun AwaitPointerEventScope.awaitStart(
    down: PointerInputChange,
    hit: TrackHit,
    state: TrackState,
): Start {
    val slop = viewConfiguration.touchSlop
    val canHold = hit.clip() != null || hit is TrackHit.Name
    val scrolls = state.maxScroll > 0f
    var moved = Offset.Zero
    val end = down.uptimeMillis + Feel.HOLD_MS
    var now = down.uptimeMillis
    while (true) {
        val event = if (canHold) {
            withTimeoutOrNull((end - now).coerceAtLeast(1)) { awaitPointerEvent() }
                ?: return Start.Hold
        } else {
            awaitPointerEvent()
        }
        if (event.changes.count { it.pressed } > 1) return Start.Pinch
        val change = event.changes.firstOrNull { it.id == down.id } ?: return Start.Lost
        now = change.uptimeMillis
        if (change.changedToUp()) {
            change.consume()
            return Start.Tap
        }
        if (change.isConsumed || !change.pressed) return Start.Lost
        moved += change.positionChange()
        change.consume()
        if (canHold && now >= end) return Start.Hold
        if (hypot(moved.x, moved.y) >= slop) {
            val vertical = scrolls && abs(moved.y) > abs(moved.x)
            return Start.Drag(vertical, change.position)
        }
    }
}

private suspend fun AwaitPointerEventScope.followHold(
    id: PointerId,
    state: TrackState,
    on: TrackTouch,
) {
    var ended = false
    try {
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: break
            val up = change.changedToUp()
            change.consume()
            on.holdMoved(state.corner + change.position)
            if (up) {
                ended = true
                on.holdReleased()
                break
            }
            if (!change.pressed) break
        }
    } finally {
        if (!ended) on.holdCancelled()
    }
}

/** Runs the clips under the playhead with the finger, and lets them roll on when it lifts. */
private suspend fun AwaitPointerEventScope.scrub(
    id: PointerId,
    state: TrackState,
    on: TrackTouch,
    scope: CoroutineScope,
): Job? {
    val speed = VelocityTracker()
    // The time is kept here: rounding each small step to the project's would lose some.
    var time = state.playheadUs().toDouble()
    val limit = on.model.project.durationUs.toDouble()
    val by = { dp: Float ->
        time = (time - dp / state.dpPerSecond() * 1_000_000.0).coerceIn(0.0, limit)
        on.seek(time.toLong())
    }
    while (true) {
        val event = awaitPointerEvent()
        if (event.changes.count { it.pressed } > 1) {
            pinch(state, on)
            return null
        }
        val change = event.changes.firstOrNull { it.id == id } ?: return null
        speed.addPosition(change.uptimeMillis, change.position)
        if (change.changedToUp()) {
            change.consume()
            break
        }
        if (!change.pressed) return null
        val dx = change.positionChange().x
        change.consume()
        if (dx != 0f) by(dx / density)
    }
    val velocity = speed.calculateVelocity().x / density
    if (abs(velocity) < MIN_FLING) return null
    return scope.launch {
        var last = 0f
        AnimationState(0f, velocity).animateDecay(exponentialDecay(Feel.FLING_FRICTION)) {
            by(value - last)
            last = value
            if (time <= 0.0 || time >= limit) cancelAnimation()
        }
    }
}

private suspend fun AwaitPointerEventScope.scrollRows(id: PointerId, state: TrackState) {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: return
        if (!change.pressed) {
            change.consume()
            return
        }
        state.scrollBy(-change.positionChange().y / density)
        change.consume()
    }
}

/** Two fingers: closer or further apart zooms around the playhead, together they scrub. */
private suspend fun AwaitPointerEventScope.pinch(state: TrackState, on: TrackTouch) {
    while (true) {
        val event = awaitPointerEvent()
        if (event.changes.none { it.pressed }) {
            event.changes.forEach { it.consume() }
            return
        }
        if (event.changes.count { it.pressed && it.previousPressed } > 1) {
            val before = event.calculateCentroidSize(useCurrent = false)
            val after = event.calculateCentroidSize(useCurrent = true)
            if (before > 0f && after > 0f && before != after) on.zoom(after / before)
            val dx = event.calculateCentroid(true).x - event.calculateCentroid(false).x
            if (dx != 0f) on.seek(state.playheadUs() - state.duration(dx / density))
        }
        event.changes.forEach { it.consume() }
    }
}

/** The held layer goes up and down with the finger. */
private suspend fun AwaitPointerEventScope.followOrder(
    id: PointerId,
    fromY: Float,
    order: RowOrder,
    on: TrackTouch,
) {
    on.carry(order)
    var ended = false
    try {
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: break
            change.consume()
            if (change.changedToUpIgnoreConsumed()) {
                ended = true
                on.put(order, cancelled = false)
                break
            }
            if (!change.pressed) break
            on.carried(order, order.row.top + change.position.y / density - fromY)
        }
    } finally {
        if (!ended) on.put(order, cancelled = true)
    }
}

/**
 * A handle or the grip follows the finger. Near an edge of the view the timeline runs on by
 * itself, so a clip can go further than the screen shows.
 */
private suspend fun AwaitPointerEventScope.followDrag(
    id: PointerId,
    from: Offset,
    drag: TrackDrag,
    state: TrackState,
    on: TrackTouch,
) {
    val row = on.model.rows[drag.clip.row]
    // The finger keeps its distance to what it caught, so nothing jumps.
    val offsetUs = state.time(from.x) - drag.timeUs
    val offsetY = from.y - row.top
    var at = from
    val follow = { on.dragged(drag, state.time(at.x) - offsetUs, at.y - offsetY) }
    drag.top = row.top
    on.grab(drag)
    var ended = false
    try {
        while (true) {
            val run = edgeRun(at.x - state.look.gutter, state.size.width - state.look.gutter)
            val event = if (run == 0f) {
                awaitPointerEvent()
            } else {
                withTimeoutOrNull(FRAME_MS) { awaitPointerEvent() }
            }
            if (event == null) {
                val limit = on.model.project.durationUs
                on.seek((state.playheadUs() + state.duration(run)).coerceIn(0, limit))
                follow()
                continue
            }
            val change = event.changes.firstOrNull { it.id == id } ?: break
            if (change.changedToUp()) {
                change.consume()
                ended = true
                on.dropped(drag, cancelled = false)
                break
            }
            if (!change.pressed) break
            at = change.position / density
            change.consume()
            follow()
        }
    } finally {
        if (!ended) on.dropped(drag, cancelled = true)
    }
}

/** How far the timeline runs in a frame for a finger at [x], in dp: faster closer to the edge. */
private fun edgeRun(x: Float, width: Float): Float = when {
    x < EDGE -> -(EDGE - x) / EDGE * EDGE_SPEED
    x > width - EDGE -> (x - (width - EDGE)) / EDGE * EDGE_SPEED
    else -> 0f
}

private const val MIN_FLING = 60f
private const val FRAME_MS = 16L
private const val EDGE = 40f
private const val EDGE_SPEED = 9f
