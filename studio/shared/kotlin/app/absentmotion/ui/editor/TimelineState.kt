package app.absentmotion.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import app.absentmotion.model.Scene
import app.absentmotion.model.XmlNode
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.tween
import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.semantics.selected
import app.absentmotion.R
import app.absentmotion.platform.SystemClock
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import app.absentmotion.editor.MultiSelect
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.PreviewCache
import app.absentmotion.editor.toggleBookmark
import app.absentmotion.editor.toggleHidden
import app.absentmotion.editor.toggleLock
import app.absentmotion.editor.setLock
import app.absentmotion.editor.deselectLayer
import app.absentmotion.editor.clearSelection
import app.absentmotion.editor.switchLayer
import app.absentmotion.model.TimelineTracks
import app.absentmotion.model.tracksTimeline
import app.absentmotion.i18n.AppText
import app.absentmotion.model.Layer
import app.absentmotion.ai.withClip
import app.absentmotion.model.KeyScope
import app.absentmotion.model.withKeyframesMoved
import app.absentmotion.ui.theme.Motion
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import app.absentmotion.editor.jumpAlong


internal class TimelineView(val state: EditorState, density: Density, private val scope: CoroutineScope) {
    var wide = false
    var rail = false
    var cosmosMode by mutableStateOf(false)
    var cosmosSide by mutableStateOf(app.absentmotion.ui.theme.CosmosSide.Edit)
    var cosmosPanelOpen by mutableStateOf(false)
    var onLayerNameTap: ((Long, Offset) -> Unit)? = null
    var onClipHold: ((Long, Offset) -> Unit)? = null
    var cosmosStaticPictures: Map<Long, StripPicture> = emptyMap()
    val rowLabelBounds = HashMap<Long, Rect>()
    var mainLiftList: List<Layer> = emptyList()
    var mainLiftIds: Set<Long> = emptySet()
    var mainLiftFromIdx: Int = -1
    var mainLiftTargetIdx by mutableIntStateOf(-1)
    var mainLiftDx by mutableFloatStateOf(0f)
    var mainLiftOffsets by mutableStateOf<Map<Long, Float>>(emptyMap())
    private var trimIsMain = false
    private var trimMainIds: Set<Long> = emptySet()
    private var trimMediaMs = Int.MAX_VALUE
    val scale = density.density
    private val Dp.px get() = value * scale
    private val decay = splineBasedDecay<Float>(density)

    val rulerH: Float get() = if (cosmosMode) CosmosRulerHeight.px else RulerHeight.px
    val rowH: Float get() = TrackHeight.px
    var coordinates: LayoutCoordinates? = null
    var headerDp by mutableFloatStateOf(180f)
    val headerWidth: Float get() = if (cosmosMode) 0f else if (false) headerDp * scale else HeaderWidth.px
    private var viewStartMs by mutableFloatStateOf(0f)
    var desktopCancel by mutableStateOf(false)
    var rubber by mutableStateOf<Rect?>(null)
    var resizingHeader by mutableStateOf(false)
    var hoveredId by mutableStateOf<Long?>(null)
    var resizeHover by mutableStateOf(false)
    var handHover by mutableStateOf(false)
    var hoveredKey by mutableStateOf<Pair<Long, Int>?>(null)
    var menuAt by mutableStateOf<Offset?>(null)
    var menuId by mutableStateOf<Long?>(null)
    var menuOnKey by mutableStateOf(false)
    var renameId by mutableStateOf<Long?>(null)
    var markEdit by mutableStateOf<Int?>(null)
    var lockMenu by mutableStateOf<Pair<Set<Long>, Offset>?>(null)
    var snapDisabled = false
    private var lockHint: Int? = null

    var size by mutableStateOf(IntSize.Zero)
        private set
    private var initialFit = false
    fun resizeViewport(value: IntSize) {
        size = value
        if (false && value.width > headerWidth && value.height > 0) {
            if (!initialFit) { initialFit = true; fit() } else refit()
        }
    }

    val dpPerSecond: Float get() = state.timelineZoom
    private var scrollPx by mutableFloatStateOf(0f)

    private var scrubMs by mutableStateOf<Float?>(null)
    private var scrubRawMs: Float? = null
    private var scrubFrame = 0
    private var motion: Job? = null

    private var dragId = 0L
    private var edgeMs = 0f
    private var trimBase: Layer? = null
    private var trimScene: Scene? = null
    private var trimGroup: List<Layer> = emptyList()
    var limits by mutableStateOf<Map<Long, Boolean>>(emptyMap())
        private set
    var onTick: () -> Unit = {}
    var snapAt by mutableStateOf<Int?>(null)
        private set
    private var snapTargets = emptySet<Int>()
    private var snapCacheNode: XmlNode? = null
    private var snapCacheSkip: Set<Long> = emptySet()
    private var snapCacheFrame = -1
    private var snapCacheResult: Set<Int> = emptySet()

    fun sceneSnapTargets(scene: Scene, skip: Set<Long>, playhead: Int): Set<Int> {
        if (snapCacheNode === scene.node && snapCacheFrame == playhead && snapCacheSkip == skip) return snapCacheResult
        val next = TimelineMath.snapTargets(scene, skip, playhead)
        snapCacheNode = scene.node
        snapCacheSkip = skip
        snapCacheFrame = playhead
        snapCacheResult = next
        return next
    }

    private class Slide(val from: Float, val at: Long)

    private var selectAnchor: Long? = null
    private var selectBase = emptySet<Long>()
    private var selectAdd = true
    private var selectStart = 0f
    private var selectFinger = 0f
    private var selectSlop = 0f
    private var selectPush = true
    private var selectArmed = false
    private var selectRows = 1

    var liftId by mutableStateOf<Long?>(null)
        private set
    var timingId by mutableStateOf<Long?>(null)
        private set
    var timingBase: Layer? = null
        private set
    private var liftTop by mutableFloatStateOf(0f)
    private var frameMs by mutableLongStateOf(0L)
    private var liftJob: Job? = null
    private var liftAt = 0L
    private var liftGrab = 0f
    private var liftFinger = 0f
    private var liftStart = 0f
    private var liftSlop = 0f
    private var liftArmed = false
    private var liftPush = true
    private var dropping = false
    private var dropAt = 0L
    private var dropFrom = 0f
    private val slides = HashMap<Long, Slide>()

    var keyId by mutableStateOf<Long?>(null)
        private set
    var keyFrame by mutableIntStateOf(0)
        private set
    private var keyFrom = 0
    private var keyMs = 0f
    private var keyLayer: Layer? = null
    private var keyScope: KeyScope? = null

    var moveId by mutableStateOf<Long?>(null)
        private set
    var moveSlide by mutableFloatStateOf(0f)
        private set
    private var moveLayer: Layer? = null
    private var moveGroup: List<Layer> = emptyList()
    private var moveGroupIds: Set<Long> = emptySet()
    private var moveBase: Scene? = null
    private var moveDx = 0f
    private var moveArmed = false
    private var liftMoves = false
    private var liftStartX = 0f

    val liftMoved: Boolean get() = liftArmed || moveArmed

    private val layersState = derivedStateOf(referentialEqualityPolicy()) { state.scene.layers }

    val layers: List<Layer> get() = layersState.value
    val fps: Int get() = state.scene.fps.coerceAtLeast(1)

    private var heldTracks by mutableStateOf<TimelineTracks?>(null)
    private val tracksState = derivedStateOf(referentialEqualityPolicy()) {
        val useTracks = if (cosmosMode) cosmosSide == app.absentmotion.ui.theme.CosmosSide.Edit else state.project.tracksTimeline
        if (useTracks) heldTracks?.refreshed(state.scene) ?: TimelineTracks.pack(state.scene) else null
    }

    val tracks: TimelineTracks? get() = tracksState.value
    val rowCount: Int get() = tracks?.rows?.size ?: layers.size
    private var liftRow by mutableIntStateOf(0)
    val liftTarget: Int? get() = liftRow.takeIf { heldTracks != null && it < rowCount }
    val liftedIds: Set<Long> get() = liftId?.let { moveGroupIds + it }.orEmpty()

    fun layersAt(row: Int): List<Layer> = tracks.let { if (it == null) listOfNotNull(layerAt(row)) else it.rows.getOrNull(row)?.layers.orEmpty() }

    fun chosen(id: Long): Boolean = id == state.selectedId || id in MultiSelect.ids

    fun trackChosen(row: Int): Boolean = layersAt(row).all { chosen(it.id) }

