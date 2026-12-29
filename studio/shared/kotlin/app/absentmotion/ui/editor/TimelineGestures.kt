package app.absentmotion.ui.editor

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.isForwardPressed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import app.absentmotion.platform.PlatformFeatures
import app.absentmotion.R
import app.absentmotion.platform.SystemClock
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import app.absentmotion.editor.isEditableGroup
import app.absentmotion.editor.EditorPanel
import app.absentmotion.editor.MultiSelect
import app.absentmotion.editor.toggleHidden
import app.absentmotion.editor.toggleLock
import app.absentmotion.editor.clearSelection


internal suspend fun PointerInputScope.sideButtons(view: TimelineView) = awaitPointerEventScope {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        if (event.type == PointerEventType.Press && PlatformFeatures.timelineSideButtons && (event.buttons.isBackPressed || event.buttons.isForwardPressed)) {
            view.slide(event.buttons.isForwardPressed)
            event.changes.forEach { it.consume() }
        }
    }
}

internal fun TimelineView.openMenu(at: Offset) {
    val pressed = hitAt(at)
    val mark = if (pressed == Hit.Ruler) markAt(at) else null
    if (mark != null) markEdit = mark
    else if (pressed is Hit.Lock) openLockMenu(pressed.id, whole = true)
    else if (pressed is Hit.Locked) openLockMenu(pressed.id)
    else {
        val id = clipId(pressed)
        if (id != null) selectDesktop(id, false, false)
        if (pressed is Hit.Key) { state.playing = false; state.stepTo(pressed.frame) }
        menuOnKey = pressed is Hit.Key
        menuId = id
        menuAt = at
    }
}

