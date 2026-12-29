package app.absentmotion.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.absentmotion.library.AppSettings
import app.absentmotion.library.PreviewQuality
import app.absentmotion.library.ProjectStore
import app.absentmotion.model.Scene
import app.absentmotion.model.withTracksTimeline
import app.absentmotion.ui.cosmos.CosmosExportContent
import app.absentmotion.ui.cosmos.CosmosExportUiState
import app.absentmotion.ui.cosmos.CosmosHomeScreen
import app.absentmotion.ui.cosmos.CosmosSettingsScreen
import app.absentmotion.ui.editor.LocalTablet
import app.absentmotion.ui.editor.LocalWide
import app.absentmotion.ui.theme.UiFontHost
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "vi-rVN-w360dp-h800dp-xhdpi")
class ScreenPictures {
    @get:Rule
    val compose = createComposeRule()

    private fun studioDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (cwd.name == "android") cwd.parentFile ?: cwd else cwd
    }

    private fun pictureFile(name: String): File =
        studioDir().resolve("build/pictures/$name").apply { parentFile?.mkdirs() }

    private fun mockThumb(name: String): File? =
        studioDir().parentFile?.resolve("docs/ref/mock/$name")?.takeIf { it.isFile }

    private fun loadMockBitmap(name: String): ImageBitmap? =
        mockThumb(name)?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() }

    private fun capture(name: String) {
        compose.waitForIdle()
        val out = pictureFile(name)
        compose.onRoot().captureRoboImage(
            filePath = out.absolutePath,
            roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record),
        )
        assertTrue("Expected rendered picture at ${out.absolutePath}", out.isFile && out.length() > 0L)
    }

    private class SeededStore(
        val store: ProjectStore,
        val settings: AppSettings,
        val projects: List<app.absentmotion.library.ProjectInfo>,
        val thumbs: Map<String, ImageBitmap>,
    )

    private fun freshStore(items: List<Triple<String, Pair<Int, Int>, Int>>, thumbNames: List<String> = emptyList()): SeededStore {
        val context = RuntimeEnvironment.getApplication()
        val root = File(context.filesDir, "pic-${System.nanoTime()}").apply { mkdirs() }
        val store = ProjectStore(root)
        val settings = AppSettings(context)
        val thumbs = LinkedHashMap<String, ImageBitmap>()
        // Create in reverse so sortedByDescending(modified) keeps list order
        items.asReversed().forEachIndexed { idx, (title, size, durMs) ->
            val id = store.create(Scene.parse("""<scene title="$title" width="${size.first}" height="${size.second}" fps="30" totalTime="$durMs" bgcolor="#ff141418"/>"""))
            val thumbName = thumbNames.getOrNull(items.lastIndex - idx)
            val thumb = thumbName?.let(::mockThumb)
            if (thumb != null) {
                thumb.copyTo(store.thumbnailFile(id), overwrite = true)
                loadMockBitmap(thumbName)?.let { thumbs[id] = it }
            }
            File(root, "projects/$id.xml").setLastModified(System.currentTimeMillis() + idx * 1000L)
        }
        val listed = store.list(includeDamaged = false).filterNot { it.isElement }.sortedByDescending { it.modified }
        return SeededStore(store, settings, listed, thumbs)
    }

    private fun renderHome(
        name: String,
        items: List<Triple<String, Pair<Int, Int>, Int>>,
        thumbs: List<String> = emptyList(),
        initialEffectSheet: Boolean = false,
        initialSettings: Boolean = false,
        widthDp: Int? = null,
        fontScale: Float? = null,
    ) {
        val seeded = freshStore(items, thumbs)
        compose.setContent {
            val baseDensity = LocalDensity.current
            val density = if (fontScale != null) Density(baseDensity.density, fontScale) else baseDensity
            UiFontHost(seeded.settings) {
                CompositionLocalProvider(LocalDensity provides density, LocalWide provides false, LocalTablet provides false) {
                    Box(if (widthDp != null) Modifier.size(widthDp.dp, 800.dp) else Modifier.fillMaxSize()) {
                        CosmosHomeScreen(
                            store = seeded.store,
                            settings = seeded.settings,
                            onOpen = {},
                            initialEffectSheet = initialEffectSheet,
                            initialSettings = initialSettings,
                            animateSheets = false,
                            initialProjects = seeded.projects,
                            initialThumbs = seeded.thumbs,
                        )
                    }
                }
            }
        }
        capture(name)
    }

    @Test fun homeZeroProjects() = renderHome("home_0.png", emptyList())

    @Test fun homeOneProject() = renderHome(
        "home_1.png",
        listOf(Triple("Sáng nay", 1080 to 1920, 24_000)),
        listOf("f3.jpg"),
    )

    @Test fun homeSevenProjects() = renderHome(
        "home_7.png",
        listOf(
            Triple("Sáng nay", 1080 to 1920, 24_000),
            Triple("Hoa trắng", 1080 to 1530, 41_000),
            Triple("Vườn", 1080 to 1530, 65_000),
            Triple("Chiều thu", 1920 to 1080, 128_000),
            Triple("Biển xanh", 1080 to 1080, 15_000),
            Triple("Đà Lạt", 1080 to 1920, 52_000),
            Triple("Mùa hạ", 1080 to 1350, 89_000),
        ),
        listOf("f3.jpg", "f2.jpg", "f1.jpg", "f2.jpg", "f3.jpg", "f1.jpg", "f2.jpg"),
    )

    @Test fun homeLongNames() = renderHome(
        "home_long.png",
        listOf(
            Triple("Chuyến đi Đà Lạt mùa hoa dã quỳ nở rộ cuối tháng mười", 1080 to 1920, 125_000),
            Triple("Tổng hợp kỷ niệm mùa hè rực rỡ cùng bạn bè năm ngoái", 1080 to 1350, 3_723_000),
            Triple("Hậu trường buổi quay clip mới", 1920 to 1080, 48_000),
        ),
        listOf("f3.jpg", "f2.jpg", "f1.jpg"),
    )

    @Test
    @Config(sdk = [35], qualifiers = "vi-rVN-w320dp-h800dp-xhdpi")
    fun home320dpFont13() = renderHome(
        "home_320_13.png",
        listOf(
            Triple("Sáng nay", 1080 to 1920, 24_000),
            Triple("Hoa trắng mùa thu", 1080 to 1530, 41_000),
        ),
        listOf("f3.jpg", "f2.jpg"),
        widthDp = 320,
        fontScale = 1.3f,
    )

    @Test fun newEffectSheet() = renderHome(
        "new_effect.png",
        listOf(
            Triple("Sáng nay", 1080 to 1920, 24_000),
            Triple("Hoa trắng", 1080 to 1530, 41_000),
        ),
        listOf("f3.jpg", "f2.jpg"),
        initialEffectSheet = true,
    )

    @Test fun exportIdle() {
        val context = RuntimeEnvironment.getApplication()
        val settings = AppSettings(context)
        val preview = loadMockBitmap("f3.jpg")
        compose.setContent {
            UiFontHost(settings) {
                CosmosExportContent(
                    title = "Lưu video",
                    preview = preview,
                    previewWidthDp = 152f,
                    previewHeightDp = 270f,
                    isPackage = false,
                    state = CosmosExportUiState.Idle(
                        selectedShortSide = 1080,
                        fps = 30,
                        quality = 0.5f,
                        customOpen = false,
                        row1080Subtitle = "36 MB, khoảng 40 giây",
                        row4kSubtitle = "135 MB, khoảng 3 phút",
                        customSubtitle = "36 MB",
                    ),
                    onBack = {},
                    animate = false,
                )
            }
        }
        capture("export_idle.png")
    }

    @Test fun exportRunning() {
        val context = RuntimeEnvironment.getApplication()
        val settings = AppSettings(context)
        val preview = loadMockBitmap("f3.jpg")
        compose.setContent {
            UiFontHost(settings) {
                CosmosExportContent(
                    title = "Lưu video",
                    preview = preview,
                    previewWidthDp = 152f,
                    previewHeightDp = 270f,
                    isPackage = false,
                    state = CosmosExportUiState.Running(progress = 0.48f, secondsLeft = 20),
                    onBack = {},
                    animate = false,
                )
            }
        }
        capture("export_running.png")
    }

    @Test fun exportDone() {
        val context = RuntimeEnvironment.getApplication()
        val settings = AppSettings(context)
        val preview = loadMockBitmap("f3.jpg")
        compose.setContent {
            UiFontHost(settings) {
                CosmosExportContent(
                    title = "Lưu video",
                    preview = preview,
                    previewWidthDp = 152f,
                    previewHeightDp = 270f,
                    isPackage = false,
                    state = CosmosExportUiState.Done(where = "Movies/Cosmos", canView = true, canSend = true),
                    onBack = {},
                    animate = false,
                )
            }
        }
        capture("export_done.png")
    }

    @Test fun settingsScreen() {
        val context = RuntimeEnvironment.getApplication()
        val settings = AppSettings(context)
        settings.vibration = true
        settings.previewQuality = PreviewQuality.Auto
        settings.lastAutoBackup = System.currentTimeMillis() - 86_400_000L
        compose.setContent {
            UiFontHost(settings) {
                CosmosSettingsScreen(settings = settings, onRestored = {}, onClose = {}, animate = false)
            }
        }
        capture("settings.png")
    }

    private fun renderEditor(
        name: String,
        side: app.absentmotion.ui.theme.CosmosSide,
        sceneW: Int,
        sceneH: Int,
        previewFile: String,
        selectedId: Long? = null,
        openPanel: app.absentmotion.editor.EditorPanel? = null,
        editSheet: app.absentmotion.ui.cosmos.CosmosEditSheet = app.absentmotion.ui.cosmos.CosmosEditSheet.None,
        petalsAtDp: androidx.compose.ui.geometry.Offset? = null,
        initialContrast: Float? = null,
        transitionCut: Pair<Long, Long>? = null,
        frame: Int = 240,
        includeSound: Boolean = true,
        withKeyframes: Boolean = false,
    ) {
        app.absentmotion.ui.cosmos.CosmosSideStore.clearMemoryForTest()
        val context = RuntimeEnvironment.getApplication()
        val root = File(context.filesDir, "ed-pic-${System.nanoTime()}").apply { mkdirs() }
        val store = ProjectStore(root)
        val recovery = app.absentmotion.library.Recovery(File(root, "recovery").apply { mkdirs() })
        val id = "ed-${System.nanoTime()}"
        val saver = app.absentmotion.library.ProjectSaver(id, store, recovery, failed = {}, executor = java.util.concurrent.Executors.newSingleThreadScheduledExecutor())
        val settings = AppSettings(context)
        val engine = app.absentmotion.engine.EngineThread(background = 0)
        val soundXml = if (includeSound) """<audio id="4" startTime="0" endTime="16000" src="content://audio/song" label="Âm thanh"/>""" else ""
        val keyXml = if (withKeyframes) {
            """
            <transform>
              <location value="540.0,960.0,0.0">
                <kf t="0.36" v="540.0,960.0,0.0"/>
                <kf t="0.50" v="540.0,820.0,0.0"/>
                <kf t="0.78" v="540.0,960.0,0.0"/>
              </location>
            </transform>
            """.trimIndent()
        } else ""
        val xml = if (side == app.absentmotion.ui.theme.CosmosSide.Effect) {
            """
            <scene title="Sáng nay" width="$sceneW" height="$sceneH" fps="30" totalTime="16000" bgcolor="#ff0e0e15">
              <text id="3" startTime="4000" endTime="12000" label="Sáng nay">$keyXml</text>
            </scene>
            """.trimIndent()
        } else {
            """
            <scene title="Sáng nay" width="$sceneW" height="$sceneH" fps="30" totalTime="16000" bgcolor="#ff121113" mainTrack="true">
              <shape id="1" startTime="0" endTime="5199" label="Hoa vàng" fillType="color"/>
              <shape id="2" startTime="5200" endTime="10799" label="Hoa hồng" fillType="color"/>
              <shape id="5" startTime="10800" endTime="16000" label="Vườn" fillType="color"/>
              <text id="3" startTime="5200" endTime="9600" label="Sáng nay"/>
              $soundXml
            </scene>
            """.trimIndent()
        }
        val scene = Scene.parse(xml).withTracksTimeline(side == app.absentmotion.ui.theme.CosmosSide.Edit)
        val state = app.absentmotion.editor.EditorState(id, scene, store, engine, settings, saver, lookOnly = true)
        state.frame = frame
        state.timelineZoom = 32f
        state.selectedId = selectedId
        if (initialContrast != null && selectedId != null) {
            state.edit { s ->
                s.update(selectedId) { l ->
                    app.absentmotion.ui.cosmos.CosmosColorEffects.writeAdjust(
                        l,
                        app.absentmotion.ui.cosmos.CosmosColorEffects.AdjustParam.Contrast,
                        initialContrast,
                    )
                }
            }
        }
        if (openPanel != null) state.panel = openPanel
        val cosmos = app.absentmotion.ui.cosmos.CosmosEditorState(state, context, initialSide = side)
        cosmos.editSheet = editSheet
        cosmos.transitionCut = transitionCut
        if (petalsAtDp != null && selectedId != null) {
            val petals = listOf(
                app.absentmotion.ui.cosmos.CosmosPetal(app.absentmotion.ui.cosmos.CosmosPetalId.Split, "Tách", true) {},
                app.absentmotion.ui.cosmos.CosmosPetal(app.absentmotion.ui.cosmos.CosmosPetalId.Speed, "Tốc độ", true) {},
                app.absentmotion.ui.cosmos.CosmosPetal(app.absentmotion.ui.cosmos.CosmosPetalId.Extract, "Tách tiếng", false) {},
                app.absentmotion.ui.cosmos.CosmosPetal(app.absentmotion.ui.cosmos.CosmosPetalId.Cutout, "Tách nền", true) {},
                app.absentmotion.ui.cosmos.CosmosPetal(app.absentmotion.ui.cosmos.CosmosPetalId.Delete, "Xóa", true) {},
                app.absentmotion.ui.cosmos.CosmosPetal(app.absentmotion.ui.cosmos.CosmosPetalId.OpenEffect, "Mở Effect", true, effectLining = true) {},
            )
            cosmos.petals.openAtDp(petalsAtDp, selectedId, "0:05", petals)
        }
        val previewBmp = loadMockBitmap(previewFile)
        val f1 = loadMockBitmap("f1.jpg")
        val f2 = loadMockBitmap("f2.jpg")
        val staticPics = buildMap {
            if (f2 != null) put(1L, app.absentmotion.ui.editor.StripPicture(f2, androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(f2.width, f2.height)))
            if (f1 != null) put(2L, app.absentmotion.ui.editor.StripPicture(f1, androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(f1.width, f1.height)))
            if (f2 != null) put(5L, app.absentmotion.ui.editor.StripPicture(f2, androidx.compose.ui.unit.IntOffset.Zero, androidx.compose.ui.unit.IntSize(f2.width, f2.height)))
        }
        compose.setContent {
            val editorScope = androidx.compose.runtime.rememberCoroutineScope()
            UiFontHost(settings) {
                CompositionLocalProvider(
                    LocalWide provides false,
                    LocalTablet provides false,
                    app.absentmotion.ui.editor.LocalRail provides false,
                    app.absentmotion.ui.editor.LocalEditorScope provides editorScope,
                    app.absentmotion.ui.editor.LocalTimelineStaticPictures provides staticPics,
                ) {
                    app.absentmotion.ui.cosmos.CosmosEditorFrame(
                        state = state,
                        cosmos = cosmos,
                        addLibrary = app.absentmotion.ui.editor.AddLibrary(),
                        onExit = {},
                        animate = false,
                        previewSlot = {
                            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                val aspect = sceneW.toFloat() / sceneH.toFloat()
                                val boxAspect = maxWidth.value / maxHeight.value.coerceAtLeast(1f)
                                val pw = if (aspect > boxAspect) maxWidth else maxHeight * aspect
                                val ph = if (aspect > boxAspect) maxWidth / aspect else maxHeight
                                if (previewBmp != null) {
                                    androidx.compose.foundation.Image(
                                        bitmap = previewBmp,
                                        contentDescription = null,
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                        modifier = Modifier.size(pw, ph),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
        capture(name)
    }

    @Test fun editIdle916() = renderEditor(
        name = "edit_idle.png",
        side = app.absentmotion.ui.theme.CosmosSide.Edit,
        sceneW = 1080,
        sceneH = 1920,
        previewFile = "f3.jpg",
        selectedId = null,
        frame = 240,
    )

    @Test fun editSelected916() = renderEditor(
        name = "edit_selected.png",
        side = app.absentmotion.ui.theme.CosmosSide.Edit,
        sceneW = 1080,
        sceneH = 1920,
        previewFile = "f3.jpg",
        selectedId = 2L,
        frame = 240,
    )

    @Test fun editSelected169() = renderEditor(
        name = "edit_16_9.png",
        side = app.absentmotion.ui.theme.CosmosSide.Edit,
        sceneW = 1920,
        sceneH = 1080,
        previewFile = "f2.jpg",
        selectedId = 2L,
        frame = 240,
    )

    @Test fun editColorPanel() = renderEditor(
        name = "edit_color.png",
        side = app.absentmotion.ui.theme.CosmosSide.Edit,
        sceneW = 1080,
        sceneH = 1920,
        previewFile = "f3.jpg",
        selectedId = 2L,
        editSheet = app.absentmotion.ui.cosmos.CosmosEditSheet.Color,
        initialContrast = 18f,
        frame = 240,
    )

    @Test fun editChosenTools() = renderEditor(
        name = "edit_chosen.png",
        side = app.absentmotion.ui.theme.CosmosSide.Edit,
        sceneW = 1080,
        sceneH = 1920,
        previewFile = "f3.jpg",
        selectedId = 2L,
        editSheet = app.absentmotion.ui.cosmos.CosmosEditSheet.Cut,
        frame = 240,
    )

    @Test fun editPetalsLeft() = renderEditor(
        name = "edit_petals_left.png",
        side = app.absentmotion.ui.theme.CosmosSide.Edit,
        sceneW = 1080,
        sceneH = 1920,
        previewFile = "f3.jpg",
        selectedId = 2L,
        petalsAtDp = androidx.compose.ui.geometry.Offset(24f, 600f),
        frame = 240,
    )

    @Test fun editPetalsRight() = renderEditor(
        name = "edit_petals_right.png",
        side = app.absentmotion.ui.theme.CosmosSide.Edit,
        sceneW = 1080,
        sceneH = 1920,
        previewFile = "f3.jpg",
        selectedId = 2L,
        petalsAtDp = androidx.compose.ui.geometry.Offset(336f, 600f),
        frame = 240,
    )

    @Test fun editVolumePanel() = renderEditor(
        name = "edit_volume.png",
        side = app.absentmotion.ui.theme.CosmosSide.Edit,
        sceneW = 1080,
        sceneH = 1920,
        previewFile = "f3.jpg",
        selectedId = 4L,
        editSheet = app.absentmotion.ui.cosmos.CosmosEditSheet.Volume,
        frame = 240,
    )

    @Test fun editSpeedPanel() = renderEditor(
        name = "edit_speed.png",
        side = app.absentmotion.ui.theme.CosmosSide.Edit,
        sceneW = 1080,
        sceneH = 1920,
        previewFile = "f3.jpg",
        selectedId = 2L,
        editSheet = app.absentmotion.ui.cosmos.CosmosEditSheet.Speed,
        frame = 240,
    )

    @Test fun editTransitionPanel() = renderEditor(
        name = "edit_transition.png",
        side = app.absentmotion.ui.theme.CosmosSide.Edit,
        sceneW = 1080,
        sceneH = 1920,
        previewFile = "f3.jpg",
        selectedId = 2L,
        editSheet = app.absentmotion.ui.cosmos.CosmosEditSheet.Transition,
        transitionCut = 1L to 2L,
        frame = 156,
    )

    @Test fun effectIdle() = renderEditor(
        name = "effect_idle.png",
        side = app.absentmotion.ui.theme.CosmosSide.Effect,
        sceneW = 1080,
        sceneH = 1920,
        previewFile = "f3.jpg",
        selectedId = 3L,
        frame = 240,
        includeSound = false,
        withKeyframes = true,
    )

    private fun renderEffectPanel(
        name: String,
        panel: app.absentmotion.editor.EditorPanel,
        layerXml: String = """<text id="3" startTime="4000" endTime="12000" label="Sáng nay" size="48" fillType="color"><transform><location value="540.0,960.0,0.0"><kf t="0.25" v="540.0,960.0,0.0"/><kf t="0.75" v="540.0,820.0,0.0"/></location></transform><content>Sáng nay</content></text>""",
        maskPanelOpen: Boolean = false,
        effectIndex: Int = -1,
        loadCatalog: Boolean = false,
        frame: Int = 240,
        setupUi: (() -> Unit)? = null,
    ) {
        app.absentmotion.ui.cosmos.CosmosSideStore.clearMemoryForTest()
        val context = RuntimeEnvironment.getApplication()
        val root = File(context.filesDir, "fx-pic-${System.nanoTime()}").apply { mkdirs() }
        val store = ProjectStore(root)
        val recovery = app.absentmotion.library.Recovery(File(root, "recovery").apply { mkdirs() })
        val id = "fx-${System.nanoTime()}"
        val saver = app.absentmotion.library.ProjectSaver(id, store, recovery, failed = {}, executor = java.util.concurrent.Executors.newSingleThreadScheduledExecutor())
        val settings = AppSettings(context)
        val engine = app.absentmotion.engine.EngineThread(background = 0)
        var loadedCatalog: app.absentmotion.effects.EffectCatalog? = null
        if (loadCatalog) {
            val effectsDir = studioDir().resolve("shared/assets/effects")
            if (File(effectsDir, "index.json").isFile) {
                loadedCatalog = app.absentmotion.effects.EffectCatalog.parse("en") { File(effectsDir, it).inputStream() }
                    .withStatus { "ok" }
            }
        }
        val scene = Scene.parse(
            """
            <scene title="Sáng nay" width="1080" height="1920" fps="30" totalTime="16000" bgcolor="#ff0e0e15">
              $layerXml
            </scene>
            """.trimIndent(),
        )
        val state = app.absentmotion.editor.EditorState(id, scene, store, engine, settings, saver, lookOnly = true)
        state.frame = frame
        state.timelineZoom = 32f
        state.selectedId = 3L
        state.panel = panel
        state.effectIndex = effectIndex
        val cosmos = app.absentmotion.ui.cosmos.CosmosEditorState(state, context, initialSide = app.absentmotion.ui.theme.CosmosSide.Effect)
        cosmos.maskPanelOpen = maskPanelOpen
        val previewBmp = loadMockBitmap("f3.jpg")
        compose.setContent {
            val editorScope = androidx.compose.runtime.rememberCoroutineScope()
            UiFontHost(settings) {
                CompositionLocalProvider(
                    LocalWide provides false,
                    LocalTablet provides false,
                    app.absentmotion.ui.editor.LocalRail provides false,
                    app.absentmotion.ui.editor.LocalEditorScope provides editorScope,
                    app.absentmotion.ui.cosmos.LocalCosmosEffectCatalog provides loadedCatalog,
                ) {
                    app.absentmotion.ui.cosmos.CosmosEditorFrame(
                        state = state,
                        cosmos = cosmos,
                        addLibrary = app.absentmotion.ui.editor.AddLibrary(),
                        onExit = {},
                        animate = false,
                        previewSlot = {
                            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                val aspect = 1080f / 1920f
                                val boxAspect = maxWidth.value / maxHeight.value.coerceAtLeast(1f)
                                val pw = if (aspect > boxAspect) maxWidth else maxHeight * aspect
                                val ph = if (aspect > boxAspect) maxWidth / aspect else maxHeight
                                if (previewBmp != null) {
                                    androidx.compose.foundation.Image(
                                        bitmap = previewBmp,
                                        contentDescription = null,
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                        modifier = Modifier.size(pw, ph),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
        compose.waitForIdle()
        setupUi?.invoke()
        capture(name)
    }

    @Test fun fxPos() = renderEffectPanel("fx_pos.png", app.absentmotion.editor.EditorPanel.MoveTransform)

    @Test fun fxRot() = renderEffectPanel("fx_rot.png", app.absentmotion.editor.EditorPanel.MoveTransform) {
        compose.onNode(androidx.compose.ui.test.hasText("Xoay")).performClick()
    }

    @Test fun fxSize() = renderEffectPanel("fx_size.png", app.absentmotion.editor.EditorPanel.MoveTransform) {
        compose.onNode(androidx.compose.ui.test.hasText("Cỡ")).performClick()
    }

    @Test fun fxOpacity() = renderEffectPanel("fx_opacity.png", app.absentmotion.editor.EditorPanel.MoveTransform) {
        compose.onNode(androidx.compose.ui.test.hasText("Mờ")).performClick()
    }

    @Test fun fxCurves() = renderEffectPanel("fx_curves.png", app.absentmotion.editor.EditorPanel.MoveTransform) {
        compose.onNode(androidx.compose.ui.test.hasTestTag("cosmos-curve-0")).performClick()
        compose.waitForIdle()
        compose.onNode(androidx.compose.ui.test.hasTestTag("cosmos-curve-0")).performClick()
    }

    @Test fun fxShape() = renderEffectPanel(
        "fx_shape.png",
        app.absentmotion.editor.EditorPanel.EditShape,
        layerXml = """<shape id="3" startTime="4000" endTime="12000" label="Thẻ" fillType="color" s=".roundrect"><property name="size" type="vec2" value="240,140"/><property name="cornerRadius" type="float" value="28"/></shape>""",
    )

    @Test fun fxMask() = renderEffectPanel(
        "fx_mask.png",
        app.absentmotion.editor.EditorPanel.Blending,
        maskPanelOpen = true,
    )

    @Test fun fxBlend() = renderEffectPanel(
        "fx_blend.png",
        app.absentmotion.editor.EditorPanel.Blending,
        maskPanelOpen = false,
    )

    @Test fun fxBorder() = renderEffectPanel(
        "fx_border.png",
        app.absentmotion.editor.EditorPanel.BorderShadow,
        layerXml = """<text id="3" startTime="4000" endTime="12000" label="Sáng nay" fillType="color"><path-stroke cap="round" join="bevel"><color value="#ffffffff"/><size value="6"/></path-stroke><content>Sáng nay</content></text>""",
    )

    @Test fun fxText() = renderEffectPanel(
        "fx_text.png",
        app.absentmotion.editor.EditorPanel.EditText,
    )

    @Test fun fxBrowser() = renderEffectPanel(
        "fx_browser.png",
        app.absentmotion.editor.EditorPanel.Effects,
        effectIndex = -1,
        loadCatalog = true,
    )

    @Test fun fxEdit() = renderEffectPanel(
        "fx_edit.png",
        app.absentmotion.editor.EditorPanel.Effects,
        layerXml = """<text id="3" startTime="4000" endTime="12000" label="Sáng nay" fillType="color"><effect id="absent.wavewarp"><property name="phase" type="float" value="0.2"/><property name="angle" type="float" value="15"/><property name="spacing" type="float" value="12"/><property name="magnitude" type="float" value="4"/></effect><content>Sáng nay</content></text>""",
        effectIndex = 0,
        loadCatalog = true,
    )

    @Test fun fxSpeed() = renderEffectPanel(
        "fx_speed.png",
        app.absentmotion.editor.EditorPanel.Speed,
        layerXml = """<shape id="3" startTime="4000" endTime="12000" label="Clip" fillType="color" fillVideo="content://video/clip"/>""",
    )

    // --- P25: 7 unified states ---
    private fun renderState(name: String, state: app.absentmotion.ui.cosmos.CosmosNoticeState, dark: Boolean = false) {
        val context = RuntimeEnvironment.getApplication()
        val settings = AppSettings(context)
        compose.setContent {
            UiFontHost(settings) {
                app.absentmotion.ui.cosmos.CosmosStateScreen(
                    state = state,
                    onAction = {},
                    dark = dark,
                    animate = false,
                )
            }
        }
        capture(name)
    }

    @Test fun stateNoPermission() = renderState("state_no_permission.png", app.absentmotion.ui.cosmos.CosmosNoticeState.NoVideosAllowed, dark = false)
    @Test fun stateMissingVideo() = renderState("state_missing_video.png", app.absentmotion.ui.cosmos.CosmosNoticeState.VideoMissing, dark = true)
    @Test fun stateUnreadable() = renderState("state_unreadable.png", app.absentmotion.ui.cosmos.CosmosNoticeState.UnreadableFile, dark = false)
    @Test fun stateStorageFull() = renderState("state_storage_full.png", app.absentmotion.ui.cosmos.CosmosNoticeState.StorageFull, dark = false)
    @Test fun stateSaveFailed() = renderState("state_save_failed.png", app.absentmotion.ui.cosmos.CosmosNoticeState.SaveFailed, dark = true)
    @Test fun stateNoSound() = renderState("state_no_sound.png", app.absentmotion.ui.cosmos.CosmosNoticeState.NoSound, dark = true)
    @Test fun stateDamaged() = renderState("state_damaged.png", app.absentmotion.ui.cosmos.CosmosNoticeState.ProjectDamaged, dark = false)

    // --- P25: fontScale 1.3 at 360dp ---
    @Test fun scale13Home() = renderHome(
        "scale13_home.png",
        listOf(Triple("Sáng nay", 1080 to 1920, 24_000), Triple("Hoa trắng", 1080 to 1530, 41_000)),
        listOf("f3.jpg", "f2.jpg"),
        fontScale = 1.3f,
    )

    @Test fun scale13Settings() {
        val context = RuntimeEnvironment.getApplication()
        val settings = AppSettings(context)
        settings.vibration = true
        settings.previewQuality = PreviewQuality.Auto
        compose.setContent {
            val base = LocalDensity.current
            UiFontHost(settings) {
                CompositionLocalProvider(LocalDensity provides Density(base.density, 1.3f)) {
                    CosmosSettingsScreen(settings = settings, onRestored = {}, onClose = {}, animate = false)
                }
            }
        }
        capture("scale13_settings.png")
    }

    @Test fun scale13Export() {
        val context = RuntimeEnvironment.getApplication()
        val settings = AppSettings(context)
        val preview = loadMockBitmap("f3.jpg")
        compose.setContent {
            val base = LocalDensity.current
            UiFontHost(settings) {
                CompositionLocalProvider(LocalDensity provides Density(base.density, 1.3f)) {
                    CosmosExportContent(
                        title = "Lưu video",
                        preview = preview,
                        previewWidthDp = 152f,
                        previewHeightDp = 270f,
                        isPackage = false,
                        state = CosmosExportUiState.Idle(1080, 30, 0.5f, false, "36 MB, khoảng 40 giây", "135 MB, khoảng 3 phút", "36 MB"),
                        onBack = {},
                        animate = false,
                    )
                }
            }
        }
        capture("scale13_export.png")
    }

    private fun renderScaledEditor(
        name: String,
        side: app.absentmotion.ui.theme.CosmosSide,
        widthDp: Int,
        heightDp: Int,
        fontScale: Float,
        panel: app.absentmotion.editor.EditorPanel? = null,
        loadCatalog: Boolean = false,
        bottomNavDp: Int = 0,
    ) {
        app.absentmotion.ui.cosmos.CosmosSideStore.clearMemoryForTest()
        val context = RuntimeEnvironment.getApplication()
        val root = File(context.filesDir, "sc-pic-${System.nanoTime()}").apply { mkdirs() }
        val store = ProjectStore(root)
        val recovery = app.absentmotion.library.Recovery(File(root, "recovery").apply { mkdirs() })
        val id = "sc-${System.nanoTime()}"
        val saver = app.absentmotion.library.ProjectSaver(id, store, recovery, failed = {}, executor = java.util.concurrent.Executors.newSingleThreadScheduledExecutor())
        val settings = AppSettings(context)
        val engine = app.absentmotion.engine.EngineThread(background = 0)
        var loadedCatalog: app.absentmotion.effects.EffectCatalog? = null
        if (loadCatalog) {
            val effectsDir = studioDir().resolve("shared/assets/effects")
            if (File(effectsDir, "index.json").isFile) {
                loadedCatalog = app.absentmotion.effects.EffectCatalog.parse("en") { File(effectsDir, it).inputStream() }
                    .withStatus { "ok" }
            }
        }
        val scene = Scene.parse(
            """
            <scene title="Sáng nay" width="1080" height="1920" fps="30" totalTime="16000" bgcolor="#ff121113" mainTrack="true">
              <shape id="1" startTime="0" endTime="5199" label="Hoa vàng" fillType="color"/>
              <shape id="2" startTime="5200" endTime="10799" label="Hoa hồng" fillType="color"/>
              <text id="3" startTime="4000" endTime="12000" label="Sáng nay"><transform><location value="540.0,960.0,0.0"><kf t="0.25" v="540.0,960.0,0.0"/><kf t="0.75" v="540.0,820.0,0.0"/></location></transform><content>Sáng nay</content></text>
            </scene>
            """.trimIndent(),
        ).withTracksTimeline(side == app.absentmotion.ui.theme.CosmosSide.Edit)
        val state = app.absentmotion.editor.EditorState(id, scene, store, engine, settings, saver, lookOnly = true)
        state.frame = 240
        state.timelineZoom = 32f
        state.selectedId = 3L
        if (panel != null) state.panel = panel
        val cosmos = app.absentmotion.ui.cosmos.CosmosEditorState(state, context, initialSide = side)
        val previewBmp = loadMockBitmap("f3.jpg")
        compose.setContent {
            val base = LocalDensity.current
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            UiFontHost(settings) {
                CompositionLocalProvider(
                    LocalDensity provides Density(base.density, fontScale),
                    LocalWide provides false,
                    LocalTablet provides false,
                    app.absentmotion.ui.editor.LocalRail provides false,
                    app.absentmotion.ui.editor.LocalEditorScope provides scope,
                    app.absentmotion.ui.cosmos.LocalCosmosEffectCatalog provides loadedCatalog,
                ) {
                    Box(Modifier.size(widthDp.dp, heightDp.dp)) {
                        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                app.absentmotion.ui.cosmos.CosmosEditorFrame(
                                    state = state,
                                    cosmos = cosmos,
                                    addLibrary = app.absentmotion.ui.editor.AddLibrary(),
                                    onExit = {},
                                    animate = false,
                                    previewSlot = {
                                        if (previewBmp != null) {
                                            androidx.compose.foundation.Image(
                                                bitmap = previewBmp,
                                                contentDescription = null,
                                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    },
                                )
                            }
                            if (bottomNavDp > 0) {
                                Box(Modifier.fillMaxWidth().height(bottomNavDp.dp).background(androidx.compose.ui.graphics.Color(0xFF121113)))
                            }
                        }
                    }
                }
            }
        }
        capture(name)
    }

    @Test fun scale13Edit() = renderScaledEditor("scale13_edit.png", app.absentmotion.ui.theme.CosmosSide.Edit, 360, 800, 1.3f)
    @Test fun scale13FxPos() = renderScaledEditor("scale13_fx_pos.png", app.absentmotion.ui.theme.CosmosSide.Effect, 360, 800, 1.3f, panel = app.absentmotion.editor.EditorPanel.MoveTransform)
    @Test fun scale13FxBrowser() = renderScaledEditor("scale13_fx_browser.png", app.absentmotion.ui.theme.CosmosSide.Effect, 360, 800, 1.3f, panel = app.absentmotion.editor.EditorPanel.Effects, loadCatalog = true)

    // --- P25: small screen 320dp, 3-button nav, landscape ---
    @Test @Config(sdk = [35], qualifiers = "vi-rVN-w320dp-h640dp-xhdpi")
    fun smallHome320() = renderHome(
        "small_home_320.png",
        listOf(Triple("Sáng nay", 1080 to 1920, 24_000), Triple("Hoa trắng", 1080 to 1530, 41_000)),
        listOf("f3.jpg", "f2.jpg"),
        widthDp = 320,
    )

    @Test @Config(sdk = [35], qualifiers = "vi-rVN-w320dp-h640dp-xhdpi")
    fun smallEdit320() = renderScaledEditor("small_edit_320.png", app.absentmotion.ui.theme.CosmosSide.Edit, 320, 640, 1.3f)

    @Test @Config(sdk = [35], qualifiers = "vi-rVN-w320dp-h640dp-xhdpi")
    fun smallSettings320() {
        val context = RuntimeEnvironment.getApplication()
        val settings = AppSettings(context)
        compose.setContent {
            val base = LocalDensity.current
            UiFontHost(settings) {
                CompositionLocalProvider(LocalDensity provides Density(base.density, 1.3f)) {
                    Box(Modifier.size(320.dp, 640.dp)) {
                        CosmosSettingsScreen(settings = settings, onRestored = {}, onClose = {}, animate = false)
                    }
                }
            }
        }
        capture("small_settings_320_13.png")
    }

    @Test @Config(sdk = [35], qualifiers = "vi-rVN-w360dp-h800dp-xhdpi")
    fun editNav48() = renderScaledEditor("small_edit_nav48.png", app.absentmotion.ui.theme.CosmosSide.Edit, 360, 800, 1.0f, bottomNavDp = 48)

    @Test @Config(sdk = [35], qualifiers = "vi-rVN-w800dp-h360dp-xhdpi")
    fun landscapeEdit() = renderScaledEditor("landscape_edit.png", app.absentmotion.ui.theme.CosmosSide.Edit, 800, 360, 1.0f)
}
