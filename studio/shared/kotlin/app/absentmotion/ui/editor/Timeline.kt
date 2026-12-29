package app.absentmotion.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import app.absentmotion.editor.canPasteStyle
import app.absentmotion.editor.pasteStyleOnChosen
import app.absentmotion.ui.AppDialog
import app.absentmotion.model.shownName
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.draw.clip
import app.absentmotion.editor.setBookmark
import app.absentmotion.editor.hasEmptyGaps
import app.absentmotion.editor.setRangeIn
import app.absentmotion.editor.setRangeOut
import app.absentmotion.editor.clearRange
import app.absentmotion.editor.removeEmptyGaps
import app.absentmotion.editor.removeBookmark
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import app.absentmotion.model.parseColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import app.absentmotion.platform.PlatformFeatures
import app.absentmotion.platform.resizeCursor
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.absentmotion.R
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.absentmotion.editor.renameLayer
import app.absentmotion.editor.copySelected
import app.absentmotion.editor.copyKeyframes
import app.absentmotion.editor.soloActive
import app.absentmotion.editor.toggleSolo
import app.absentmotion.editor.pasteKeyframes
import app.absentmotion.editor.deleteChosen
import app.absentmotion.editor.duplicateChosen
import app.absentmotion.editor.pasteLayer
import app.absentmotion.editor.canPaste
import app.absentmotion.editor.split
import app.absentmotion.editor.groupLayersCentred
import app.absentmotion.editor.chosenLayers
import app.absentmotion.editor.isEditableGroup
import app.absentmotion.editor.isPlainGroup
import app.absentmotion.editor.askUngroup
import app.absentmotion.editor.canUngroup
import app.absentmotion.editor.MultiSelect
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.toggleBookmark
import app.absentmotion.editor.removeAllBookmarks
import app.absentmotion.audio.soundUri
import app.absentmotion.editor.toggleHidden
import app.absentmotion.editor.toggleLock
import app.absentmotion.editor.setLock
import app.absentmotion.editor.selectAll
import app.absentmotion.editor.clearSelection
import app.absentmotion.model.videoTiming
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import app.absentmotion.ui.theme.Am
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import app.absentmotion.ui.home.DialogPill
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection


internal val LocalTimelineStaticPictures = androidx.compose.runtime.compositionLocalOf<Map<Long, StripPicture>> { emptyMap() }

