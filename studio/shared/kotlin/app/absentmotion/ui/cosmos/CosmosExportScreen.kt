package app.absentmotion.ui.cosmos

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.engine.EngineThread
import app.absentmotion.export.DeviceCapabilities
import app.absentmotion.export.ExportKind
import app.absentmotion.export.ExportSizes
import app.absentmotion.export.ExportTimes
import app.absentmotion.export.exportSize
import app.absentmotion.library.AppSettings
import app.absentmotion.model.Scene
import app.absentmotion.platform.BackHandler
import app.absentmotion.platform.LocalContext
import app.absentmotion.platform.shareExport
import app.absentmotion.ui.export.Phase
import app.absentmotion.ui.export.rememberExportSession
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosMotion
import app.absentmotion.ui.theme.CosmosType
import app.absentmotion.ui.theme.cosmosAnimationsEnabled
import app.absentmotion.ui.theme.cosmosScreenEnter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Cosmos Save Video screen matching docs/ref/mock/mock.html in three states:
 * Idle (1080p default, 4K, expandable Tự chọn), Running (thin line + ETA + Hủy), Done (Xem + Gửi).
 */
@Composable
internal fun CosmosExportScreen(
    fullScene: Scene,
    frame: Int,
    engine: EngineThread,
    appSettings: AppSettings,
    fromProjectList: Boolean,
    initialKind: ExportKind = ExportKind.Video,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val session = rememberExportSession(fullScene, frame, engine, appSettings, fromProjectList)
    val ui = session.ui
    LaunchedEffect(initialKind) {
        ui.kind = initialKind
        if (initialKind == ExportKind.Video) {
            val current = session.settings.getValue(ExportKind.Video)
            if (current.shortSide != 1080 && current.shortSide != 2160) {
                session.settings[ExportKind.Video] = current.copy(shortSide = 1080)
            }
        }
    }

    var customOpen by remember { mutableStateOf(false) }
    val caps = remember { DeviceCapabilities.of(context) }
    val report by caps.report.collectAsState()
    val sizes = remember { ExportSizes(context) }
    val times = remember { ExportTimes(context) }
    val preview by produceState<ImageBitmap?>(null, fullScene, frame) {
        value = withContext(Dispatchers.IO) {
            val temp = File(context.cacheDir, "cosmos-export-preview-${System.nanoTime()}.png")
            try {
                val longSide = maxOf(fullScene.width, fullScene.height, 1)
                val w = (512 * fullScene.width / longSide).coerceAtLeast(1)
                val h = (512 * fullScene.height / longSide).coerceAtLeast(1)
                if (engine.stillPng(fullScene, fullScene.frameStart(frame), w, h, temp)) {
                    app.absentmotion.ui.home.decodeThumbnail(temp, 512)
                } else null
            } finally {
                temp.delete()
            }
        }
    }

    val phase = ui.phase
    val view = androidx.compose.ui.platform.LocalView.current
    val running = phase is Phase.Running
    CosmosLightBarsEffect()
    androidx.compose.runtime.DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(phase) {
        if (phase is Phase.Done && phase.staged != null && !phase.saved && !ui.saving) {
            session.saveStaged(phase)
        }
    }

    BackHandler {
        when (phase) {
            is Phase.Running -> phase.job.cancel()
            else -> onClose()
        }
    }

    val videoSettings = session.settings.getValue(ExportKind.Video)
    val est1080 = remember(session.scene, videoSettings.fps, videoSettings.quality, session.hasAudio, report) {
        cosmosEstimatePreset(session.scene, videoSettings, 1080, session.hasAudio, sizes, times) { w, h ->
            report?.bitrates(videoSettings.copy(shortSide = 1080), w, h)
        }
    }
    val est4k = remember(session.scene, videoSettings.fps, videoSettings.quality, session.hasAudio, report) {
        cosmosEstimatePreset(session.scene, videoSettings, 2160, session.hasAudio, sizes, times) { w, h ->
            report?.bitrates(videoSettings.copy(shortSide = 2160), w, h)
        }
    }
    val estCustom = remember(session.scene, videoSettings, session.hasAudio, report) {
        val (w, h) = exportSize(session.scene, videoSettings.shortSide, even = true)
        val key = ExportSizes.key(ExportKind.Video, videoSettings, sampled = false)
        val ratio = key?.let { sizes.ratio(it) } ?: 1.0
        cosmosEstimateBytes(session.scene, videoSettings, session.hasAudio, report?.bitrates(videoSettings, w, h), ratio)
    }

    val secondsLeft by produceState<Int?>(null, phase) {
        value = null
        if (phase is Phase.Running) {
            while (true) {
                value = phase.clock.secondsLeft()
                delay(250)
            }
        }
    }

    val uiState = when (phase) {
        is Phase.Idle -> CosmosExportUiState.Idle(
            selectedShortSide = videoSettings.shortSide,
            fps = videoSettings.fps,
            quality = videoSettings.quality,
            customOpen = customOpen,
            row1080Subtitle = cosmosSizeTimeLine(est1080.first, est1080.second),
            row4kSubtitle = cosmosSizeTimeLine(est4k.first, est4k.second),
            customSubtitle = cosmosFormatBytes(estCustom),
        )
        is Phase.Running -> CosmosExportUiState.Running(
            progress = phase.progress,
            secondsLeft = secondsLeft,
        )
        is Phase.Done -> CosmosExportUiState.Done(
            where = phase.result.where,
            canView = phase.result.uris.isNotEmpty(),
            canSend = phase.result.uris.isNotEmpty(),
        )
    }

    val (frameW, frameH) = remember(fullScene.width, fullScene.height) {
        previewFrameSizeDp(fullScene.width, fullScene.height)
    }

    CosmosExportContent(
        title = stringResource(if (initialKind == ExportKind.Package) R.string.cosmos_export_file_title else R.string.cosmos_save_video),
        preview = preview,
        previewWidthDp = frameW,
        previewHeightDp = frameH,
        isPackage = initialKind == ExportKind.Package,
        state = uiState,
        onBack = {
            if (phase is Phase.Running) phase.job.cancel()
            onClose()
        },
        onSelectPreset = { shortSide ->
            customOpen = false
            session.settings[ExportKind.Video] = videoSettings.copy(shortSide = shortSide)
        },
        onToggleCustom = { customOpen = !customOpen },
        onChangeShortSide = { side -> session.settings[ExportKind.Video] = videoSettings.copy(shortSide = side) },
        onChangeFps = { fps -> session.settings[ExportKind.Video] = videoSettings.copy(fps = fps) },
        onChangeQuality = { q -> session.settings[ExportKind.Video] = videoSettings.copy(quality = q, bitrate = 0) },
        onStart = session.start,
        onCancel = { (phase as? Phase.Running)?.job?.cancel() },
        onView = {
            val done = phase as? Phase.Done ?: return@CosmosExportContent
            val uri = done.result.uris.firstOrNull() ?: return@CosmosExportContent
            openExportedMedia(context, uri, done.result.mime)
        },
        onSend = {
            val done = phase as? Phase.Done ?: return@CosmosExportContent
            shareExport(context, done.result)
        },
    )

    val scope = androidx.compose.runtime.rememberCoroutineScope()
    ui.failure?.let { f ->
        val notice = when (f.title) {
            R.string.export_storage_title -> CosmosNoticeState.StorageFull
            R.string.export_missing_title -> CosmosNoticeState.VideoMissing
            else -> CosmosNoticeState.SaveFailed
        }
        CosmosStateDialog(
            state = notice,
            dark = false,
            onAction = {
                ui.failure = null
                when (notice) {
                    CosmosNoticeState.StorageFull -> scope.launch {
                        withContext(Dispatchers.IO) {
                            context.cacheDir.listFiles().orEmpty().forEach { runCatching { it.deleteRecursively() } }
                            app.absentmotion.media.VideoProxies.clear(context)
                        }
                    }
                    CosmosNoticeState.VideoMissing -> f.proceed?.invoke() ?: onClose()
                    else -> f.proceed?.invoke() ?: session.start()
                }
            },
            secondaryLabel = if (f.proceed != null || notice == CosmosNoticeState.StorageFull) stringResource(R.string.cancel) else null,
            onSecondary = if (f.proceed != null || notice == CosmosNoticeState.StorageFull) { { ui.failure = null } } else null,
            onDismiss = { ui.failure = null },
        )
    }
}

