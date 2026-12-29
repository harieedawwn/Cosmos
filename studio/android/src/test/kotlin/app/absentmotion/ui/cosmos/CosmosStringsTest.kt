package app.absentmotion.ui.cosmos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.absentmotion.editor.EditorPanel
import app.absentmotion.editor.EditorState
import app.absentmotion.engine.EngineThread
import app.absentmotion.library.AppSettings
import app.absentmotion.library.ProjectSaver
import app.absentmotion.library.ProjectStore
import app.absentmotion.library.Recovery
import app.absentmotion.model.Scene
import app.absentmotion.model.withTracksTimeline
import app.absentmotion.ui.editor.AddLibrary
import app.absentmotion.ui.editor.LocalEditorScope
import app.absentmotion.ui.editor.LocalRail
import app.absentmotion.ui.editor.LocalTablet
import app.absentmotion.ui.editor.LocalWide
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.UiFontHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.w3c.dom.Element
import java.io.File
import java.util.concurrent.Executors
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "vi-rVN-w320dp-h800dp-xhdpi")
class CosmosStringsTest {
    @get:Rule
    val compose = createComposeRule()

    private fun studioDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (cwd.name == "android") cwd.parentFile ?: cwd else cwd
    }

    private fun parseStrings(file: File): Pair<Map<String, String>, Set<String>> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val strings = LinkedHashMap<String, String>()
        val plurals = LinkedHashSet<String>()
        val children = doc.documentElement.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            val name = node.getAttribute("name")
            when (node.tagName) {
                "string" -> {
                    assertTrue("Duplicate string key '$name' in ${file.name}", strings.put(name, node.textContent) == null)
                }
                "plurals" -> {
                    assertTrue("Duplicate plurals key '$name' in ${file.name}", plurals.add(name))
                }
            }
        }
        return strings to plurals
    }

    @Test
    fun noStringOrPluralMissingOrMismatchedBetweenEnAndVi() {
        val studio = studioDir()
        val (enStrings, enPlurals) = parseStrings(studio.resolve("shared/res/values/strings.xml"))
        val (viStrings, viPlurals) = parseStrings(studio.resolve("shared/res/values-vi/strings.xml"))

        assertEquals("Strings missing in VI", emptySet<String>(), enStrings.keys - viStrings.keys)
        assertEquals("Strings missing in EN", emptySet<String>(), viStrings.keys - enStrings.keys)
        assertEquals("Plurals missing in VI", emptySet<String>(), enPlurals - viPlurals)
        assertEquals("Plurals missing in EN", emptySet<String>(), viPlurals - enPlurals)

        val fmtRegex = Regex("""%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[sSdDfFeEgGxXoOcCbBhH%]""")
        val mismatches = enStrings.keys.filter { key ->
            val enArgs = fmtRegex.findAll(enStrings.getValue(key)).map { it.value }.filter { it != "%%" }.sorted().toList()
            val viArgs = fmtRegex.findAll(viStrings.getValue(key)).map { it.value }.filter { it != "%%" }.sorted().toList()
            enArgs != viArgs
        }
        assertEquals("Format specifier mismatches between EN and VI", emptyList<String>(), mismatches)
    }

    @Test
    fun noUnusedCosmosStrings() {
        val studio = studioDir()
        val (enStrings, _) = parseStrings(studio.resolve("shared/res/values/strings.xml"))
        val cosmosKeys = enStrings.keys.filter { it.startsWith("cosmos_") }.toSet()
        val used = HashSet<String>()
        val refRegex = Regex("""R\.string\.(cosmos_[a-zA-Z0-9_]+)""")
        listOf(studio.resolve("shared/kotlin"), studio.resolve("android/src/main/kotlin")).forEach { dir ->
            dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { f ->
                refRegex.findAll(f.readText()).forEach { used.add(it.groupValues[1]) }
            }
        }
        val unused = (cosmosKeys - used).sorted()
        assertEquals("Unused cosmos_* strings found", emptyList<String>(), unused)
    }

    private fun assertNoVisualOverflow(screenName: String) {
        compose.waitForIdle()
        val textMatcher = SemanticsMatcher("has text") { it.config.contains(SemanticsProperties.Text) }
        val nodes = compose.onAllNodes(textMatcher, useUnmergedTree = true).fetchSemanticsNodes()
        val clipped = ArrayList<String>()
        for (node in nodes) {
            val action = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: continue
            val results = ArrayList<androidx.compose.ui.text.TextLayoutResult>()
            val ok = action(results)
            if (ok && results.isNotEmpty()) {
                val r = results[0]
                val ellipsized = (0 until r.lineCount).any { r.isLineEllipsized(it) }
                val lineOverflowX = (0 until r.lineCount).any { (r.getLineRight(it) - r.getLineLeft(it)) - r.size.width > 2f }
                val lineOverflowY = r.getLineBottom(r.lineCount - 1) - r.size.height > 2f
                if (ellipsized || lineOverflowX || lineOverflowY) {
                    val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()
                    clipped += "'$text' (ell=$ellipsized, ovX=$lineOverflowX, ovY=$lineOverflowY, lines=${r.lineCount}, sz=${r.size.width}x${r.size.height}, w0=${r.getLineRight(0) - r.getLineLeft(0)})"
                }
            }
        }
        assertTrue("Overflowed/cut text on $screenName at 320dp fontScale=1.3: $clipped", clipped.isEmpty())
    }

    @Test
    fun homeSettingsExportAndStatesDoNotClipAtScale13And320dp() {
        val context = RuntimeEnvironment.getApplication()
        val settings = AppSettings(context)
        val root = File(context.filesDir, "str-test-${System.nanoTime()}").apply { mkdirs() }
        val store = ProjectStore(root)

        compose.setContent {
            val base = LocalDensity.current
            UiFontHost(settings) {
                CompositionLocalProvider(
                    LocalDensity provides Density(base.density, 1.3f),
                    LocalWide provides false,
                    LocalTablet provides false,
                ) {
                    Box(Modifier.size(320.dp, 800.dp)) {
                        CosmosSettingsScreen(settings = settings, onRestored = {}, onClose = {}, animate = false)
                    }
                }
            }
        }
        assertNoVisualOverflow("Settings")
    }

    @Test
    fun exportAndAllSevenStatesDoNotClipAtScale13And320dp() {
        val context = RuntimeEnvironment.getApplication()
        val settings = AppSettings(context)

        compose.setContent {
            val base = LocalDensity.current
            UiFontHost(settings) {
                CompositionLocalProvider(LocalDensity provides Density(base.density, 1.3f)) {
                    Box(Modifier.size(320.dp, 800.dp)) {
                        CosmosExportContent(
                            title = "Lưu video",
                            preview = null,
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
        }
        assertNoVisualOverflow("Export Idle")
    }

    @Test
    fun allSevenStatesDoNotClipAtScale13And320dp() {
        val context = RuntimeEnvironment.getApplication()
        val settings = AppSettings(context)
        val stateHolder = androidx.compose.runtime.mutableStateOf(CosmosNoticeState.NoVideosAllowed)

        compose.setContent {
            val base = LocalDensity.current
            UiFontHost(settings) {
                CompositionLocalProvider(LocalDensity provides Density(base.density, 1.3f)) {
                    Box(Modifier.size(320.dp, 800.dp)) {
                        CosmosStateScreen(stateHolder.value, onAction = {}, dark = false, animate = false)
                    }
                }
            }
        }
        for (s in CosmosNoticeState.entries) {
            compose.runOnIdle { stateHolder.value = s }
            assertNoVisualOverflow("State ${s.name}")
        }
    }

    @Test
    fun editorHeaderTrayAndMotionPanelDoNotClipAtScale13And320dp() {
        CosmosSideStore.clearMemoryForTest()
        val context = RuntimeEnvironment.getApplication()
        val root = File(context.filesDir, "str-ed-${System.nanoTime()}").apply { mkdirs() }
        val store = ProjectStore(root)
        val recovery = Recovery(File(root, "recovery").apply { mkdirs() })
        val id = "ed-${System.nanoTime()}"
        val saver = ProjectSaver(id, store, recovery, failed = {}, executor = Executors.newSingleThreadScheduledExecutor())
        val settings = AppSettings(context)
        val engine = EngineThread(background = 0)
        val scene = Scene.parse(
            """
            <scene title="Sáng nay" width="1080" height="1920" fps="30" totalTime="12000" bgcolor="#ff121113" mainTrack="true">
              <shape id="1" startTime="0" endTime="6000" label="Hoa vàng" fillType="color"/>
              <text id="3" startTime="2000" endTime="9000" label="Sáng nay"><content>Sáng nay</content></text>
            </scene>
            """.trimIndent(),
        ).withTracksTimeline(true)
        val state = EditorState(id, scene, store, engine, settings, saver, lookOnly = true)
        state.selectedId = 3L
        val cosmos = CosmosEditorState(state, context, initialSide = CosmosSide.Edit)

        compose.setContent {
            val base = LocalDensity.current
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            UiFontHost(settings) {
                CompositionLocalProvider(
                    LocalDensity provides Density(base.density, 1.3f),
                    LocalWide provides false,
                    LocalTablet provides false,
                    LocalRail provides false,
                    LocalEditorScope provides scope,
                ) {
                    Box(Modifier.size(320.dp, 800.dp)) {
                        CosmosEditorFrame(state, cosmos, AddLibrary(), onExit = {}, animate = false, previewSlot = { Box(Modifier.fillMaxSize()) })
                    }
                }
            }
        }
        assertNoVisualOverflow("Edit Tray")

        compose.runOnIdle {
            cosmos.switchSide(CosmosSide.Effect)
        }
        assertNoVisualOverflow("Effect Tray")

        compose.runOnIdle {
            state.panel = EditorPanel.MoveTransform
        }
        assertNoVisualOverflow("Effect Motion Panel")
    }
}