@Composable
fun Timeline(
    state: EditorState,
    modifier: Modifier = Modifier,
    cosmosSide: app.absentmotion.ui.theme.CosmosSide? = null,
    cosmosPanelOpen: Boolean = false,
    onLayerNameTap: ((Long, Offset) -> Unit)? = null,
    onClipHold: ((Long, Offset) -> Unit)? = null,
) {
    app.absentmotion.ui.cosmos.cosmosRecompCounter?.invoke("tracks")
    val staticPictures = LocalTimelineStaticPictures.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val wide = LocalWide.current
    val view = remember(state, density) {
        TimelineView(state, density, scope).also { v ->
            v.onTick = { if (state.settings.vibration) haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
        }
    }
    view.wide = wide
    view.rail = LocalRail.current
    view.cosmosMode = cosmosSide != null
    if (cosmosSide != null) view.cosmosSide = cosmosSide
    view.cosmosPanelOpen = cosmosPanelOpen
    view.onLayerNameTap = onLayerNameTap
    view.onClipHold = onClipHold
    view.cosmosStaticPictures = staticPictures
    val measurer = rememberTextMeasurer(cacheSize = if (false) 128 else 64)
    val font = androidx.compose.material3.LocalTextStyle.current.fontFamily
    val styles = remember(Am.palette, font, cosmosSide) { TimelineStyles(font, cosmosSide) }
    val eye = rememberVectorPainter(TimelineIcons.Eye)
    val eyeOff = rememberVectorPainter(TimelineIcons.EyeOff)
    val locks = listOf(rememberVectorPainter(TimelineIcons.LockOpen), rememberVectorPainter(TimelineIcons.Lock), rememberVectorPainter(TimelineIcons.LockTiming))
    val outline = remember { Path() }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val facts = rememberTimelineFacts(view)
    LaunchedEffect(view, state.selectedId, state.revealCount) { if (false) view.revealRow() else view.revealSelected() }
    if (false) LaunchedEffect(view, view.layers.isEmpty()) { view.refit() }
    if (false) LaunchedEffect(view) {
        snapshotFlow { state.frame to state.playing }.collect { (_, playing) -> if (playing) view.pagePlayback() else view.revealPlayhead() }
    }
    if (false) app.absentmotion.platform.BackHandler(view.desktopDragging || (state.drawing !is app.absentmotion.editor.PointMode && (state.selectedId != null || MultiSelect.active))) {
        if (!view.cancelDesktopDrag()) state.clearSelection()
    }
    if (false) app.absentmotion.platform.BackHandler(view.menuAt != null) { view.menuAt = null }
    if (false) app.absentmotion.platform.BackHandler(view.renameId != null) { view.renameId = null }
    TimelineSurface(
        view,
        modifier
            .then(if (false) Modifier else app.absentmotion.platform.wheel { delta, at, zoom ->
                if (zoom) return@wheel view.zoomBy(1.1f.pow(-delta.y))
                view.startWheelScrub(); state.playing = false
                val horizontal = kotlin.math.abs(delta.x) > kotlin.math.abs(delta.y) || at.y < view.rulerH
                view.dragBy(if (horizontal) Drag.Scrub else Drag.Scroll, if (horizontal) Offset(-(if (delta.x != 0f) delta.x else delta.y) * 18f, 0f) else Offset(0f, -delta.y * 18f), at)
                view.finishWheelScrub()
            })
            .onSizeChanged { view.resizeViewport(it) }
            .then(if (view.cosmosMode) Modifier.onGloballyPositioned { view.coordinates = it } else Modifier)
            .pointerInput(view) { sideButtons(view) }
            .pointerInput(view) {
                if (false) desktopTimelineGestures(view, focus)
                else timelineGestures(view) { if (state.settings.vibration) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
            }
            .drawWithCache {
                fun activePictures(): Map<Long, StripPicture> =
                    if (view.cosmosStaticPictures.isEmpty()) facts.pictures else view.cosmosStaticPictures + facts.pictures
                fun DrawScope.draw(note: String? = null, time: TimeScale = view.timeScale(), part: RowPart = RowPart.All, rows: (DrawScope.(TimeScale) -> Unit)? = null) =
                    drawTimeline(view, measurer, styles, eye, eyeOff, locks, outline, activePictures(), facts.proxies.value, facts.proxied, facts.appear.value, note, time, part, rows)
                val page = view.glidePage() ?: return@drawWithCache onDrawBehind { draw(view.keyNote(locale)) }
                fun kept(width: Int, part: RowPart) = obtainGraphicsLayer().apply {
                    if (!PlatformFeatures.desktop) compositingStrategy = CompositingStrategy.Offscreen
                    record(size = IntSize(width, view.size.height)) { draw(time = page, part = part) }
                }
                val strip = kept(if (false) view.size.width else 2 * view.size.width, RowPart.Moving)
                val heads = kept(view.size.width, RowPart.Fixed)
                onDrawBehind {
                    draw(view.keyNote(locale)) { time ->
                        translate((time.x(page.nowMs) - page.originX).roundToInt().toFloat()) { drawLayer(strip) }
                        draw(time = time, part = RowPart.Live)
                        drawLayer(heads)
                    }
                }
            },
    ) {
        if (staticPictures.isEmpty()) TimelineMediaLoader(view, facts)
        if (!view.cosmosMode) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                HeaderPictures(view) { drawLifted(view, measurer, styles, eye, eyeOff, locks, outline, facts.pictures, facts.appear.value) }
            }
        }
        if (view.tracks == null) RowSemantics(view) else TrackSemantics(view)
        TimingStrip(view)
        LockMenu(view)
        MarkSheet(view)
        if (false) {
            DesktopTimelineMenu(view)
            DesktopTimelineRename(view)
        }
    }
}