internal suspend fun PointerInputScope.desktopTimelineGestures(view: TimelineView, focus: androidx.compose.ui.focus.FocusManager) {
    awaitPointerEventScope {
        var down: Offset? = null
        var hit: Hit? = null
        var drag: Drag? = null
        var resizing = false
        var rubbering = false
        var boxing = false
        var moved = false
        var previous = Offset.Zero
        var lastClickId: Long? = null
        var wasSelected = false
        var lastHeaderId: Long? = null
        var lastClickTime = 0L
        var grab: Offset? = null
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull() ?: continue
            val at = change.position
            val modifiers = event.keyboardModifiers
            val command = if (MacOs) modifiers.isMetaPressed else modifiers.isCtrlPressed
            val plain = !command && !modifiers.isShiftPressed
            when (event.type) {
                PointerEventType.Scroll -> {
                    if (change.isConsumed) continue
                    if (drag == null) view.wheel(change.scrollDelta, at, modifiers.isCtrlPressed || modifiers.isMetaPressed, modifiers.isShiftPressed)
                    if (rubbering) view.rubberRefresh()
                    if (down == null) view.hover(at)
                    change.consume()
                    continue
                }
                PointerEventType.Exit -> if (down == null) view.hover(null)
                PointerEventType.Enter, PointerEventType.Move -> if (down == null) view.hover(at)
                else -> Unit
            }
            if (grab != null) {
                if (event.buttons.isTertiaryPressed) {
                    val last = grab
                    view.pan(last.x - at.x)
                    view.grabScroll(at.y - last.y)
                    grab = at
                } else grab = null
                change.consume()
                continue
            }
            if (event.type == PointerEventType.Press && event.buttons.isTertiaryPressed && down == null) {
                view.stopMotion()
                app.absentmotion.platform.dragPastEdgeNow()
                grab = at
                change.consume()
                continue
            }
            if (event.type == PointerEventType.Press && down == null && app.absentmotion.platform.textFieldFocused()) focus.clearFocus()
            if (event.type == PointerEventType.Press && (event.buttons.isSecondaryPressed || MacOs && modifiers.isCtrlPressed) && down == null && !view.state.lookOnly) {
                view.openMenu(at)
                change.consume()
                continue
            }
            val primary = event.buttons.isPrimaryPressed || change.type == PointerType.Touch || change.type == PointerType.Stylus
            val lock = if (event.type == PointerEventType.Press && primary && down == null && !view.state.lookOnly && !view.isCovered(at)) view.hitAt(at) as? Hit.Lock else null
            if (lock != null) {
                change.consume()
                val held = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { while (awaitPointerEvent().changes.onEach { it.consume() }.any { it.pressed }) {} } == null
                if (held) view.openLockMenu(lock.id, whole = true) else view.toggleLock(lock.id)
                continue
            }
            if (event.type == PointerEventType.Press && primary && down == null && !view.isCovered(at)) {
                view.stopMotion()
                down = at
                previous = at
                hit = view.hitAt(at).takeIf { !view.state.lookOnly || it == Hit.Ruler }
                moved = false
                resizing = view.nearHeaderEdge(at.x)
                view.resizingHeader = resizing
                rubbering = false
                boxing = !plain && (hit is Hit.Bar || hit is Hit.Header)
                val keep = if (command) MultiSelect.ids + listOfNotNull(view.state.selectedId) else emptySet()
                view.desktopCancel = false
                view.desktopDragging = true
                val pressedId = (hit as? Hit.Bar)?.id ?: (hit as? Hit.Header)?.id
                wasSelected = plain && !MultiSelect.active && pressedId != null && pressedId == view.state.selectedId
                if (!view.state.lookOnly && view.beginPan(at)) drag = Drag.Pan
                else if (!resizing) when (val h = hit) {
                    is Hit.Eye -> view.toggleHidden(h.id)
                    is Hit.Track -> view.pickTrack(h.row, add = !plain)
                    is Hit.Locked -> view.state.hint(R.string.layer_locked_hint)
                    is Hit.Grip -> { view.selectDesktop(h.id, false, false); drag = view.beginDrag(h, Offset.Zero) }
                    is Hit.Key -> {
                        val scope = if (h.id == view.state.selectedId) view.state.keyScope else null
                        view.selectDesktop(h.id, false, false)
                        view.grabKey(h, scope)
                        drag = Drag.Key
                    }
                    is Hit.Bar -> {
                        if (plain) { view.selectDesktop(h.id, false, false); if (view.lift(h.id, at, 4.dp.toPx(), true)) drag = Drag.Lift }
                        else view.selectDesktop(h.id, command, modifiers.isShiftPressed)
                    }
                    is Hit.Header -> {
                        view.selectDesktop(h.id, command, modifiers.isShiftPressed)
                        if (plain && view.lift(h.id, at, 4.dp.toPx(), false)) drag = Drag.Lift
                    }
                    Hit.Ruler -> { view.state.transitionButtonDismissed = false; view.seek(at.x) }
                    Hit.Empty, is Hit.Row -> view.rubberStart(at, keep)
                    else -> Unit
                }
                if (boxing) view.rubberStart(at, keep)
                view.cancelAction = { view.endDrag(drag, Velocity.Zero, false); view.rubberEnd(); drag = null }
                change.consume()
                continue
            }
            val start = down ?: continue
            if (view.desktopCancel) {
                if (!change.pressed) { down = null; hit = null; view.desktopCancel = false; view.resizingHeader = false }
                change.consume()
                continue
            }
            if (change.pressed) {
                if ((at - start).getDistance() > 2f) moved = true
                view.snapDisabled = modifiers.isAltPressed
                when {
                    resizing -> view.resizeHeader(at.x)
                    drag == Drag.Lift -> view.liftDrag(at, true)
                    drag != null -> drag?.let { view.dragBy(it, at - previous, at) }
                    hit == Hit.Ruler || hit == Hit.Readout && moved -> view.seekDrag(at)
                    moved && (hit == Hit.Empty || hit is Hit.Row || boxing) -> {
                        rubbering = true
                        view.rubberTo(at)
                    }
                }
                previous = at
                change.consume()
            } else {
                if (!moved && !resizing && !rubbering) when (val h = hit) {
                    is Hit.Bar -> {
                        if (plain && MultiSelect.active) { MultiSelect.clear(); view.state.selectedId = h.id; view.state.panel = EditorPanel.Tools }
                        if (plain && lastClickId == h.id && change.uptimeMillis - lastClickTime <= viewConfiguration.doubleTapTimeoutMillis) {
                            val layer = view.state.scene.layer(h.id)
                            if (layer?.isEditableGroup == true) view.state.enterGroup(h.id)
                            else {
                                view.state.selectedId = h.id
                                MultiSelect.clear()
                                view.state.panel = if (layer?.kind == "text") EditorPanel.EditText else EditorPanel.Tools
                            }
                            lastClickId = null
                        } else {
                            if (wasSelected) view.state.clearSelection()
                            lastClickId = h.id; lastHeaderId = null; lastClickTime = change.uptimeMillis
                        }
                    }
                    is Hit.Header -> {
                        if (plain && MultiSelect.active) { MultiSelect.clear(); view.state.selectedId = h.id; view.state.panel = EditorPanel.Tools }
                        if (lastHeaderId == h.id && change.uptimeMillis - lastClickTime <= viewConfiguration.doubleTapTimeoutMillis) {
                            if (plain && view.state.scene.layer(h.id)?.isEditableGroup == true) view.state.enterGroup(h.id)
                            lastHeaderId = null
                        } else {
                            if (wasSelected) view.state.clearSelection()
                            lastHeaderId = h.id; lastClickId = null; lastClickTime = change.uptimeMillis
                        }
                    }
                    Hit.Readout -> view.tap(h)
                    Hit.Empty, is Hit.Row -> view.state.clearSelection()
                    else -> Unit
                }
                view.endDrag(drag, Velocity.Zero, true)
                view.rubberEnd()
                rubbering = false
                view.desktopDragging = false
                view.resizingHeader = false
                view.cancelAction = null
                view.snapDisabled = false
                down = null
                hit = null
                drag = null
                change.consume()
            }
        }
    }
}

