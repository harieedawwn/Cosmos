package app.absentmotion.ui.cosmos

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.absentmotion.R
import app.absentmotion.library.AppSettings
import app.absentmotion.library.ProjectInfo
import app.absentmotion.library.ProjectStore
import app.absentmotion.model.Scene
import app.absentmotion.model.withTracksTimeline
import app.absentmotion.ui.home.discard
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosMotion
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Cosmos Home: one piece of silk turned over at the corner, plus one horizontal row of projects.
 * Layout matches docs/ref/mock/mock.html (360 x 800 dp, scaled proportionally to column width <= 420 dp).
 */
@Composable
fun CosmosHomeScreen(
    store: ProjectStore,
    settings: AppSettings,
    onOpen: (String) -> Unit,
    onNewEditFromMedia: (List<Uri>) -> Unit = {},
    onExportFile: (String) -> Unit = {},
    onOpenDamaged: (String) -> Unit = {},
    changes: Int = 0,
    initialEffectSheet: Boolean = false,
    initialSettings: Boolean = false,
    animateSheets: Boolean = true,
    initialProjects: List<ProjectInfo>? = null,
    initialThumbs: Map<String, ImageBitmap> = emptyMap(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val light = Am.CosmosLight
    var projects by remember { mutableStateOf(initialProjects.orEmpty()) }
    var version by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(initialSettings) }
    var showEffectSheet by remember { mutableStateOf(initialEffectSheet) }
    var menuFor by remember { mutableStateOf<ProjectInfo?>(null) }
    var renameFor by remember { mutableStateOf<ProjectInfo?>(null) }
    var damagedFor by remember { mutableStateOf<ProjectInfo?>(null) }
    val thumbCache = remember {
        mutableStateMapOf<String, Pair<Long, ImageBitmap>>().apply {
            initialThumbs.forEach { (id, bmp) -> put(id, -1L to bmp) }
        }
    }

    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val replayed = remember { booleanArrayOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    val stamp = remember { longArrayOf(store.folderStamp()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (replayed[0]) replayed[0] = false
        else {
            val now = store.folderStamp()
            if (now != stamp[0]) { stamp[0] = now; version++ }
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { runCatching { store.purgeTrash(context.getExternalFilesDir(null)?.resolve("ai")) } }
    }
    LaunchedEffect(version, changes) {
        if (initialProjects != null && version == 0 && changes == 0) return@LaunchedEffect
        projects = withContext(Dispatchers.IO) {
            store.list(includeDamaged = true)
                .filterNot { it.isElement }
                .sortedByDescending { it.modified }
        }
        stamp[0] = store.folderStamp()
    }

    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(30),
    ) { uris ->
        if (uris.isNotEmpty()) onNewEditFromMedia(uris)
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val masks = rememberSilkPressMasks()
    val animEnabled = animateSheets && app.absentmotion.ui.theme.cosmosAnimationsEnabled()
    var pressedSide by remember { mutableStateOf<CosmosSide?>(null) }
    val pressAlpha = remember { Animatable(0f) }

    CosmosLightColumn { colWidth ->
        val s = colWidth.value / CosmosRefWidthDp
        val silkH = (colWidth.value * SilkMask.ASPECT).dp
        val topHeaderY = maxOf((42f * s).dp, statusTop + 8.dp)

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
        ) {
            Box(Modifier.fillMaxWidth().height(silkH)) {
                Image(
                    painter = painterResource(R.drawable.silk_home),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(animEnabled) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val hit = SilkMask.sideAt(down.position.x / w, down.position.y / h) ?: return@awaitEachGesture
                                pressedSide = hit
                                scope.launch {
                                    if (animEnabled) pressAlpha.animateTo(1f, CosmosMotion.silkPress())
                                    else pressAlpha.snapTo(1f)
                                }
                                var stillInside = true
                                var cancelled = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    val moved = (change.position - down.position).getDistance()
                                    if (moved > viewConfiguration.touchSlop) {
                                        cancelled = true
                                        break
                                    }
                                    stillInside = SilkMask.sideAt(change.position.x / w, change.position.y / h) == hit
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                }
                                scope.launch {
                                    if (animEnabled) pressAlpha.animateTo(0f, CosmosMotion.silkPress())
                                    else pressAlpha.snapTo(0f)
                                    pressedSide = null
                                }
                                if (!cancelled && stillInside) {
                                    if (hit == CosmosSide.Effect) showEffectSheet = true
                                    else mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                }
                            }
                        },
                )

                val activeSide = pressedSide
                if (activeSide != null && masks != null) {
                    Image(
                        bitmap = masks.forSide(activeSide),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = pressAlpha.value * CosmosMotion.SilkPressAlpha },
                    )
                }

                Text(
                    text = stringResource(R.string.cosmos_name),
                    color = light.onSilk,
                    style = CosmosType.Section,
                    modifier = Modifier.offset(x = (22f * s).dp, y = topHeaderY),
                )

                val settingsDesc = stringResource(R.string.cosmos_settings)
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = -(9f * s).dp, y = topHeaderY - 11.dp)
                        .size(CosmosTouchSize)
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { showSettings = true }
                        .semantics { contentDescription = settingsDesc },
                    contentAlignment = Alignment.Center,
                ) {
                    CosmosSettingsIcon(light.onSilk)
                }

                val extraScale = (androidx.compose.ui.platform.LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
                val fxShift = (extraScale * 22f).dp
                val videoShift = (extraScale * 38f).dp
                Text(
                    text = stringResource(R.string.cosmos_effect),
                    color = light.onSilk,
                    style = CosmosType.SilkLabel,
                    modifier = Modifier.offset(x = (182f * s).dp - fxShift * 0.35f, y = (166f * s).dp - fxShift),
                )
                Text(
                    text = stringResource(R.string.cosmos_video),
                    color = light.onSilk,
                    style = CosmosType.SilkLabel,
                    modifier = Modifier.offset(x = (22f * s).dp, y = (280f * s).dp - videoShift),
                )
            }

            if (projects.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.cosmos_projects),
                    color = light.ink,
                    style = CosmosType.Section,
                    modifier = Modifier.padding(horizontal = CosmosSideMargin),
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = CosmosSideMargin),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(projects, key = { it.id }) { info ->
                        CosmosProjectCard(
                            info = info,
                            version = version,
                            cache = thumbCache,
                            onClick = { if (info.damaged) damagedFor = info else onOpen(info.id) },
                            onLongClick = { if (info.damaged) damagedFor = info else menuFor = info },
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
        }

        if (showEffectSheet) {
            NewEffectSheet(
                onDismiss = { showEffectSheet = false },
                onCreate = { w, h ->
                    showEffectSheet = false
                    scope.launch {
                        val title = defaultEffectTitle(projects.size + 1)
                        val scene = Scene.create(title, w, h, 60, 0xFF000000.toInt()).withTracksTimeline(false)
                        val id = withContext(Dispatchers.IO) { runCatching { store.create(scene) }.getOrNull() }
                        if (id != null) {
                            version++
                            onOpen(id)
                        }
                    }
                },
                animate = animEnabled,
            )
        }

        menuFor?.let { target ->
            CosmosActionSheet(
                title = target.title,
                actions = listOf(
                    stringResource(R.string.rename) to { menuFor = null; renameFor = target },
                    stringResource(R.string.home_duplicate) to {
                        menuFor = null
                        scope.launch {
                            withContext(Dispatchers.IO) { runCatching { store.duplicate(target.id) } }
                            version++
                        }
                    },
                    stringResource(R.string.cosmos_export_file) to {
                        menuFor = null
                        onExportFile(target.id)
                    },
                    stringResource(R.string.delete) to {
                        menuFor = null
                        projects = projects.filter { it.id != target.id }
                        scope.launch { discard(context, store, setOf(target.id)); version++ }
                    },
                ),
                onDismiss = { menuFor = null },
            )
        }

        damagedFor?.let { target ->
            CosmosStateDialog(
                state = CosmosNoticeState.ProjectDamaged,
                dark = false,
                onAction = {
                    val id = target.id
                    damagedFor = null
                    onOpenDamaged(id)
                },
                secondaryLabel = stringResource(R.string.delete),
                onSecondary = {
                    damagedFor = null
                    projects = projects.filter { it.id != target.id }
                    scope.launch { discard(context, store, setOf(target.id)); version++ }
                },
                onDismiss = { damagedFor = null },
                animate = animEnabled,
            )
        }

        renameFor?.let { target ->
            CosmosRenameDialog(
                initialName = target.title,
                onDismiss = { renameFor = null },
                onConfirm = { newName ->
                    renameFor = null
                    val clean = newName.trim().ifEmpty { return@CosmosRenameDialog }
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            store.load(target.id)?.let { scene ->
                                runCatching { store.save(target.id, scene.withTitle(clean)) }
                            }
                        }
                        version++
                    }
                },
            )
        }

        if (showSettings) {
            CosmosSettingsScreen(
                settings = settings,
                onRestored = { version++ },
                onClose = { showSettings = false },
                animate = animEnabled,
            )
        }
    }
}