internal fun timingCells(view: TimelineView, text: android.content.Context): List<Pair<String, String>> {
    val id = view.timingId ?: return emptyList()
    val base = view.timingBase ?: return emptyList()
    val layer = view.state.scene.layer(id) ?: return emptyList()
    val fps = view.fps
    fun code(ms: Double, sign: Boolean = false): String {
        val frames = TimelineMath.nearestFrame(abs(ms).toFloat(), fps)
        return (if (!sign) "" else if (ms < 0 && frames > 0) "-" else "+") + TimelineMath.timecode(frames, fps)
    }
    val span = (layer.endTime + 1 - layer.startTime).toDouble()
    val media = layer.mediaFill != null
    val inMs = if (media) layer.videoTiming.mediaMs(0.0) else 0.0
    val outMs = if (media) layer.videoTiming.mediaMs(span) else span
    return listOf(
        text.getString(R.string.timing_start) to code(layer.startTime.toDouble()), text.getString(R.string.timing_end) to code(layer.endTime + 1.0),
        text.getString(R.string.mediainfo_duration) to code(span).let { if (view.state.settings.lengthInFrames) text.getString(R.string.timing_length_frames, it, TimelineMath.nearestFrame(span.toFloat(), fps)) else it }, text.getString(R.string.timing_in) to code(inMs),
        text.getString(R.string.timing_out) to code(outMs), text.getString(R.string.timing_change) to code(span - (base.endTime + 1 - base.startTime), sign = true),
    )
}