internal suspend fun PointerInputScope.timelineGestures(view: TimelineView, onLongPress: () -> Unit) = awaitEachGesture {
    val down = awaitFirstDown()
    view.stopMotion()
    if (view.isCovered(down.position)) return@awaitEachGesture
    val hit = view.hitAt(down.position)
    val tracker = VelocityTracker().apply { addPointerInputChange(down) }
    var drag: Drag? = null
    var lifted = false
    var held = false
    var last: PointerInputChange? = null
    var finger = down.position
    var second: PointerId? = null
    val dismissing = view.dismissZone(down.position)
    val mark = if (hit == Hit.Ruler && !view.state.lookOnly) view.markAt(down.position) else null
    val holdable = !view.state.lookOnly && !dismissing &&
        (mark != null || hit is Hit.Eye || hit is Hit.Lock || hit is Hit.Locked || hit is Hit.Header || hit is Hit.Track || hit is Hit.Row || hit is Hit.Key || hit is Hit.Bar)
    val deadline = down.uptimeMillis + viewConfiguration.longPressTimeoutMillis
    try {
        while (true) {
            val event = if (holdable && drag == null && !held) {
                withTimeoutOrNull((deadline - SystemClock.uptimeMillis()).coerceAtLeast(1)) { awaitPointerEvent() }
            } else awaitPointerEvent()
            if (event == null) {
                when {
                    hit is Hit.Key -> {
                        view.grabKey(hit)
                        drag = Drag.Key
                    }
                    hit is Hit.Locked -> {
                        view.openLockMenu(hit.id)
                        held = true
                    }
                    mark != null -> held = true
                    hit is Hit.Row && view.lift(hit.id, finger, viewConfiguration.touchSlop, moves = false) -> drag = Drag.Lift
                    hit is Hit.Bar && view.lift(hit.id, finger, viewConfiguration.touchSlop, moves = true) -> drag = Drag.Lift
                    view.longPress(hit, finger.y, viewConfiguration.touchSlop) -> drag = Drag.Select
                    else -> held = true
                }
                onLongPress()
                continue
            }
            val fingers = event.changes.count { it.pressed }
            val first = event.changes.firstOrNull { it.id == down.id }
            last = first
            if (first != null) {
                tracker.addPointerInputChange(first)
                finger = first.position
            }
            when {
                fingers == 0 -> break
                drag == Drag.Lift || drag == Drag.Select -> {
                    if (first == null || !first.pressed) break
                    for (change in event.changes) {
                        if (change.id == down.id) continue
                        if (second == null && change.changedToDown() && change.position.y >= view.rulerH) second = change.id
                        if (change.id != second) continue
                        if (change.pressed) view.liftScroll(change.position.y - change.previousPosition.y) else second = null
                    }
                    if (drag == Drag.Lift) view.liftDrag(first.position, pushing = second == null)
                    else view.selectDrag(first.position.y, pushing = second == null)
                    event.changes.forEach { it.consume() }
                }
                fingers > 1 && drag == Drag.Key -> {
                    view.endDrag(Drag.Key, Velocity.Zero, lifted = false)
                    drag = Drag.Spent
                }
                fingers > 1 && drag?.edit != true -> {
                    drag = Drag.Pinch
                    view.zoomBy(event.calculateZoom())
                    event.changes.forEach { it.consume() }
                }
                drag == Drag.Pinch || drag == Drag.Spent -> drag = Drag.Spent
                first == null || !first.pressed -> break
                drag == null -> {
                    val moved = first.position - down.position
                    if (moved.getDistance() > viewConfiguration.touchSlop) {
                        drag = view.beginDrag(hit, moved, down.position)
                        first.consume()
                    }
                }
                else -> {
                    view.dragBy(drag, first.position - first.previousPosition, first.position)
                    first.consume()
                }
            }
        }
        lifted = TimelineMath.released(last)
    } finally {
        if (lifted && held && drag == null && mark != null) view.markEdit = mark
        if (lifted && (drag == null && !held || drag == Drag.Lift && hit is Hit.Bar && !view.liftMoved)) {
            if (dismissing) view.dismissAddMenu()
            else if (drag == Drag.Lift && hit is Hit.Bar && view.cosmosMode && view.cosmosSide == app.absentmotion.ui.theme.CosmosSide.Edit && view.onClipHold != null) {
                val rootAt = view.coordinates?.localToRoot(finger) ?: finger
                view.onClipHold?.invoke(hit.id, rootAt)
            } else if (drag == Drag.Lift && hit is Hit.Bar && view.tracks != null && !MultiSelect.active && view.state.sourcePick == null) view.holdPick(hit.id)
            else view.tap(hit)
        }
        view.endDrag(drag, if (lifted) tracker.calculateVelocity() else Velocity.Zero, lifted)
    }
}