    fun trackName(row: Int): String = tracks?.let { AppText.get(if (row < it.pictures) R.string.timeline_track else R.string.timeline_track_audio, it.number(row).toString()) }.orEmpty()

    fun clipRect(row: Int, layer: Layer): Rect = timeScale().let { Rect(it.x(layer.startTime.toFloat()), rowTop(row), it.x(layer.endTime + 1f), rowTop(row) + rowH) }

    inline fun eachClip(row: Int, least: Dp = 0.dp, time: TimeScale = timeScale(), width: Float = size.width.toFloat(), use: (Layer) -> Unit) {
        val track = tracks?.rows?.getOrNull(row) ?: return
        val first = time.time(-GripZone.value * scale)
        val last = time.time(width + GripZone.value * scale)
        for (i in track.layers.indices) {
            val end = track.to[i] + 1f
            if (end >= first && track.from[i] <= last && (end - track.from[i]) * time.pxPerMs >= least.value * scale) use(track.layers[i])
        }
    }

    private fun freeIds(rows: IntRange): Set<Long> = rows.flatMap { layersAt(it) }.filterNot { it.locked }.map { it.id }.toSet()

    fun pickTrack(row: Int, add: Boolean = MultiSelect.active) {
        val ids = freeIds(row..row)
        if (ids.isEmpty()) return state.hint(R.string.layer_locked_hint)
        if (!add) MultiSelect.clear()
        if (!add && ids.size == 1) return select(ids.single(), toggle = true)
        val before = MultiSelect.ids + listOfNotNull(state.selectedId)
        state.deselectLayer()
        MultiSelect.ids = if (add && before.containsAll(ids)) before - ids else if (add) before + ids else ids
        MultiSelect.active = !false || MultiSelect.ids.isNotEmpty()
    }

    fun holdPick(id: Long) {
        state.deselectLayer()
        MultiSelect.ids = setOf(id)
        MultiSelect.active = true
    }

    private fun rowIds(id: Long): Set<Long> = if (tracks == null) setOf(id) else layersAt(rowOf(id) ?: -1).map { it.id }.toSet()

    fun toggleHidden(id: Long) {
        if (tracks == null) return state.toggleHidden(id)
        val ids = rowIds(id)
        val hide = ids.any { state.scene.layer(it)?.hidden == false }
        state.edit { it.updateAll(ids) { layer -> layer.withHidden(hide) } }
    }

    fun toggleLock(id: Long) {
        if (tracks == null) return state.toggleLock(id)
        val ids = rowIds(id)
        setLock(ids, if (ids.any { state.scene.layer(it)?.node?.get("lock") == null }) "all" else null)
    }

    fun setLock(ids: Set<Long>, lock: String?) = state.edit { it.updateAll(ids) { layer -> layer.withLock(lock) } }

    private fun landTracks(commit: Boolean, drag: Drag?) {
        val held = heldTracks ?: return
        val lift = drag == Drag.Lift
        if (lift && mainLiftList.isNotEmpty()) {
            val id = liftId ?: 0L
            val fromIdx = mainLiftFromIdx
            val targetIdx = mainLiftTargetIdx
            val ids = mainLiftIds
            val moved = moveArmed
            mainLiftList = emptyList()
            mainLiftIds = emptySet()
            mainLiftFromIdx = -1
            mainLiftTargetIdx = -1
            mainLiftDx = 0f
            mainLiftOffsets = emptyMap()
            heldTracks = null
            if (commit && moved && targetIdx >= 0 && targetIdx != fromIdx) {
                state.edit(MOVE_EDIT) { app.absentmotion.editor.MainTrack.move(it, id, targetIdx, mainIds = ids) }
            }
            return
        }
        if (!lift && trimIsMain) {
            trimIsMain = false
            trimMainIds = emptySet()
            trimMediaMs = Int.MAX_VALUE
            heldTracks = null
            return
        }
        val id = if (lift) liftId ?: 0L else dragId
        val from = held.rowOf(id) ?: 0
        val carried = (liftTop - rowTop(from)) / rowH
        heldTracks = null
        if (!commit) return
        val shift = if (lift) liftRow - from else 0
        if (shift == 0 && state.scene == (if (lift) moveBase else trimScene)) return
        val group = if (lift) moveGroupIds else trimGroup.map { it.id }.toSet()
        state.edit(if (lift) MOVE_EDIT else if (drag == Drag.TrimStart) "trim-start" else "trim-end") { held.landed(it, group + id, shift) }
        val now = SystemClock.uptimeMillis()
        if (lift) for (layer in layers) {
            val gap = (held.rowOf(layer.id) ?: continue) - (rowOf(layer.id) ?: continue) + if (layer.id in group) carried else 0f
            if (gap != 0f && layer.id != id) slides[layer.id] = Slide(gap, now)
        }
    }

    private val nowMs: Float
        get() = scrubMs?.takeIf { state.playheadFrame == scrubFrame } ?: TimelineMath.frameTimeMs(state.playheadFrame, fps)

    fun timeScale(): TimeScale {
        val pxPerMs = dpPerSecond * scale / 1000f
        val origin = if (false) headerWidth + (nowMs - viewStartMs) * pxPerMs else (size.width - PlayheadWidth.px) / 2f
        return TimeScale(nowMs, origin, pxPerMs)
    }

    private val glideState = derivedStateOf {
        if (!state.playing && scrubMs == null || state.sourcePick != null || size.width == 0 || liftId != null || moveId != null || keyId != null || heldTracks != null) null
        else if (false) TimeScale(viewStartMs, headerWidth, dpPerSecond * scale / 1000f)
        else TimelineMath.glidePage(timeScale(), size.width)
    }
    private val glideSecond = derivedStateOf { (nowMs / 1000).toInt() }
    private var glideAt = 0L

    fun glidePage(now: Long = SystemClock.uptimeMillis()): TimeScale? {
        val page = glideState.value ?: return null
        val steady = now - glideAt > GLIDE_REST_MS
        glideAt = now
        if (!steady) glideSecond.value
        return page.takeIf { steady }
    }

    private fun dropRow(point: Offset): Int? {
        val local = coordinates?.takeIf { it.isAttached }?.windowToLocal(point) ?: return null
        if (local.x < 0f || local.x >= size.width || local.y < rulerH || local.y >= size.height) return null
        return rowAt(local.y).coerceIn(0, rowCount)
    }

    fun slotAtWindow(point: Offset): Int? = dropRow(point)?.let { tracks?.slotAbove(state.scene, it) ?: (layers.size - it) }

    fun dropLineAt(point: Offset): Float? = dropRow(point)?.let { rulerH + it * rowH - scroll }

    fun frameAtWindow(point: Offset): Int? {
        val local = coordinates?.takeIf { it.isAttached }?.windowToLocal(point) ?: return null
        if (local.x < headerWidth || local.x >= size.width || local.y < rulerH || local.y >= rowsBottom) return null
        return TimelineMath.nearestFrame(timeScale().time(local.x), fps).coerceAtLeast(0)
    }

    private val maxZoom: Float get() = fps * 40f

    private val fitZoom: Float
        get() = ((size.width - headerWidth).coerceAtLeast(1f) / scale * 1000f / TimelineMath.frameTimeMs(state.scene.lastFrame + 1, fps).coerceAtLeast(1f)).coerceAtMost(maxZoom)

    private val minZoom: Float get() = min(fitZoom / 2f, (size.width - headerWidth).coerceAtLeast(1f) / scale * 1000f / FAR_OUT_MS)

    private val endState = derivedStateOf {
        max(TimelineMath.frameTimeMs(state.scene.lastFrame + 1, fps), (layers.maxOfOrNull { it.endTime + 1 } ?: 0).toFloat())
    }
    private val endMs: Float get() = endState.value

    private var barRevision = Long.MIN_VALUE
    private var barNode: Any? = null
    private var barProject: String? = null
    private var barMedia = -1L
    private var barDivisor = -1
    private var barEmoji = ""
    private var barBlur = false
    private var barProxies = false
    private var barGroup = 0
    private var barRuns: List<IntRange> = emptyList()
    fun cacheRuns(): List<IntRange> {
        val revision = PreviewCache.revision
        val node = state.scene.node
        val project = state.projectId
        val media = state.engine.mediaRevision.value
        val divisor = state.settings.previewQuality.divisor
        val emoji = state.settings.emojiCacheKey
        val blur = state.settings.fullMotionBlur
        val proxies = state.settings.useProxies
        val group = state.groupPath.hashCode()
        if (revision == barRevision && node === barNode && project == barProject && media == barMedia &&
            divisor == barDivisor && emoji == barEmoji && blur == barBlur && proxies == barProxies && group == barGroup) return barRuns
        barRuns = PreviewCache.runsFor(state)
        barRevision = revision
        barNode = node
        barProject = project
        barMedia = media
        barDivisor = divisor
        barEmoji = emoji
        barBlur = blur
        barProxies = proxies
        barGroup = group
        return barRuns
    }