@Composable
private fun TimingStrip(view: TimelineView) {
    val cells = timingCells(view, app.absentmotion.platform.LocalContext.current).ifEmpty { return }
    val label = TextStyle(color = Am.OnDarkDim, fontSize = 12.sp)
    val value = TextStyle(color = Am.OnDark, fontSize = 12.sp, fontFeatureSettings = "tnum")
    androidx.compose.foundation.layout.Row(
        Modifier.zIndex(3f).fillMaxWidth().height(RulerHeight).background(Am.TimelineBg).padding(horizontal = 12.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (column in 0 until 3) androidx.compose.foundation.layout.Column {
            for (line in 0 until 2) {
                val (name, text) = cells[line * 3 + column]
                androidx.compose.foundation.layout.Row {
                    Text(name, style = label, maxLines = 1)
                    Text(text, style = value, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun TimelineSurface(view: TimelineView, modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    val cursor = if (!false) Modifier else if (view.resizeHover) Modifier.resizeCursor() else Modifier.pointerHoverIcon(if (view.handHover) PointerIcon.Hand else PointerIcon.Default)
    Box(modifier.then(cursor), content = content)
}

@Composable
private fun DesktopTimelineMenu(view: TimelineView) {
    var stretch by remember { mutableStateOf<Set<Long>?>(null) }
    var styleAt by remember { mutableStateOf<Offset?>(null) }
    val scope = rememberCoroutineScope()
    stretch?.let { StretchSheet(view.state, it) { stretch = null } }
    styleAt?.let { p ->
        PasteStylePopup(
            state = view.state,
            position = object : androidx.compose.ui.window.PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: androidx.compose.ui.unit.IntRect,
                    windowSize: androidx.compose.ui.unit.IntSize,
                    layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                    popupContentSize: androidx.compose.ui.unit.IntSize,
                ) = androidx.compose.ui.unit.IntOffset(
                    p.x.roundToInt().coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width)),
                    p.y.roundToInt().coerceIn(0, maxOf(0, windowSize.height - popupContentSize.height)),
                )
            },
        ) { styleAt = null }
    }
    val at = view.menuAt ?: return
    val state = view.state
    val context = androidx.compose.ui.platform.LocalContext.current
    val id = view.menuId
    val layer = id?.let { state.scene.layer(it) }
    val menuColors = MenuDefaults.itemColors(textColor = Am.OnDark, disabledTextColor = Am.OnDark.copy(alpha = 0.38f))
    Box(Modifier.placedAt { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }) {
        DropdownMenu(expanded = true, onDismissRequest = { view.menuAt = null }, containerColor = Am.Field) {
            fun close(action: () -> Unit) { view.menuAt = null; action() }
            if (id != null && view.menuOnKey) {
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.desk_key_copy_keyframes), fontSize = 14.sp) }, onClick = { close { state.copyKeyframes() } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.desk_key_paste_keyframes), fontSize = 14.sp) }, onClick = { close { state.pasteKeyframes() } })
                HorizontalDivider(color = Am.OnDark.copy(alpha = 0.12f))
            }
            if (id != null) {
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.timeline_cut), fontSize = 14.sp) }, onClick = { close { state.copySelected(); state.deleteChosen() } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.crash_copy), fontSize = 14.sp) }, onClick = { close { state.copySelected() } })
            }
            DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.action_paste), fontSize = 14.sp) }, enabled = state.canPaste, onClick = { close { state.pasteLayer() } })
            if (id != null) {
                val styleEnabled = state.canPasteStyle
                DropdownMenuItem(
                    colors = menuColors,
                    text = { Text(stringResource(R.string.menu_paste_style), fontSize = 14.sp) },
                    enabled = styleEnabled,
                    onClick = { close { styleToast(context, state.pasteStyleOnChosen()) } },
                    trailingIcon = {
                        Box(
                            Modifier.size(28.dp).testTag("timeline-paste-style-options")
                                .then(if (styleEnabled) Modifier.clickable(role = Role.Button) { close { styleAt = at } } else Modifier),
                            Alignment.Center,
                        ) {
                            Icon(
                                ChromeIcons.ChevronRight,
                                stringResource(R.string.style_options),
                                Modifier.size(16.dp),
                                tint = if (styleEnabled) Am.OnDarkDim else Am.OnDark.copy(alpha = 0.38f),
                            )
                        }
                    },
                )
            }
            if (id != null) {
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.home_duplicate), fontSize = 14.sp) }, onClick = { close { state.duplicateChosen() } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.timeline_split), fontSize = 14.sp) }, onClick = { close { state.split() } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.delete), fontSize = 14.sp) }, onClick = { close { state.deleteChosen() } })
                if (MultiSelect.active && MultiSelect.ids.size > 1) DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.structure_group), fontSize = 14.sp) }, onClick = { close { scope.launch { state.groupLayersCentred(MultiSelect.ids) } } })
                if (MultiSelect.active && MultiSelect.ids.size > 1) DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.multi_stretch_timing), fontSize = 14.sp) }, enabled = state.chosenLayers.any { it.endTime > it.startTime }, onClick = { close { state.playing = false; stretch = MultiSelect.ids } })
                if (layer?.isEditableGroup == true && !MultiSelect.active) DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.layer_tool_edit_group), fontSize = 14.sp) }, onClick = { close { state.enterGroup(id) } })
                if (layer?.isPlainGroup == true && !MultiSelect.active) DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.layer_tool_ungroup), fontSize = 14.sp) }, enabled = layer.canUngroup, onClick = { close { state.askUngroup() } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(if (layer?.hidden == true) R.string.a11y_show_layer else R.string.a11y_hide_layer), fontSize = 14.sp) }, onClick = { close { state.toggleHidden(id) } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.rename), fontSize = 14.sp) }, enabled = !MultiSelect.active, onClick = { close { view.renameId = id } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.timeline_bring_forward), fontSize = 14.sp) }, onClick = { close { state.edit { scene -> scene.reorder(id, (scene.layers.indexOfFirst { it.id == id } + 1).coerceAtMost(scene.layers.lastIndex)) } } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.timeline_send_backward), fontSize = 14.sp) }, onClick = { close { state.edit { scene -> scene.reorder(id, (scene.layers.indexOfFirst { it.id == id } - 1).coerceAtLeast(0)) } } })
                layer?.mediaFill?.takeIf { it.video && !MultiSelect.active }?.let { video ->
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val proxied = rememberProxied(video.uri)
                    DropdownMenuItem(colors = menuColors, text = { Text(stringResource(if (proxied) R.string.menu_remove_proxy else R.string.menu_create_proxy), fontSize = 14.sp) },
                        onClick = { close { toggleProxy(context, video.uri, proxied) } }, enabled = proxied || rememberProxyMakeable(video.uri))
                }
                if (layer?.soundUri != null && !MultiSelect.active) {
                    DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.beat_markers_title), fontSize = 14.sp) },
                        onClick = { close { state.playing = false; state.beatMarkersOpen = true } })
                    DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.beat_link), fontSize = 14.sp) },
                        onClick = { close { state.playing = false; state.beatLinkOpen = true } })
                    DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.midi_markers_title), fontSize = 14.sp) },
                        onClick = { close { state.playing = false; state.midiMarkersOpen = true } })
                }
                if (!MultiSelect.active) DropdownMenuItem(colors = menuColors, text = { Text(stringResource(if (state.soloActive(id)) R.string.layer_solo_off else R.string.layer_solo), fontSize = 14.sp) }, onClick = { close { state.toggleSolo(id) } })
            } else {
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.timeline_add_bookmark), fontSize = 14.sp) }, onClick = { close { if (state.scene.bookmarks.none { state.scene.frameAt(it) == state.frame }) state.toggleBookmark() } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.menu_remove_all_bookmarks), fontSize = 14.sp) }, enabled = state.scene.bookmarks.isNotEmpty(), onClick = { close { state.removeAllBookmarks() } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.menu_select_all_layers), fontSize = 14.sp) }, onClick = { close { state.selectAll() } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.menu_remove_empty_gaps), fontSize = 14.sp) }, enabled = state.hasEmptyGaps, onClick = { close { state.removeEmptyGaps() } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.range_set_in), fontSize = 14.sp) }, onClick = { close { state.setRangeIn() } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.range_set_out), fontSize = 14.sp) }, onClick = { close { state.setRangeOut() } })
                DropdownMenuItem(colors = menuColors, text = { Text(stringResource(R.string.range_clear), fontSize = 14.sp) }, enabled = app.absentmotion.export.ExportMarks.inMs != null || app.absentmotion.export.ExportMarks.outMs != null, onClick = { close { state.clearRange() } })
            }
        }
    }
}