private fun defaultEffectTitle(index: Int): String = "Effect $index"

@Composable
private fun CosmosProjectCard(
    info: ProjectInfo,
    version: Int,
    cache: MutableMap<String, Pair<Long, ImageBitmap>>,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val light = Am.CosmosLight
    val cardW = projectCardWidthDp(info.width, info.height).dp
    val thumb = rememberProjectThumb(info, version, cache)
    Column(
        Modifier
            .width(cardW)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(light.thumbEmpty),
            contentAlignment = Alignment.Center,
        ) {
            if (info.damaged) {
                CosmosStateIcon(CosmosNoticeState.ProjectDamaged, light.soft)
            } else if (thumb != null) {
                Image(
                    bitmap = thumb,
                    contentDescription = info.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = info.title.ifBlank { stringResource(R.string.library_damaged_project) },
            color = if (info.damaged) light.soft else light.ink,
            style = CosmosType.Caption.copy(lineHeight = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp)),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (info.damaged) stringResource(R.string.cosmos_state_damaged_action) else formatShortDuration(info.durationMs),
            color = if (info.damaged) light.link else light.soft,
            style = CosmosType.DetailNum.copy(lineHeight = androidx.compose.ui.unit.TextUnit(15f, androidx.compose.ui.unit.TextUnitType.Sp)),
            maxLines = 1,
        )
    }
}