    private val visibleMs: Float get() = (size.width - headerWidth).coerceAtLeast(0f) / timeScale().pxPerMs

    private var followFit = true

    val rowsEnd: Float get() = rowsBottom
    val maxScroll: Float get() = TimelineMath.maxScroll(rowCount, rowH, rulerH, rowsBottom)
    private val panMax: Float get() = (endMs - visibleMs / 2f).coerceAtLeast(0f)
    val panSpan: Float get() = (visibleMs / (panMax + visibleMs).coerceAtLeast(1f)).coerceIn(0f, 1f)
    val panFraction: Float get() = if (panMax > 0f) viewStartMs / panMax else 0f

    private fun setViewStart(value: Float) {
        viewStartMs = value.coerceIn(0f, panMax)
    }

    fun refit() {
        if (followFit && size.width > headerWidth) fit()
    }

    fun pagePlayback() {
        if (size.width <= headerWidth || !state.settings.timelineAutoScroll) return
        val x = timeScale().originX
        if (x >= size.width || x < headerWidth) setViewStart(nowMs)
    }

    fun revealRow() {
        val row = state.selectedId?.let { rowOf(it) } ?: return
        if (desktopDragging) return
        val top = rowTop(row)
        val bottom = top + rowH
        if (top < rulerH) scrollPx = scroll - (rulerH - top) else if (bottom > rowsBottom) scrollPx = scroll + (bottom - rowsBottom)
    }

    fun revealPlayhead() {
        if (size.width <= headerWidth || desktopDragging || !state.settings.timelineAutoScroll) return
        val x = timeScale().originX
        if (x > size.width || x < headerWidth) setViewStart(nowMs - visibleMs * 0.1f)
    }

    fun pan(dx: Float) {
        setViewStart(viewStartMs + dx / timeScale().pxPerMs)
    }

    val slider: (Boolean) -> Unit = { slide(it) }

    fun slide(later: Boolean) {
        if (false) return setViewStart(TimelineMath.slid(viewStartMs, visibleMs, panMax, later))
        startWheelScrub()
        state.playing = false
        dragBy(Drag.Scrub, Offset(size.width / (if (later) -4f else 4f), 0f), Offset.Zero)
        finishWheelScrub()
    }

    private var panGrab = 0f

    private fun panBar(): FloatArray? {
        if (panSpan >= 0.995f || size.width <= headerWidth) return null
        val thick = 4.dp.px
        val gap = 2.dp.px
        val track = size.width - headerWidth - 2 * gap - thick
        val thumb = max(24.dp.px, track * panSpan)
        val left = headerWidth + gap + (track - thumb) * panFraction
        return floatArrayOf(left, thumb, track, headerWidth + gap)
    }

    fun overPan(at: Offset): Boolean {
        val bar = panBar() ?: return false
        return at.y >= size.height - 4.dp.px - 2.dp.px - 10.dp.px && at.y <= size.height && at.x >= bar[3] && at.x <= bar[3] + bar[2] + 4.dp.px
    }

    fun beginPan(at: Offset): Boolean {
        if (!overPan(at)) return false
        val bar = panBar() ?: return false
        panGrab = if (at.x in bar[0]..bar[0] + bar[1]) at.x - bar[0] else bar[1] / 2f
        panTo(at.x)
        return true
    }

    fun panTo(x: Float) {
        val bar = panBar() ?: return
        setViewStart(TimelineMath.panFraction(x, bar[3], bar[2], bar[1], panGrab) * panMax)
    }

    fun endPan() {
        panGrab = 0f
    }

    fun seek(x: Float) {
        state.playing = false
        state.stepTo(TimelineMath.nearestFrame(timeScale().time(x.coerceIn(headerWidth, size.width.toFloat().coerceAtLeast(headerWidth))), fps).coerceIn(0, state.scene.lastFrame + 1))
        scrubMs = null
        scrubRawMs = null
    }

    fun seekDrag(at: Offset) {
        seek(at.x)
        autoEdge(at, Drag.Scrub)
    }

    fun fit() {
        state.timelineZoom = fitZoom
        followFit = true
        viewStartMs = 0f
    }

    fun wheel(delta: Offset, at: Offset, zoom: Boolean, sideways: Boolean) {
        stopMotion()
        when {
            zoom -> zoomBy(1.12f.pow(-delta.y), at.x)
            sideways || abs(delta.x) > abs(delta.y) -> pan((if (delta.x != 0f) delta.x else delta.y) * 48.dp.px)
            else -> scrollBy(-delta.y * 32.dp.px)
        }
    }

    fun hover(at: Offset?) {
        val hit = at?.let { hitAt(it) }
        hoveredId = hit?.let { clipId(it) }
        resizeHover = hit is Hit.Grip || at != null && nearHeaderEdge(at.x)
        handHover = hit is Hit.Eye || hit is Hit.Lock || hit is Hit.Locked || hit is Hit.Header || hit is Hit.Track || hit is Hit.Bar || hit is Hit.Key || hit == Hit.Readout || hit == Hit.Ruler || at != null && overPan(at)
        hoveredKey = (hit as? Hit.Key)?.let { it.id to it.frame }
    }

    fun clipId(hit: Hit): Long? = when (hit) {
        is Hit.Bar -> hit.id
        is Hit.Grip -> hit.id
        is Hit.Key -> hit.id
        is Hit.Header -> hit.id
        else -> null
    }

    fun cancelDesktopDrag(): Boolean {
        if (!desktopDragging) return false
        desktopCancel = true
        snapDisabled = false
        cancelAction?.invoke()
        cancelAction = null
        desktopDragging = false
        return true
    }

    var cancelAction: (() -> Unit)? = null
    var desktopDragging by mutableStateOf(false)
    private var desktopAnchor: Long? = null
    fun selectDesktop(id: Long, toggle: Boolean, range: Boolean) {
        val anchor = state.selectedId ?: desktopAnchor?.takeIf { it in MultiSelect.ids } ?: MultiSelect.ids.firstOrNull()
        val a = if (range) anchor?.let { rowOf(it) } else null
        if (a == null) desktopAnchor = id
        if (a != null) {
            val b = rowOf(id) ?: return
            val ends = listOfNotNull(state.scene.layer(id), anchor?.let { state.scene.layer(it) }).takeIf { tracks != null }
            MultiSelect.ids = (min(a, b)..max(a, b)).flatMap { layersAt(it) }.filter { layer ->
                !layer.locked && (ends == null || layer.startTime <= ends.maxOf { it.endTime } && layer.endTime >= ends.minOf { it.startTime })
            }.map { it.id }.toSet()
            MultiSelect.active = true
            state.deselectLayer()
        } else if (toggle) {
            val chosen = MultiSelect.ids + listOfNotNull(state.selectedId)
            MultiSelect.ids = if (id in chosen) chosen - id else chosen + id
            MultiSelect.active = MultiSelect.ids.isNotEmpty()
            state.deselectLayer()
        } else if (range || !(MultiSelect.active && id in MultiSelect.ids)) {
            MultiSelect.clear()
            state.switchLayer(id)
        }
    }

    private var rubberTime = 0f
    private var rubberY = 0f
    private var rubberAt: Offset? = null
    private var rubberJob: Job? = null
    private var rubberKeep = emptySet<Long>()

    fun rubberStart(at: Offset, keep: Set<Long> = emptySet()) {
        rubberTime = timeScale().time(max(at.x, headerWidth))
        rubberY = at.y + scroll
        rubberKeep = keep
    }

    fun rubberTo(at: Offset) {
        rubberAt = at
        rubberRefresh()
        if (rubberJob?.isActive != true) rubberJob = scope.launch { rubberLoop() }
    }

    fun rubberEnd() {
        rubberAt = null
        rubber = null
    }

    fun rubberRefresh() {
        val at = rubberAt ?: return
        val time = timeScale()
        val x = at.x.coerceIn(headerWidth, size.width.toFloat().coerceAtLeast(headerWidth))
        val y = at.y.coerceIn(rulerH, rowsBottom.coerceAtLeast(rulerH))
        val startX = time.x(rubberTime)
        val startY = rubberY - scroll
        val rect = Rect(min(startX, x), min(startY, y), max(startX, x), max(startY, y))
        rubberSelect(rect)
        rubber = rect.intersect(Rect(headerWidth, rulerH, size.width.toFloat(), rowsBottom))
    }