internal fun Modifier.placedAt(offset: androidx.compose.ui.unit.Density.() -> IntOffset): Modifier =
    fillMaxSize().wrapContentSize(AbsoluteAlignment.TopLeft).absoluteOffset(offset)

@Composable
private fun LockMenu(view: TimelineView) {
    val (ids, at) = view.lockMenu ?: return
    val current = ids.map { view.state.scene.layer(it)?.node?.get("lock") }.distinct().singleOrNull()
    val colors = MenuDefaults.itemColors(textColor = Am.OnDark)
    Box(Modifier.placedAt { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }) {
        DropdownMenu(expanded = true, onDismissRequest = { view.lockMenu = null }, containerColor = Am.Field) {
            listOf("all" to R.string.layer_lock, "timing" to R.string.layer_lock_timing, null to R.string.layer_unlock).forEach { (lock, label) ->
                DropdownMenuItem(text = { Text(stringResource(label), fontSize = 14.sp) }, trailingIcon = { if (current == lock) Text("✓", color = Am.Accent) }, colors = colors, onClick = { view.lockMenu = null; view.setLock(ids, lock) })
            }
        }
    }
}

internal val MarkColours = listOf("#ffff3b30", "#ffff9500", "#ffffcc00", "#ff34c759", "#ff0a84ff", "#ffaf52de")

@Composable
private fun MarkSheet(view: TimelineView) {
    val t = view.markEdit ?: return
    val state = view.state
    val mark = state.scene.bookmarkMarks.firstOrNull { it.t == t }
    if (mark == null) { view.markEdit = null; return }
    var name by remember(t) { mutableStateOf(mark.name) }
    var colour by remember(t) { mutableStateOf(mark.colour) }
    val focus = remember(t) { FocusRequester() }
    fun save() {
        state.setBookmark(t, name, colour)
        view.markEdit = null
    }
    AppDialog(
        onDismissRequest = { view.markEdit = null },
        title = { Text(stringResource(R.string.timeline_marker)) },
        text = {
            Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(name, { name = it.take(40) }, Modifier.focusRequester(focus), singleLine = true, label = { Text(stringResource(R.string.timeline_marker_name)) }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { save() }))
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                    for (choice in listOf<String?>(null) + MarkColours) {
                        val fill = choice?.let { Color(parseColor(it) ?: 0) } ?: BookmarkColor.copy(alpha = BOOKMARK_ALPHA)
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(fill).border(if (choice == colour) 3.dp else 1.dp, if (choice == colour) Am.OnDark else Am.OnDark.copy(alpha = 0.3f), CircleShape)
                                .clickable { colour = choice },
                        )
                    }
                }
            }
        },
        confirmButton = { DialogPill(stringResource(R.string.ok)) { save() } },
        dismissButton = { DialogPill(stringResource(R.string.delete), primary = false) { state.removeBookmark(t); view.markEdit = null } },
    )
}