@Composable
private fun rememberProjectThumb(
    info: ProjectInfo,
    version: Int,
    cache: MutableMap<String, Pair<Long, ImageBitmap>>,
): ImageBitmap? {
    val file: File? = info.thumbnail
    return produceState(cache[info.id]?.second, info.id, info.modified, file, version) {
        if (file == null) {
            value = null
            return@produceState
        }
        val stamp = withContext(Dispatchers.IO) { file.lastModified() }
        cache[info.id]?.takeIf { it.first == stamp }?.let { value = it.second; return@produceState }
        val decoded = withContext(Dispatchers.IO) { app.absentmotion.ui.home.decodeThumbnail(file, 512) }
        if (decoded != null) {
            cache[info.id] = stamp to decoded
            value = decoded
        } else {
            cache.remove(info.id)
            value = null
        }
    }.value
}

@Composable
internal fun CosmosActionSheet(
    title: String,
    actions: List<Pair<String, () -> Unit>>,
    onDismiss: () -> Unit,
) {
    val light = Am.CosmosLight
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = CosmosMaxColumnWidth)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(light.ground)
                .clickable(remember { MutableInteractionSource() }, null) {}
                .navigationBarsPadding()
                .padding(horizontal = CosmosSideMargin, vertical = 20.dp),
        ) {
            Text(title, color = light.soft, style = CosmosType.Caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(12.dp))
            actions.forEach { (label, onClick) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clickable(role = Role.Button, onClick = onClick),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, color = light.ink, style = CosmosType.Row)
                }
            }
        }
    }
}

@Composable
private fun CosmosRenameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val light = Am.CosmosLight
    var name by remember { mutableStateOf(initialName) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
        )
        Column(
            Modifier
                .padding(horizontal = CosmosSideMargin)
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(light.ground)
                .clickable(remember { MutableInteractionSource() }, null) {}
                .padding(CosmosSideMargin),
        ) {
            Text(stringResource(R.string.rename), color = light.ink, style = CosmosType.Section)
            Spacer(Modifier.height(16.dp))
            BasicTextField(
                value = name,
                onValueChange = { name = it.take(80) },
                singleLine = true,
                textStyle = CosmosType.Row.copy(color = light.ink),
                cursorBrush = SolidColor(light.link),
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawLine(
                            light.line,
                            androidx.compose.ui.geometry.Offset(0f, size.height),
                            androidx.compose.ui.geometry.Offset(size.width, size.height),
                            1.dp.toPx(),
                        )
                    }
                    .padding(vertical = 8.dp),
            )
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                Box(
                    Modifier
                        .heightIn(min = 44.dp)
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.cancel), color = light.soft, style = CosmosType.Tab)
                }
                Box(
                    Modifier
                        .heightIn(min = 44.dp)
                        .clickable(role = Role.Button) { onConfirm(name) }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.cosmos_save), color = light.link, style = CosmosType.Section)
                }
            }
        }
    }
}