    private suspend fun rubberLoop() {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val step = min((now - last) / 1e9f, 0.05f)
            last = now
            val at = rubberAt ?: break
            val zone = 32.dp.px
            val down = when {
                at.y > rowsBottom - zone -> (at.y - (rowsBottom - zone)) / zone
                at.y < rulerH + zone -> -(rulerH + zone - at.y) / zone
                else -> 0f
            }.coerceIn(-1.5f, 1.5f)
            val right = when {
                at.x > size.width - zone -> (at.x - (size.width - zone)) / zone
                at.x < headerWidth + zone -> -(headerWidth + zone - at.x) / zone
                else -> 0f
            }.coerceIn(-1.5f, 1.5f)
            if (down == 0f && right == 0f) break
            if (down != 0f) scrollBy(-down * 600.dp.px * step)
            if (right != 0f) pan(right * 700.dp.px * step)
            rubberRefresh()
        }
    }

    fun rubberSelect(rect: Rect) {
        val time = timeScale()
        val ids = (0 until rowCount).flatMap { row ->
            val top = rowTop(row)
            layersAt(row).filter { layer ->
                Rect(time.x(layer.startTime.toFloat()), top, time.x(layer.endTime + 1f), top + rowH).overlaps(rect) && !layer.locked
            }.map { it.id }
        }.toSet() + rubberKeep
        state.deselectLayer()
        MultiSelect.ids = ids
        MultiSelect.active = ids.isNotEmpty()
    }

    fun resizeHeader(x: Float) { headerDp = (x / scale).coerceIn(120f, 320f); refit() }
    fun nearHeaderEdge(x: Float) = x <= headerWidth && x >= headerWidth - 5.dp.px

    private val covered: Boolean get() = if (cosmosMode) cosmosPanelOpen else (!wide && !false && state.selectedId != null)

    private val multiBar: Float get() = when {
        false || rail -> 0f
        state.sourcePick != null -> SourcePickBarHeight.px
        MultiSelect.active -> MultiBarHeight.px
        else -> 0f
    }

    private val panelTop: Float get() = size.height - PanelHeight.px

    private val rowsBottom: Float
        get() = TimelineMath.rowsBottom(size.height.toFloat(), if (covered) panelTop else null, multiBar)

    fun rowBarHeight(row: Int): Float {
        if (!cosmosMode) return rowH
        if (cosmosSide == app.absentmotion.ui.theme.CosmosSide.Effect) return CosmosEffectRowHeight.px
        val track = tracks?.rows?.getOrNull(row) ?: return CosmosSlimRowHeight.px
        return if (track.layers.any { it.kind != "audio" && it.kind != "text" }) CosmosMainRowHeight.px else CosmosSlimRowHeight.px
    }

    fun rowSlotHeight(row: Int): Float = if (!cosmosMode) rowH else rowBarHeight(row) + CosmosRowGap.px

    private fun totalRowsHeight(): Float {
        if (!cosmosMode) return rowCount * rowH
        var total = 0f
        for (i in 0 until rowCount) total += rowSlotHeight(i)
        return total
    }

    val scroll: Float
        get() = scrollPx.coerceIn(0f, max(0f, totalRowsHeight() - (rowsBottom - rulerH)))

    fun layerAt(row: Int): Layer? = tracks.let { if (it == null) layers.getOrNull(layers.lastIndex - row) else it.rows.getOrNull(row)?.layers?.first() }

    fun rowTop(row: Int): Float {
        if (!cosmosMode) return rulerH + row * rowH - scroll
        var y = rulerH - scroll
        for (i in 0 until row) y += rowSlotHeight(i)
        return y
    }

    private fun rowAt(y: Float): Int {
        if (!cosmosMode) return floor((y - rulerH + scroll) / rowH).toInt()
        val rel = y - rulerH + scroll
        if (rel < 0f) return -1
        var acc = 0f
        for (i in 0 until rowCount) {
            val h = rowSlotHeight(i)
            if (rel < acc + h) return i
            acc += h
        }
        return rowCount
    }

    fun visibleRows(): IntRange {
        if (!cosmosMode) return TimelineMath.visibleRows(rowCount, rowH, rulerH, rowsBottom, scroll)
        if (rowCount == 0) return IntRange.EMPTY
        var first = -1
        var last = -1
        var y = rulerH - scroll
        for (i in 0 until rowCount) {
            val h = rowSlotHeight(i)
            if (y + h >= rulerH && y <= rowsBottom) {
                if (first < 0) first = i
                last = i
            }
            y += h
        }
        return if (first < 0) IntRange.EMPTY else first..last
    }

    fun stripWindow(): StripWindow {
        val time = timeScale()
        return StripWindow(visibleRows(), floor(time.time(0f) / STRIP_WINDOW_MS) * STRIP_WINDOW_MS,
            ceil(time.time(size.width.toFloat()) / STRIP_WINDOW_MS) * STRIP_WINDOW_MS,
            if (tracks == null) null else visibleRows().flatMap { row -> buildList { eachClip(row, PictureClip) { add(it.id) } } })
    }

    private val keyFrames = HashMap<Pair<Long, KeyScope?>, List<Int>>()
    private val keyFrameNodes = HashMap<Pair<Long, KeyScope?>, app.absentmotion.model.XmlNode>()

    private fun scopeOf(layer: Layer): KeyScope? = if (layer.id == state.selectedId) state.keyScope else null

    private var keyFramesFps = 0

    fun keyFrames(layer: Layer): List<Int> {
        val fps = state.scene.fps
        if (keyFramesFps != fps || keyFrames.size > layers.size * 4 + 16) {
            keyFrames.clear()
            keyFrameNodes.clear()
            keyFramesFps = fps
        }
        val scope = scopeOf(layer)
        val key = layer.id to scope
        val cached = keyFrames[key]
        if (cached != null && keyFrameNodes[key] === layer.node) return cached
        return layer.keyframeTimes(scope).map { state.scene.frameAt(it) }.distinct().also {
            keyFrames[key] = it
            keyFrameNodes[key] = layer.node
        }
    }

    private var othersNode: app.absentmotion.model.XmlNode? = null
    private var othersScope: KeyScope? = null
    private var othersFps = 0
    private var others: List<Int> = emptyList()

    fun otherKeyFrames(layer: Layer): List<Int> {
        val scope = state.keyScope?.takeIf { layer.id == state.selectedId } ?: return emptyList()
        val fps = state.scene.fps
        if (othersNode === layer.node && othersScope == scope && othersFps == fps) return others
        val shown = keyFrames(layer).toSet()
        others = layer.otherKeyframeTimes(scope).map { state.scene.frameAt(it) }.distinct().filterNot { it in shown }
        othersNode = layer.node
        othersScope = scope
        othersFps = fps
        return others
    }

    private var stepsFps = 0
    private var stepsZoom = 0f
    private var stepsCache: TimelineRuler.Steps? = null
    private var labelFps = 0
    private var labelMajor = 0
    private val rulerLabels = HashMap<Int, String>()

    fun rulerSteps(): TimelineRuler.Steps {
        val cached = stepsCache
        if (cached != null && stepsFps == fps && stepsZoom == dpPerSecond) return cached
        stepsFps = fps
        stepsZoom = dpPerSecond
        return TimelineRuler.steps(fps, dpPerSecond / fps).also { stepsCache = it }
    }

    fun rulerLabel(frame: Int, major: Int): String {
        if (labelFps != fps || labelMajor != major || rulerLabels.size > 512) {
            rulerLabels.clear()
            labelFps = fps
            labelMajor = major
        }
        return rulerLabels.getOrPut(frame) { TimelineRuler.label(frame, fps, major) }
    }

    private var scrollBeforeSelect: Float? = null

    fun revealSelected() {
        val id = state.selectedId
        if (id == null) {
            scrollBeforeSelect?.takeUnless { MultiSelect.active }?.let { scrollPx = it }
            scrollBeforeSelect = null
            return
        }
        val row = rowOf(id) ?: return
        if (scrollBeforeSelect == null) scrollBeforeSelect = scrollPx
        scrollPx = TimelineMath.centredScroll(row, rowH, rulerH, rowsBottom)
    }

    fun isCovered(at: Offset): Boolean = (covered && at.y >= panelTop) || (multiBar > 0f && at.y >= size.height - multiBar)

    fun keyNote(locale: java.util.Locale): String? {
        if (state.atEnd) return null
        val layer = state.scene.layer(state.selectedId ?: return null) ?: return null
        val span = layer.endTime - layer.startTime
        if (span <= 0 || state.frame !in keyFrames(layer)) return null
        val ms = layer.keyframeTimes(scopeOf(layer)).firstOrNull { state.scene.frameAt(it) == state.frame } ?: return null
        return TimelineMath.keyPercent(ms - layer.startTime, span, locale)
    }

    fun dismissZone(at: Offset): Boolean = state.addOpen && TimelineMath.aboveAddMenu(at.y, size.height.toFloat(), AddPopupHeight.px, rulerH)

    fun dismissAddMenu(): Boolean {
        if (!state.addOpen) return false
        state.addOpen = false
        return true
    }

    fun markAt(at: Offset): Int? {
        if (at.y >= rulerH) return null
        val time = timeScale()
        val reach = 16.dp.px
        return state.scene.bookmarks.minByOrNull { abs(time.x(it.toFloat()) - at.x) }?.takeIf { abs(time.x(it.toFloat()) - at.x) <= reach && (!false || at.x >= headerWidth) }
    }

    fun hitAt(at: Offset): Hit {
        if (at.y < rulerH) {
            if (cosmosMode) return Hit.Ruler
            if (false && at.x < headerWidth) return Hit.Corner
            val origin = timeScale().originX
            if (false && origin < headerWidth) return Hit.Ruler
            val centre = (origin + PlayheadWidth.px / 2).let { if (false) maxOf(it, headerWidth + PillInset.px + PillWidth.px / 2) else it }
            return if (at.y >= ReadoutTop.px && abs(at.x - centre) <= ReadoutHalfWidth.px) Hit.Readout else Hit.Ruler
        }
        val row = rowAt(at.y)
        val head = layerAt(row) ?: return Hit.Empty
        val inTrack = tracks != null
        val layer = when {
            !inTrack -> head
            !cosmosMode && at.x < EyeZone.px -> return Hit.Eye(head.id)
            !cosmosMode && lockReveal > 0f && at.x < ThumbLeft.px -> return Hit.Lock(head.id)
            !cosmosMode && at.x < headerWidth -> return Hit.Track(row)
            else -> trackClip(row, at.x) ?: return Hit.Empty
        }
        val time = timeScale()
        val left = time.x(layer.startTime.toFloat())
        val right = time.x(layer.endTime + 1f)
        val selected = layer.id == state.selectedId
        val gripped = selected || !false && layer.id in MultiSelect.ids
        val key = if ((selected || false) && at.x in left..right) keyNear(layer, at.x, time) else null
        val zone = edgeZone(left, right)
        val startReach = zone
        val endReach = zone
        val effectNameHit = cosmosMode && !inTrack && rowLabelBounds[layer.id]?.contains(at) == true
        return when {
            !cosmosMode && at.x < EyeZone.px -> Hit.Eye(layer.id)
            !cosmosMode && lockReveal > 0f && at.x < ThumbLeft.px -> Hit.Lock(layer.id)
            !cosmosMode && at.x < headerWidth -> Hit.Header(layer.id)
            false && at.x - left in -zone..startReach -> Hit.Grip(layer.id, start = true)
            false && right - at.x in -zone..endReach -> Hit.Grip(layer.id, start = false)
            key != null -> Hit.Key(layer.id, key)
            !false && gripped && at.x in left - GripZone.px..left -> Hit.Grip(layer.id, start = true)
            !false && gripped && at.x in right..right + GripZone.px -> Hit.Grip(layer.id, start = false)
            effectNameHit -> return Hit.LayerName(layer.id, at)
            !cosmosMode && !false && !inTrack && !gripped && at.x >= size.width - HandleZone.px -> Hit.Handle(layer.id)
            at.x in left..right -> Hit.Bar(layer.id)
            inTrack -> Hit.Empty
            else -> Hit.Row(layer.id)
        }.let { if (layer.locked && state.sourcePick == null && (it is Hit.Header || it is Hit.Bar || it is Hit.Key || it is Hit.Grip || it is Hit.Handle)) Hit.Locked(layer.id) else it }
    }

    private fun trackClip(row: Int, x: Float): Layer? {
        val time = timeScale()
        fun gap(layer: Layer) = max(time.x(layer.startTime.toFloat()) - x, x - time.x(layer.endTime + 1f))
        val clips = layersAt(row)
        if (!false) clips.firstOrNull { it.id == state.selectedId && gap(it) <= GripZone.px }?.let { return it }
        return clips.filter { gap(it) <= if (false) 6.dp.px else if (it.id in MultiSelect.ids) GripZone.px else 0f }.minByOrNull(::gap)
    }

    fun openLockMenu(id: Long, whole: Boolean = false) {
        lockMenu = (if (whole) rowIds(id) else setOf(id)) to Offset(EyeZone.px, rowTop(rowOf(id) ?: return) + rowBarHeight(rowOf(id) ?: 0))
    }

    private fun showLockHint() {
        lockHint?.let { lockHint = null; state.hint(it) }
    }

    private fun edgeZone(left: Float, right: Float) = min(6.dp.px, (right - left) / 3f)

    fun tap(hit: Hit) {
        if (state.lookOnly) return
        when (hit) {
            is Hit.LayerName -> onLayerNameTap?.invoke(hit.id, hit.at)
            is Hit.Eye -> if (!MultiSelect.active) toggleHidden(hit.id) else if (tracks == null) select(hit.id) else pickTrack(rowOf(hit.id) ?: return)
            is Hit.Lock -> toggleLock(hit.id)
            is Hit.Track -> pickTrack(hit.row)
            is Hit.Locked -> state.hint(R.string.layer_locked_hint)
            is Hit.Header -> select(hit.id, toggle = true)
            is Hit.Bar -> select(hit.id, toggle = true)
            is Hit.Key -> select(hit.id)
            Hit.Readout -> state.toggleBookmark()
            Hit.Empty, Hit.Ruler, is Hit.Row -> state.clearSelection()
            is Hit.Grip -> if (!false) state.scene.layer(hit.id)?.let { state.jumpAlong(it, later = !hit.start) }
            Hit.Corner, is Hit.Handle -> Unit
        }
    }

    private fun select(id: Long, toggle: Boolean = false) {
        if (state.scene.layer(id)?.locked == true) return state.hint(R.string.layer_locked_hint)
        if (MultiSelect.active) MultiSelect.toggle(id) else if (toggle && state.selectedId == id) state.clearSelection() else {
            state.switchLayer(id)
        }
    }

    private fun keyNear(layer: Layer, x: Float, time: TimeScale): Int? {
        val scene = state.scene
        fun distance(frame: Int) = abs(time.x(scene.frameStart(frame).toFloat()) - x)
        return keyFrames(layer).minByOrNull(::distance)?.takeIf { distance(it) <= KeyGrab.px }
    }

    fun grabKey(hit: Hit.Key, scope: KeyScope? = if (hit.id == state.selectedId) state.keyScope else null) {
        state.playing = false
        keyLayer = state.scene.layer(hit.id)
        keyScope = scope
        keyFrom = hit.frame
        keyFrame = hit.frame
        keyMs = TimelineMath.frameTimeMs(hit.frame, fps)
        keyId = hit.id
        snapTargets = sceneSnapTargets(state.scene, setOf(hit.id), state.playheadFrame) + keyLayer?.let(::otherKeyFrames).orEmpty()
    }

    private fun snapNear(ms: Float): Int? = if (snapOff()) null else TimelineMath.snapFrame(ms, snapTargets, fps, SnapZone.px / timeScale().pxPerMs)

    private fun snapOff() = (false && snapDisabled) || !state.settings.timelineSnap

    private fun showSnap(snap: Int?, landed: Int) {
        val shown = snap?.takeIf { it == landed }
        if (shown != null && shown != snapAt) onTick()
        snapAt = shown
    }

    private fun keyBy(dx: Float) {
        val original = keyLayer ?: return
        val scene = state.scene
        keyMs += dx / timeScale().pxPerMs
        val snap = snapNear(keyMs)
        val frame = (snap ?: TimelineMath.nearestFrame(keyMs, fps)).coerceIn(scene.frameAt(original.startTime), scene.frameAt(original.endTime))
        showSnap(snap, frame)
        if (frame == keyFrame) return
        keyFrame = frame
        state.edit(KEY_MOVE) { s -> s.update(original.id) { original.withKeyframesMoved(keyFrom, frame, s, keyScope) } }
    }

    private fun dropTrim(key: String) {
        val base = trimBase ?: return
        if ((listOf(base) + trimGroup).all { state.scene.layer(it.id)?.node == it.node }) state.cancelGesture(key)
    }

    private fun dropKey(commit: Boolean) {
        val original = keyLayer
        if (!commit || original == null || state.scene.layer(original.id)?.node == original.node) state.cancelGesture(KEY_MOVE)
        keyLayer = null
        keyId = null
    }

    fun longPress(hit: Hit, y: Float, slop: Float): Boolean {
        if (hit is Hit.Lock) openLockMenu(hit.id, whole = true)
        val id = when (hit) { is Hit.Eye -> hit.id; is Hit.Header -> hit.id; is Hit.Track -> layerAt(hit.row)?.id ?: return false; else -> return false }
        val picked = if (tracks == null) setOf(id) else freeIds(rowOf(id)!!.let { it..it })
        if (picked.isEmpty() || tracks == null && state.scene.layer(id)?.locked == true) { state.hint(R.string.layer_locked_hint); return false }
        state.deselectLayer()
        if (tracks != null) {
            MultiSelect.ids = if (!MultiSelect.active) picked else if (MultiSelect.ids.containsAll(picked)) MultiSelect.ids - picked else MultiSelect.ids + picked
            MultiSelect.active = true
        } else if (MultiSelect.active) MultiSelect.toggle(id) else {
            MultiSelect.ids = setOf(id)
            MultiSelect.active = true
        }
        selectAnchor = id
        selectBase = MultiSelect.ids
        selectAdd = selectBase.containsAll(picked)
        selectStart = y
        selectFinger = y
        selectSlop = slop
        selectPush = true
        selectArmed = false
        selectRows = 1
        liftJob?.cancel()
        liftJob = scope.launch { liftLoop() }
        return true
    }

    fun selectDrag(y: Float, pushing: Boolean) {
        selectFinger = y
        selectPush = pushing
        if (abs(y - selectStart) > selectSlop) selectArmed = true
        selectUpdate()
    }

    fun endSelect() {
        selectAnchor = null
        liftJob?.cancel()
    }

    private fun selectUpdate() {
        val anchor = rowOf(selectAnchor ?: return) ?: return
        val finger = if (selectArmed) RowDrag.fingerRow(selectFinger, rowH, rulerH, rowsBottom, scroll, rowCount) else anchor
        val rows = abs(finger - anchor) + 1
        if (rows > selectRows) onTick()
        selectRows = rows
        if (tracks != null) {
            val swept = freeIds(min(anchor, finger)..max(anchor, finger))
            MultiSelect.ids = if (selectAdd) selectBase + swept else selectBase - swept
        } else MultiSelect.ids = RowDrag.slideSelection(selectBase, layers.asReversed().map { it.id }, anchor, finger, selectAdd) - layers.filter { it.locked }.map { it.id }.toSet()
    }

    fun beginDrag(hit: Hit, moved: Offset, from: Offset = Offset.Zero): Drag {
        dragFrom = from
        return when {
            hit is Hit.Grip && !state.lookOnly -> {
                state.playing = false
                val layer = layers.firstOrNull { it.id == hit.id }
                dragId = hit.id
                trimBase = layer
                trimScene = state.scene
                trimGroup = if (MultiSelect.active && hit.id in MultiSelect.ids) layers.filter { it.id in MultiSelect.ids && it.id != hit.id } else emptyList()
                if ((listOfNotNull(layer) + trimGroup).any { it.timingLocked }) {
                    lockHint = R.string.layer_timing_locked_hint
                    return Drag.Spent
                }
                edgeMs = (if (hit.start) layer?.startTime else layer?.endTime?.plus(1))?.toFloat() ?: 0f
                timingBase = layer
                timingId = layer?.id
                snapTargets = sceneSnapTargets(state.scene, trimGroup.map { it.id }.toSet() + hit.id, state.playheadFrame)
                heldTracks = tracks
                if (cosmosMode && cosmosSide == app.absentmotion.ui.theme.CosmosSide.Edit && trimGroup.isEmpty() && layer != null) {
                    val mainClips = app.absentmotion.editor.MainTrack.clips(state.scene)
                    if (mainClips.any { it.id == layer.id }) {
                        trimIsMain = true
                        trimMainIds = mainClips.mapTo(HashSet()) { it.id }
                        trimMediaMs = layer.mediaFill?.let { state.scene.media(it.uri)?.duration?.div(1000L)?.toInt() } ?: Int.MAX_VALUE
                    } else {
                        trimIsMain = false
                        trimMainIds = emptySet()
                        trimMediaMs = Int.MAX_VALUE
                    }
                } else {
                    trimIsMain = false
                    trimMainIds = emptySet()
                    trimMediaMs = Int.MAX_VALUE
                }
                if (hit.start) Drag.TrimStart else Drag.TrimEnd
            }
            hit is Hit.Handle && !state.lookOnly -> {
                dragId = hit.id
                Drag.Reorder
            }
            abs(moved.x) > abs(moved.y) -> {
                state.playing = false
                scrubRawMs = null
                snapTargets = TimelineMath.scrubSnapTargets(state.scene, false, state.settings.scrubSnap)
                Drag.Scrub
            }
            else -> Drag.Scroll
        }
    }

    fun dragBy(drag: Drag, delta: Offset, at: Offset) {
        if (drag == Drag.Spent) showLockHint()
        when (drag) {
            Drag.Scrub -> { state.transitionButtonDismissed = false; scrubBy(delta.x) }
            Drag.Scroll -> scrollBy(delta.y)
            Drag.Pan -> panTo(at.x)
            Drag.TrimStart, Drag.TrimEnd -> {
                trimBy(delta.x, start = drag == Drag.TrimStart)
                autoEdge(at, drag)
            }
            Drag.Reorder -> {
                reorderTo(at.y)
                autoEdge(at, drag)
            }
            Drag.Key -> keyBy(delta.x)
            Drag.Pinch, Drag.Spent, Drag.Lift, Drag.Select -> Unit
        }
    }

    fun endDrag(drag: Drag?, velocity: Velocity, lifted: Boolean = true) {
        val snappedScrub = drag == Drag.Scrub && snapAt != null
        timingId = null
        lockHint = null
        autoStop()
        limits = emptyMap()
        snapAt = null
        scrubRawMs = null
        landTracks(lifted, drag)
        if (drag == Drag.Lift) drop()
        if (drag == Drag.Lift) dropMove(lifted)
        if (drag == Drag.Select) endSelect()
        if (drag == Drag.Key) dropKey(lifted)
        if (drag == Drag.Pan) endPan()
        if (drag == Drag.TrimStart || drag == Drag.TrimEnd) {
            val key = if (drag == Drag.TrimStart) "trim-start" else "trim-end"
            if (false && !lifted) state.cancelGesture(key) else dropTrim(key)
        }
        trimBase = null
        trimGroup = emptyList()
        timingBase = null
        if (drag?.edit == true) state.endGesture()
        motion = scope.launch {
            if (drag == Drag.Scroll) launch { fling(velocity.y, ::scrollBy) }
            if (drag == Drag.Scrub && !(snappedScrub && abs(velocity.x) < ScrubSnapEscape.px)) {
                fling(velocity.x) { state.frame == scrubFrame && scrubBy(it, snap = false) }
            }
            settle()
        }
    }

    fun stopMotion() {
        motion?.cancel()
    }

    fun followPlayback() {
        stopMotion()
        scrubMs = null
        scrubRawMs = null
    }

    fun zoomBy(factor: Float, anchor: Float = timeScale().originX) {
        if (false) {
            val at = anchor.coerceIn(headerWidth, max(size.width.toFloat(), headerWidth))
            val before = timeScale().time(at)
            val far = if (dpPerSecond >= fitZoom) 1f else (ln(dpPerSecond / minZoom) / ln(fitZoom / minZoom)).coerceIn(0f, 1f)
            state.timelineZoom = (dpPerSecond * factor.pow(0.3f + 0.7f * far)).coerceIn(minZoom, maxZoom)
            followFit = abs(state.timelineZoom - fitZoom) <= fitZoom * 0.001f
            setViewStart(before - (at - headerWidth) / timeScale().pxPerMs)
        } else state.timelineZoom = (dpPerSecond * factor).coerceIn(min(MIN_ZOOM, fitZoom), MAX_ZOOM)
    }

    private fun scrubBy(dx: Float, snap: Boolean = !false): Boolean {
        val time = timeScale()
        val maxMs = TimelineMath.frameTimeMs(state.scene.lastFrame + 1, fps)
        val wanted = (if (snap) scrubRawMs ?: time.nowMs else time.nowMs) - dx / time.pxPerMs
        val to = wanted.coerceIn(0f, maxMs)
        if (snap) {
            scrubRawMs = to
            val target = TimelineMath.scrubTarget(to, snapTargets, fps, SnapZone.px / time.pxPerMs, state.scene.lastFrame)
            scrubFrame = target.frame
            scrubMs = target.snap?.let { TimelineMath.frameTimeMs(it, fps) } ?: to
            showSnap(target.snap, scrubFrame)
        } else {
            scrubFrame = TimelineMath.nearestFrame(to, fps)
            scrubMs = to
        }
        state.stepTo(scrubFrame)
        return to == wanted
    }

    private fun scrollBy(dy: Float): Boolean {
        val wanted = scroll - dy
        scrollPx = wanted
        return scroll == wanted
    }

    fun startWheelScrub() {
        if (motion?.isActive != true) {
            scrubRawMs = null
            snapTargets = TimelineMath.scrubSnapTargets(state.scene, false, state.settings.scrubSnap)
        }
        stopMotion()
    }

    fun finishWheelScrub() {
        motion = scope.launch {
            kotlinx.coroutines.delay(120)
            scrubRawMs = null
            snapAt = null
            settle()
        }
    }

    private suspend fun settle() {
        val from = scrubMs ?: return
        if (state.playheadFrame == scrubFrame) {
            animate(from, TimelineMath.frameTimeMs(scrubFrame, fps), animationSpec = tween(120)) { value, _ -> scrubMs = value }
        }
        scrubMs = null
    }

    private suspend fun fling(velocity: Float, move: (Float) -> Boolean) {
        var last = 0f
        AnimationState(0f, velocity).animateDecay(decay) {
            if (!move(value - last)) cancelAnimation()
            last = value
        }
    }

    private fun trimBy(dx: Float, start: Boolean) {
        edgeMs += dx / timeScale().pxPerMs
        val shown = state.scene
        if (shown.layer(dragId) == null) return
        val base = trimBase ?: return
        val from = trimScene ?: return
        val snap = snapNear(edgeMs)
        val targetMs = snap?.let { TimelineMath.frameTimeMs(it, fps) } ?: edgeMs
        if (trimIsMain) {
            val targetFrame = TimelineMath.nearestFrame(targetMs, fps)
            val key = if (start) "trim-start" else "trim-end"
            val next = if (start) {
                app.absentmotion.editor.MainTrack.trimStart(from, base.id, targetFrame, trimMediaMs, trimMainIds)
            } else {
                app.absentmotion.editor.MainTrack.trimEnd(from, base.id, targetFrame, trimMediaMs, trimMainIds)
            }
            if (next.node !== shown.node) state.edit(key) { next }
            val updated = next.layer(base.id)
            val limited = updated != null && (if (start) abs(updated.startTime - from.frameStart(targetFrame)) > 1000 / fps else abs(updated.endTime - from.frameEnd(targetFrame)) > 1000 / fps)
            val hits = if (limited) mapOf(base.id to start) else emptyMap()
            if (hits.isNotEmpty() && limits.isEmpty()) onTick()
            limits = hits
            showSnap(snap.takeUnless { limited }, targetFrame)
            return
        }
        val bases = listOf(base) + trimGroup
        val trims = TimelineMath.trimmedEdges(from, base, trimGroup, start, targetMs)
        val changed = bases.indices.filter { i -> shown.layer(bases[i].id)?.let { trims[i].time != if (start) it.startTime else it.endTime } == true }
        if (changed.isNotEmpty()) state.edit(if (start) "trim-start" else "trim-end") { s -> changed.fold(s) { acc, i -> acc.withClip(bases[i].id, trims[i].layer, from) } }
        val hits = bases.indices.filter { trims[it].limited }.associate { bases[it].id to start }
        if (hits.isNotEmpty() && limits.isEmpty()) onTick()
        limits = hits
        showSnap(snap.takeUnless { trims[0].limited }, trims[0].edge)
    }

    private var dragFrom = Offset.Zero
    private var autoAt: Offset? = null
    private var autoFrom = Offset.Zero
    private var autoDrag = Drag.Lift
    private var autoJob: Job? = null
    private var panBias = 0f

    private fun autoEdge(at: Offset, drag: Drag, from: Offset = dragFrom) {
        autoAt = at
        autoFrom = from
        autoDrag = drag
        if (autoJob?.isActive != true) autoJob = scope.launch { autoLoop() }
    }

    private var edgeHeld = 0f

    private fun autoStop() {
        edgeHeld = 0f
        autoAt = null
        panBias = 0f
    }

    private fun push(at: Float, from: Float, low: Float, high: Float) = RowDrag.push(at, from, low, high, PushZone.px, PUSH_SLOWEST_ROWS * rowH, PUSH_FASTEST_ROWS * rowH)

    private suspend fun autoLoop() {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val step = min((now - last) / 1e9f, 0.05f)
            last = now
            val at = autoAt ?: break
            if (autoDrag == Drag.Reorder) {
                val speed = push(at.y, autoFrom.y, rulerH, rowsBottom)
                if (speed != 0f) {
                    scrollBy(-speed * step)
                    reorderTo(at.y)
                }
                continue
            }
            val moved = if (false) {
                val x = at.x
                val zone = 48.dp.px
                val over = when {
                    x > size.width - zone -> (x - (size.width - zone)) / zone
                    x < headerWidth + zone -> -(headerWidth + zone - x) / zone
                    else -> 0f
                }.coerceIn(-1.5f, 1.5f)
                edgeHeld = if (over == 0f || autoDrag != Drag.Scrub) 0f else edgeHeld + step
                val before = viewStartMs
                if (over != 0f) pan(over * 700.dp.px * step * 2f.pow(min(edgeHeld / 0.75f, 5f)))
                viewStartMs - before
            } else {
                val speed = push(at.x, autoFrom.x, headerWidth, size.width.toFloat())
                val before = nowMs
                if (speed != 0f) scrubBy(-speed * step, snap = false)
                nowMs - before
            }
            if (autoDrag == Drag.Scrub) {
                if (moved != 0f) seek(at.x)
                continue
            }
            if (moved == 0f) continue
            if (autoDrag == Drag.Lift) {
                panBias += moved
                moveApply()
            } else {
                edgeMs += moved
                trimBy(0f, autoDrag == Drag.TrimStart)
            }
        }
    }

    private fun moveBegin(id: Long): Boolean {
        panBias = 0f
        val layer = state.scene.layer(id) ?: return false
        moveLayer = layer
        moveGroup = if (MultiSelect.active && id in MultiSelect.ids) state.scene.layers.filter { it.id in MultiSelect.ids && it.id != id } else emptyList()
        moveGroupIds = moveGroup.map { it.id }.toSet()
        moveBase = state.scene
        moveId = id
        moveDx = 0f
        moveSlide = 0f
        moveArmed = false
        snapTargets = sceneSnapTargets(state.scene, moveGroupIds + id, state.playheadFrame)
        return true
    }

    private fun moveApply() {
        val original = moveLayer ?: return
        state.playing = false
        val scene = state.scene
        val pxPerMs = timeScale().pxPerMs
        val wanted = original.startTime + moveDx / pxPerMs + panBias
        val spanFrames = scene.lastShownFrame(original.endTime) + 1 - scene.firstShownFrame(original.startTime)
        val spanMs = (original.endTime + 1 - original.startTime).toFloat()
        val found = TimelineMath.moveTarget(wanted, spanMs, spanFrames, if (snapOff()) emptySet() else snapTargets, fps, SnapZone.px / pxPerMs)
        val target = TimelineMath.groupTarget(scene, original, moveGroup, found)
        val start = TimelineMath.movedStart(scene, original, target.frame)
        showSnap(target.snap, target.snap ?: target.frame)
        moveSlide = if (target.snap != null || target != found || wanted <= 0f) 0f else (wanted - start) * pxPerMs
        val group = moveGroup
        if (scene.layer(original.id)?.startTime != start) state.edit(MOVE_EDIT) { TimelineMath.movedClips(it, original, group, target.frame) }
    }

    private fun dropMove(commit: Boolean) {
        if (!commit || state.scene == moveBase) state.cancelGesture(MOVE_EDIT)
        moveId = null
        moveLayer = null
        moveGroup = emptyList()
        moveGroupIds = emptySet()
        moveBase = null
        moveSlide = 0f
    }

    fun timeFor(id: Long, time: TimeScale) = if (id == moveId || id in moveGroupIds) time.slid(moveSlide) else time

    private fun reorderTo(y: Float) {
        val layers = layers
        if (layers.isEmpty()) return
        val index = layers.lastIndex - rowAt(y).coerceIn(0, layers.lastIndex)
        val id = dragId
        val group = if (MultiSelect.active && id in MultiSelect.ids) MultiSelect.ids.toSet() else emptySet()
        if (group.size > 1) { if (state.scene.reorderBlock(group, id, index).layers.map { it.id } != layers.map { it.id }) state.edit("reorder") { it.reorderBlock(group, id, index) } }
        else if (layers[index].id != id) state.edit("reorder") { it.reorder(id, index) }
    }

    fun rowOf(id: Long): Int? = if (tracks != null) tracks?.rowOf(id) else layers.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { layers.lastIndex - it }

    private fun progress(ms: Long, total: Int) = Motion.EaseOut.transform((ms / total.toFloat()).coerceIn(0f, 1f))

    val liftAmount: Float
        get() {
            val now = frameMs
            return if (dropping) dropFrom * (1 - progress(now - dropAt, TL_DROP_MS)) else progress(now - liftAt, TL_LIFT_MS)
        }

    fun shownTop(row: Int, id: Long): Float {
        val now = frameMs
        val top = rowTop(row)
        if (id == liftId) return if (dropping) liftTop + (top - liftTop) * progress(now - dropAt, TL_DROP_MS) else liftTop
        if (heldTracks != null && id in moveGroupIds) return top + (liftId?.let { rowOf(it) }?.let { liftTop - rowTop(it) } ?: 0f)
        val slide = slides[id] ?: return top
        return top + slide.from * (1 - progress(now - slide.at, TL_SLIDE_MS)) * rowH
    }

    fun lift(id: Long, at: Offset, slop: Float, moves: Boolean): Boolean {
        val row = rowOf(id) ?: return false
        if (state.scene.layer(id)?.locked == true) { state.hint(R.string.layer_locked_hint); return false }
        if (!moveBegin(id)) return false
        liftMoves = moves && (listOfNotNull(moveLayer) + moveGroup).none { it.timingLocked }
        if (moves && !liftMoves) lockHint = R.string.layer_timing_locked_hint
        if (liftMoves) {
            timingBase = moveLayer
            timingId = id
        }
        heldTracks = tracks
        if (cosmosMode && cosmosSide == app.absentmotion.ui.theme.CosmosSide.Edit && liftMoves && moveGroup.isEmpty()) {
            val mainClips = app.absentmotion.editor.MainTrack.clips(state.scene)
            val fromIdx = mainClips.indexOfFirst { it.id == id }
            if (fromIdx >= 0) {
                mainLiftList = mainClips
                mainLiftIds = mainClips.mapTo(HashSet()) { it.id }
                mainLiftFromIdx = fromIdx
                mainLiftTargetIdx = fromIdx
                mainLiftDx = 0f
                mainLiftOffsets = emptyMap()
            } else {
                mainLiftList = emptyList()
                mainLiftIds = emptySet()
            }
        } else {
            mainLiftList = emptyList()
            mainLiftIds = emptySet()
        }
        liftRow = row
        liftStartX = at.x
        liftJob?.cancel()
        liftAt = SystemClock.uptimeMillis()
        liftGrab = at.y - rowTop(row)
        liftFinger = at.y
        liftStart = at.y
        liftSlop = slop
        liftArmed = false
        liftPush = true
        dropping = false
        liftTop = rowTop(row)
        liftId = id
        liftJob = scope.launch { liftLoop() }
        liftUpdate()
        return true
    }

    fun liftDrag(at: Offset, pushing: Boolean) {
        liftFinger = at.y
        liftPush = pushing
        if (abs(at.y - liftStart) > liftSlop) liftArmed = true
        if (false && !liftArmed) liftFinger = liftStart
        if (!liftMoves && abs(at.x - liftStartX) > liftSlop) showLockHint()
        if (liftMoves) {
            if (abs(at.x - liftStartX) > liftSlop) moveArmed = true
            if (moveArmed) {
                if (mainLiftList.isNotEmpty()) {
                    val id = liftId ?: return
                    val moving = mainLiftList.getOrNull(mainLiftFromIdx) ?: return
                    val time = timeScale()
                    mainLiftDx = at.x - liftStartX
                    val centerX = (time.x(moving.startTime.toFloat()) + time.x(moving.endTime + 1f)) / 2f + mainLiftDx
                    val others = mainLiftList.filter { it.id != id }
                    val targetIdx = others.count { other ->
                        val otherCenter = (time.x(other.startTime.toFloat()) + time.x(other.endTime + 1f)) / 2f
                        centerX > otherCenter
                    }
                    if (targetIdx != mainLiftTargetIdx) {
                        mainLiftTargetIdx = targetIdx
                        mainLiftOffsets = app.absentmotion.editor.MainTrack.previewOffsetsMs(mainLiftList, id, targetIdx, state.scene)
                        onTick()
                    }
                    liftUpdate()
                    return
                }
                moveDx = at.x - liftStartX
                moveApply()
                autoEdge(at, Drag.Lift, Offset(liftStartX, liftStart))
            }
        }
        liftUpdate()
    }

    fun grabScroll(dy: Float) {
        scrollBy(dy)
    }

    fun liftScroll(dy: Float) {
        scrollBy(dy)
        liftUpdate()
        selectUpdate()
    }

    private fun drop() {
        if (liftId == null || dropping) return
        dropFrom = liftAmount
        dropAt = SystemClock.uptimeMillis()
        dropping = true
    }

    private fun liftUpdate() {
        val id = liftId ?: return
        if (dropping) return
        if (heldTracks != null) {
            liftTop = RowDrag.clampTop(liftFinger - liftGrab, rowH, rulerH, rowsBottom, scroll, rowCount)
            val reach = heldTracks?.section(rowOf(id) ?: return) ?: return
            val aim = RowDrag.slot(liftTop, rowH, rulerH, scroll, rowCount).coerceIn(reach.first, reach.last)
            if (aim != liftRow) { liftRow = aim; onTick() }
            return
        }
        val layers = layers
        val index = layers.indexOfFirst { it.id == id }
        if (index < 0) return
        liftTop = RowDrag.clampTop(liftFinger - liftGrab, rowH, rulerH, rowsBottom, scroll, layers.size)
        val from = layers.lastIndex - index
        val to = RowDrag.slot(liftTop, rowH, rulerH, scroll, layers.size)
        if (to == from) return
        val now = SystemClock.uptimeMillis()
        val before = layers.withIndex().associate { it.value.id to it.index }
        val group = moveGroupIds
        state.edit(MOVE_EDIT) { if (group.isEmpty()) it.reorder(id, layers.lastIndex - to) else it.reorderBlock(group + id, id, layers.lastIndex - to) }
        for ((i, layer) in state.scene.layers.withIndex()) {
            val shift = (before[layer.id] ?: continue) - i
            if (shift == 0) continue
            val left = slides[layer.id]?.let { it.from * (1 - progress(now - it.at, TL_SLIDE_MS)) } ?: 0f
            slides[layer.id] = Slide(left - shift, now)
        }
        onTick()
    }

    private fun edgeSpeed(y: Float) = RowDrag.edgeSpeed(y, rulerH, rowsBottom, PushZone.px, PUSH_SLOWEST_ROWS * rowH, PUSH_FASTEST_ROWS * rowH)

    private suspend fun liftLoop() {
        val me = coroutineContext.job
        var last = SystemClock.uptimeMillis()
        try {
            while (true) {
                val now = withFrameNanos { SystemClock.uptimeMillis() }
                val step = min((now - last) / 1000f, PUSH_MAX_STEP_S)
                last = now
                frameMs = now
                slides.values.removeAll { now - it.at >= TL_SLIDE_MS }
                if (dropping) {
                    if (now - dropAt >= TL_DROP_MS && slides.isEmpty()) break
                } else if (selectAnchor != null) {
                    val speed = RowDrag.toward(edgeSpeed(selectFinger), selectFinger, selectStart, selectSlop)
                    if (selectPush && speed != 0f) {
                        scrollBy(-speed * step)
                        selectUpdate()
                    }
                } else if (liftArmed && liftPush) {
                    val speed = edgeSpeed(liftFinger)
                    if (speed != 0f) {
                        scrollBy(-speed * step)
                        liftUpdate()
                    }
                }
            }
        } finally {
            if (liftJob === me) {
                liftId = null
                timingId = null
                dropping = false
                slides.clear()
            }
        }
    }
}