@Composable
private fun DesktopTimelineRename(view: TimelineView) {
    val id = view.renameId ?: return
    val layer = view.state.scene.layer(id) ?: return
    var name by remember(id) { mutableStateOf(layer.label) }
    val focus = remember(id) { FocusRequester() }
    fun confirm() {
        if (name.trim() != layer.label) view.state.renameLayer(id, name.trim())
        view.renameId = null
    }
    AppDialog(
        onDismissRequest = { view.renameId = null },
        title = { Text(stringResource(R.string.rename)) },
        text = {
            OutlinedTextField(name, { name = it }, Modifier.focusRequester(focus), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { confirm() }))
            LaunchedEffect(id) { focus.requestFocus() }
        },
        confirmButton = { DialogPill(stringResource(R.string.ok), enabled = name.isNotBlank()) { confirm() } },
        dismissButton = { DialogPill(stringResource(R.string.cancel), primary = false) { view.renameId = null } },
    )
}

@Composable
private fun RowSemantics(view: TimelineView) {
    val rows by remember(view) { derivedStateOf { view.visibleRows() } }
    val select = stringResource(R.string.a11y_select_layer)
    val hide = stringResource(R.string.a11y_hide_layer)
    val show = stringResource(R.string.a11y_show_layer)
    val hidden = stringResource(R.string.a11y_layer_hidden)
    val lock = stringResource(R.string.layer_lock)
    val unlock = stringResource(R.string.layer_unlock)
    val locked = stringResource(R.string.a11y_layer_locked)
    val timingLocked = stringResource(R.string.a11y_layer_timing_locked)
    Box(Modifier.fillMaxSize().padding(top = RulerHeight).clipToBounds()) {
        for (row in rows) {
            val layer = view.layerAt(row) ?: continue
            key(layer.id) {
                val chosen = layer.id == view.state.selectedId || layer.id in MultiSelect.ids
                Box(Modifier.offset { IntOffset(0, (view.rowTop(row) - view.rulerH).roundToInt()) }.fillMaxWidth().height(TrackHeight).semantics {
                    contentDescription = layer.shownName()
                    selected = chosen
                    listOfNotNull(hidden.takeIf { layer.hidden }, if (layer.locked) locked else timingLocked.takeIf { layer.timingLocked }).takeIf { it.isNotEmpty() }?.let { stateDescription = it.joinToString(", ") }
                    onClick(select) { view.tap(Hit.Header(layer.id)); true }
                    customActions = if (view.state.lookOnly) emptyList() else listOf(
                        CustomAccessibilityAction(if (layer.hidden) show else hide) { view.state.toggleHidden(layer.id); true },
                        CustomAccessibilityAction(if (layer.node["lock"] == null) lock else unlock) { view.state.toggleLock(layer.id); true },
                    )
                })
            }
        }
    }
}

@Composable
private fun TrackSemantics(view: TimelineView) {
    val rows by remember(view) { derivedStateOf { view.visibleRows() } }
    val clips by remember(view) { derivedStateOf { view.visibleRows().flatMap { row -> buildList { view.eachClip(row, ThinClip) { add(row to it.id) } } } } }
    val select = stringResource(R.string.a11y_select_layer)
    val hide = stringResource(R.string.a11y_hide_layer)
    val show = stringResource(R.string.a11y_show_layer)
    val hidden = stringResource(R.string.a11y_layer_hidden)
    val lock = stringResource(R.string.layer_lock)
    val unlock = stringResource(R.string.layer_unlock)
    val locked = stringResource(R.string.a11y_layer_locked)
    val timingLocked = stringResource(R.string.a11y_layer_timing_locked)
    val still = view.state.lookOnly
    fun place(bounds: () -> Rect) = Modifier.layout { measurable, _ ->
        val at = if (view.state.playing) Snapshot.withoutReadObservation(bounds) else bounds()
        val placeable = measurable.measure(Constraints.fixed(at.width.roundToInt().coerceAtLeast(0), at.height.roundToInt()))
        layout(0, 0) { placeable.place(at.left.roundToInt(), (at.top - view.rulerH).roundToInt()) }
    }
    Box(Modifier.fillMaxSize().padding(top = RulerHeight).clipToBounds()) {
        for (row in rows) {
            val layers = view.layersAt(row)
            val head = layers.firstOrNull() ?: continue
            key("track", row) {
                val away = layers.all { it.hidden }
                val shut = layers.all { it.node["lock"] != null }
                Box(place { Rect(0f, view.rowTop(row), view.headerWidth, view.rowTop(row) + view.rowH) }.semantics {
                    contentDescription = view.trackName(row)
                    selected = view.trackChosen(row)
                    listOfNotNull(hidden.takeIf { away }, locked.takeIf { shut }).takeIf { it.isNotEmpty() }?.let { stateDescription = it.joinToString(", ") }
                    onClick(select) { view.tap(Hit.Track(row)); true }
                    customActions = if (still) emptyList() else listOf(
                        CustomAccessibilityAction(if (away) show else hide) { view.toggleHidden(head.id); true },
                        CustomAccessibilityAction(if (shut) unlock else lock) { view.toggleLock(head.id); true },
                    )
                })
            }
        }
        for ((row, id) in clips) {
            val layer = view.state.scene.layer(id) ?: continue
            key(id) {
                Box(place { view.clipRect(row, layer) }.semantics {
                    contentDescription = layer.shownName()
                    selected = view.chosen(id)
                    listOfNotNull(hidden.takeIf { layer.hidden }, if (layer.locked) locked else timingLocked.takeIf { layer.timingLocked }).takeIf { it.isNotEmpty() }?.let { stateDescription = it.joinToString(", ") }
                    onClick(select) { view.tap(Hit.Bar(id)); true }
                    customActions = if (still) emptyList() else listOf(
                        CustomAccessibilityAction(if (layer.hidden) show else hide) { view.state.toggleHidden(id); true },
                        CustomAccessibilityAction(if (layer.node["lock"] == null) lock else unlock) { view.state.toggleLock(id); true },
                    )
                })
            }
        }
    }
}