/** Pure stateless renderer for CosmosExportScreen so ScreenPictures can capture all 3 states. */
@Composable
internal fun CosmosExportContent(
    title: String,
    preview: ImageBitmap?,
    previewWidthDp: Float,
    previewHeightDp: Float,
    isPackage: Boolean,
    state: CosmosExportUiState,
    onBack: () -> Unit,
    onSelectPreset: (Int) -> Unit = {},
    onToggleCustom: () -> Unit = {},
    onChangeShortSide: (Int) -> Unit = {},
    onChangeFps: (Int) -> Unit = {},
    onChangeQuality: (Float) -> Unit = {},
    onStart: () -> Unit = {},
    onCancel: () -> Unit = {},
    onView: () -> Unit = {},
    onSend: () -> Unit = {},
    animate: Boolean = true,
) {
    val light = Am.CosmosLight
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val backTop = maxOf(29.dp, statusTop + 2.dp)
    val previewTop = maxOf(84.dp, statusTop + 50.dp)

    val animEnabled = animate && cosmosAnimationsEnabled()
    CosmosLightColumn(Modifier.cosmosScreenEnter(animEnabled)) {
        Box(Modifier.fillMaxSize()) {
            CosmosBackButton(
                description = stringResource(R.string.home_back),
                onClick = onBack,
                modifier = Modifier.offset(x = 3.dp, y = backTop),
            )

            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding(),
            ) {
                Spacer(Modifier.height(previewTop))
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(previewWidthDp.dp, previewHeightDp.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(light.thumbEmpty),
                ) {
                    if (preview != null) {
                        Image(
                            bitmap = preview,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Spacer(Modifier.height(36.dp))

                Column(Modifier.fillMaxWidth().padding(horizontal = CosmosSideMargin)) {
                    val heading = when (state) {
                        is CosmosExportUiState.Done -> stringResource(R.string.cosmos_saved)
                        else -> title
                    }
                    Text(heading, color = light.ink, style = CosmosType.Title)
                    Spacer(Modifier.height(16.dp))

                    when (state) {
                        is CosmosExportUiState.Idle -> {
                            if (!isPackage) {
                                val pick1080 = !state.customOpen && state.selectedShortSide == 1080
                                val pick4k = !state.customOpen && state.selectedShortSide == 2160
                                ExportPresetRow("1080p", state.row1080Subtitle, pick1080) { onSelectPreset(1080) }
                                Spacer(Modifier.height(8.dp))
                                ExportPresetRow("4K", state.row4kSubtitle, pick4k) { onSelectPreset(2160) }
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onToggleCustom),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(R.string.cosmos_custom),
                                        color = if (state.customOpen) light.ink else light.soft,
                                        style = CosmosType.Tab,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (state.customOpen) {
                                        Text(state.customSubtitle, color = light.soft, style = CosmosType.DetailNum)
                                    }
                                }
                                if (animEnabled) {
                                    AnimatedVisibility(
                                        visible = state.customOpen,
                                        enter = expandVertically(CosmosMotion.silk(CosmosMotion.TrayOpenMs)) + fadeIn(CosmosMotion.silk(CosmosMotion.TrayContentMs)),
                                        exit = shrinkVertically(CosmosMotion.silk(CosmosMotion.TrayCloseMs)) + fadeOut(CosmosMotion.silk(CosmosMotion.TrayCloseMs)),
                                    ) {
                                        ExportCustomControls(
                                            shortSide = state.selectedShortSide,
                                            fps = state.fps,
                                            quality = state.quality,
                                            onShortSide = onChangeShortSide,
                                            onFps = onChangeFps,
                                            onQuality = onChangeQuality,
                                        )
                                    }
                                } else if (state.customOpen) {
                                    ExportCustomControls(
                                        shortSide = state.selectedShortSide,
                                        fps = state.fps,
                                        quality = state.quality,
                                        onShortSide = onChangeShortSide,
                                        onFps = onChangeFps,
                                        onQuality = onChangeQuality,
                                    )
                                }
                            } else {
                                Text(state.customSubtitle, color = light.soft, style = CosmosType.DetailNum)
                            }
                        }
                        is CosmosExportUiState.Running -> {
                            Spacer(Modifier.height(12.dp))
                            CosmosProgressLine(state.progress)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                cosmosRemainingText(state.secondsLeft),
                                color = light.soft,
                                style = CosmosType.DetailNum,
                            )
                        }
                        is CosmosExportUiState.Done -> {
                            if (state.where.isNotBlank()) {
                                Text(state.where, color = light.soft, style = CosmosType.Detail)
                            }
                        }
                    }
                    Spacer(Modifier.height(112.dp))
                }
            }

            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = CosmosSideMargin, end = CosmosSideMargin, bottom = 40.dp),
            ) {
                when (state) {
                    is CosmosExportUiState.Idle -> CosmosPrimaryButton(
                        label = stringResource(R.string.cosmos_save),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onStart,
                    )
                    is CosmosExportUiState.Running -> CosmosPrimaryButton(
                        label = stringResource(R.string.cancel),
                        outlined = true,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onCancel,
                    )
                    is CosmosExportUiState.Done -> Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CosmosPrimaryButton(
                            label = stringResource(R.string.cosmos_view),
                            enabled = state.canView,
                            modifier = Modifier.weight(1f),
                            onClick = onView,
                        )
                        CosmosPrimaryButton(
                            label = stringResource(R.string.cosmos_send),
                            outlined = true,
                            enabled = state.canSend,
                            modifier = Modifier.weight(1f),
                            onClick = onSend,
                        )
                    }
                }
            }
        }
    }
}