@Composable
private fun HeaderPictures(view: TimelineView, drawLift: DrawScope.() -> Unit) {
    val rows by remember(view) { derivedStateOf { view.visibleRows() } }
    Box(Modifier.fillMaxSize().padding(top = RulerHeight).clipToBounds()) {
        for (row in rows) {
            val layer = view.layerAt(row)
            if (layer != null) {
                key(layer.id) {
                    val tracks = view.tracks
                    val clips = view.layersAt(row)
                    val hidden = clips.all { it.hidden }
                    val lifted = tracks == null && layer.id == view.liftId
                    if (false) {
                        val eyeLabel = stringResource(if (hidden) R.string.a11y_show_layer else R.string.a11y_hide_layer)
                        Box(Modifier.offset { IntOffset(0, (view.rowTop(row) - view.rulerH).roundToInt()) }) {
                            app.absentmotion.platform.Hint(eyeLabel) { Box(Modifier.size(28.dp).pointerHoverIcon(PointerIcon.Hand)) }
                        }
                        val lockLabel = stringResource(if (clips.any { it.node["lock"] == null }) R.string.layer_lock else R.string.layer_unlock)
                        if (lockReveal > 0.5f) Box(Modifier.offset { IntOffset(EyeZone.roundToPx(), (view.rowTop(row) - view.rulerH).roundToInt()) }) {
                            app.absentmotion.platform.Hint(lockLabel) { Box(Modifier.size(LockZone, 28.dp).pointerHoverIcon(PointerIcon.Hand)) }
                        }
                    }
                    LayerThumbnail(
                        layer, view.state.engine,
                        Modifier
                            .zIndex(if (lifted) 2f else 0f)
                            .offset {
                                val top = (if (tracks == null) view.shownTop(row, layer.id) else view.rowTop(row)) - view.rulerH + (TrackHeight - ThumbSize).toPx() / 2
                                IntOffset(ThumbLeft.roundToPx(), top.roundToInt())
                            }
                            .then(if (lifted && !false) Modifier.graphicsLayer {
                                val grow = 1 + (CLIP_LIFT - 1) * view.liftAmount
                                scaleX = grow
                                scaleY = grow
                                transformOrigin = TransformOrigin((view.size.width / 2f - ThumbLeft.toPx()) / ThumbSize.toPx(), 0.5f)
                            } else Modifier)
                            .size(ThumbSize)
                            .then(if (layer.usesMissing(view.state.missingMedia)) Modifier.drawWithContent {
                                drawContent()
                                drawRect(Color.Black, alpha = 0.5f)
                                drawNoEntry(center, size.minDimension * 0.28f)
                            } else Modifier)
                            .alpha(if (hidden) HIDDEN_ALPHA else 1f),
                    )
                }
            }
        }
        if (view.liftId != null && !false && view.tracks == null) Box(Modifier.fillMaxSize().zIndex(1f).drawBehind(drawLift))
    }
}

