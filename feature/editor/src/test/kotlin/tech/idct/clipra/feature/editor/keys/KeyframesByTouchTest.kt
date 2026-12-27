package tech.idct.clipra.feature.editor.keys

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.center
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.engine.preview.PreviewPlayer
import tech.idct.clipra.core.engine.render.ClipGain
import tech.idct.clipra.core.engine.render.DrawnValues
import tech.idct.clipra.core.engine.render.MediaResolver
import tech.idct.clipra.core.engine.render.ProjectRender
import tech.idct.clipra.core.engine.render.drawn
import tech.idct.clipra.core.model.Animation
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Keyframe
import tech.idct.clipra.core.model.Keyframed
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.ShapeKind
import tech.idct.clipra.core.model.ShapeSpec
import tech.idct.clipra.core.model.TextSpec
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.feature.editor.EditorActions
import tech.idct.clipra.feature.editor.EditorHost
import tech.idct.clipra.feature.editor.EditorRoute
import tech.idct.clipra.feature.editor.Playback
import tech.idct.clipra.feature.editor.PreviewHandles
import tech.idct.clipra.feature.editor.RealEditor

/**
 * Keyframes as a finger makes them, in the real editor: the diamond, a change, elsewhere another
 * change, and what the compositor then draws at the start, in the middle and at the end, for the
 * preview and for an export (#21).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class KeyframesByTouchTest {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val compose = createComposeRule()

    private val open = mutableListOf<RealEditor>()

    @After
    fun tearDown() = open.forEach { it.close() }

    private val project = Project(
        id = "keys",
        name = "Keyframes",
        media = listOf(
            MediaAsset("v", "content://gone/v", MediaKind.Video, "v", END, 1080, 1920, 0, true),
            MediaAsset("p", "content://gone/p", MediaKind.Photo, "p", 0, 1080, 1920),
        ),
        layers = listOf(
            Clip("video", ClipType.Video, 0, END, MediaRef("v", 0, END)),
            Clip("photo", ClipType.Photo, 0, END, MediaRef("p", 0, END)),
            Clip("shape", ClipType.Shape, 0, END, shape = ShapeSpec(ShapeKind.Rectangle)),
            Clip("title", ClipType.Text, 0, END, text = TextSpec("Sáng nay", size = 0.2f)),
        ).map { Layer("L-${it.id}", clips = listOf(it)) },
    )

    @Test
    fun theClipMovesWhateverItIs() {
        val editor = show()
        listOf("video", "photo", "shape", "title").forEach { id ->
            editor.choose(id)
            twoKeyframes(editor, id, "transform-overlay", "Tất cả")
            assertMoves(editor, id) { it.transform.x }
        }
    }

    @Test
    fun theOpacityChanges() {
        val editor = show(CosmosMode.Effect)
        listOf("photo", "title").forEach { id ->
            editor.choose(id)
            openTool("blend")
            twoKeyframes(editor, id, "pad", "Độ mờ đục")
            assertMoves(editor, id) { it.opacity }
            compose.onNodeWithTag("panel-done").performClick()
        }
    }

    @Test
    fun theColourChanges() {
        val editor = show(CosmosMode.Effect)
        editor.choose("video")
        openTool("color")
        twoKeyframes(editor, "video", "pad", "Màu")
        assertMoves(editor, "video") { it.grade?.exposure ?: 0f }
    }

    @Test
    fun theVolumeChanges() {
        val editor = show()
        editor.choose("video")
        openTool("volume")
        twoKeyframes(editor, "video", "pad", "Âm lượng")
        val timeline = ProjectRender.timeline(editor.project, Media, 540, 960)
        val sound = timeline.layers.flatMap { it.clips }
            .first { it.id == "video" && it.volumeKeyframes.isNotEmpty() }
        val gain = ClipGain(sound.audio.volume, 0, 0, END, volumeKeyframes = sound.volumeKeyframes)
        assertBetween(gain.gainAt(FROM), gain.gainAt(MIDDLE), gain.gainAt(TO))
    }

    @Test
    fun theWaysToTheOtherKeyframesAreOneTap() {
        val editor = show()
        editor.choose("title")
        twoKeyframes(editor, "title", "transform-overlay", "Tất cả")
        compose.onNodeWithTag("keyframe-after").assertIsNotEnabled()
        compose.onNodeWithTag("keyframe-before").assertIsEnabled().performClick()
        assertEquals(FROM, editor.awaitState { it.playheadUs != TO }.playheadUs)
        compose.onNodeWithTag("keyframe-before").assertIsNotEnabled()
        compose.onNodeWithTag("keyframe-after").performClick()
        assertEquals(TO, editor.awaitState { it.playheadUs != FROM }.playheadUs)
    }

    /**
     * What was wrong (P10): a finger that brought the picture back to where it was made no edit,
     * and the clip then stayed as that finger left it, whatever its keyframes said.
     */
    @Test
    fun aGestureThatChangesNothingLeavesNothingFrozen() {
        val moving = Keyframed(
            Transform(),
            listOf(Keyframe(FROM, Transform(x = -0.2f)), Keyframe(TO, Transform())),
        )
        val editor = open(
            project.copy(
                // Only the title: the media that isn't there would make the preview start anew.
                layers = project.layers.takeLast(1).map { layer ->
                    layer.copy(clips = layer.clips.map { it.copy(transform = moving) })
                },
            ),
        )
        val host = showPreview(editor)
        val loaded = editor.project
        editor.choose("title")
        editor.goTo(TO)
        compose.waitUntil(5_000) { host.player.drawn("title", TO) != null }

        compose.onNodeWithTag("transform-overlay").performTouchInput {
            // Away and back to the middle, where the picture snaps to exactly where it was.
            val eighth = Offset(width / 8f, 0f)
            down(center)
            moveBy(-eighth)
            moveBy(-eighth)
            moveBy(eighth)
            // The way it took before the drag began doesn't count.
            moveBy(eighth - Offset(viewConfiguration.touchSlop, 0f))
            up()
        }
        compose.waitForIdle()
        assertEquals(loaded, editor.project)

        editor.goTo(FROM)
        assertEquals(-0.2f, host.player.drawn("title", FROM)!!.transform.x, 1e-4f)
        assertEquals(null, host.liveTransform)
        compose.runOnIdle { host.player.release() }
    }

    /** A title that fades in is drawn in many pieces, which all follow the finger (P13). */
    @Test
    fun aTitleThatFadesInFollowsTheFinger() {
        val editor = open(
            project.copy(
                layers = project.layers.takeLast(1).map { layer ->
                    layer.copy(
                        clips = layer.clips.map {
                            it.copy(animation = Animation(enter = "fade", exit = "fade"))
                        },
                    )
                },
            ),
        )
        val host = showPreview(editor)
        editor.choose("title")
        // While it comes in, in the middle, and while it goes out.
        listOf(200_000L, MIDDLE, END - 200_000L).forEach { at ->
            editor.goTo(at)
            compose.waitUntil(5_000) { host.player.drawn("title", at) != null }
            val before = host.player.drawn("title", at)!!.transform.x
            compose.onNodeWithTag("transform-overlay").performTouchInput {
                down(center)
                repeat(5) { moveBy(Offset(width / 20f, 0f)) }
            }
            // The player may be building the project once more; the finger's next step is drawn.
            compose.waitUntil(5_000) {
                compose.onNodeWithTag("transform-overlay")
                    .performTouchInput { moveBy(Offset(1f, 0f)) }
                host.player.drawn("title", at)!!.transform == host.liveTransform
            }
            val drawn = host.player.drawn("title", at)!!.transform
            assertTrue("at $at from $before to ${drawn.x}", drawn.x > before + 0.05f)
            compose.onNodeWithTag("transform-overlay").performTouchInput { cancel() }
            compose.waitForIdle()
        }
        compose.runOnIdle { host.player.release() }
    }

    /** Only the preview's handles on the title, with the player that would draw it. */
    private fun showPreview(editor: RealEditor): EditorHost {
        val context: Context = ApplicationProvider.getApplicationContext()
        val host = EditorHost(editor.viewModel, PreviewPlayer(context, editor.cache))
        val loaded = editor.awaitState { true }.project!!
        compose.setContent {
            Playback(host)
            val state by editor.viewModel.state.collectAsState()
            Box(Modifier.size(270.dp, 480.dp)) {
                PreviewHandles(host, loaded, loaded.findClip("title")!!.second) {
                    state.playheadUs
                }
            }
        }
        return host
    }

    /** The diamond at [FROM] with one change, then at [TO] only another change. */
    private fun twoKeyframes(editor: RealEditor, id: String, on: String, says: String) {
        editor.goTo(FROM)
        compose.onNodeWithTag("keyframe", useUnmergedTree = false)
            .assertTextContains(says, substring = true)
            .performClick()
        editor.awaitState { it.project!!.findClip(id)!!.second != project.findClip(id)!!.second }
        drag(editor, on, -50f)
        editor.goTo(TO)
        drag(editor, on, 90f)
    }

    private fun drag(editor: RealEditor, tag: String, x: Float) {
        val before = editor.project
        compose.onNodeWithTag(tag).performTouchInput {
            down(center)
            repeat(10) {
                advanceEventTime(16)
                moveBy(Offset(x / 5, 0f))
            }
            up()
        }
        compose.waitForIdle()
        editor.awaitState { it.project != before }
        compose.waitForIdle()
    }

    private fun assertMoves(editor: RealEditor, id: String, value: (DrawnValues) -> Float) {
        val seen = listOf(540 to 960, 1080 to 1920).map { (width, height) ->
            val timeline = ProjectRender.timeline(editor.project, Media, width, height)
            listOf(FROM, MIDDLE, TO).map { value(timeline.drawn(id, it)!!) }
        }
        val (preview, export) = seen
        assertEquals("$id: the export draws what the preview does", preview, export)
        assertBetween(preview[0], preview[1], preview[2])
    }

    private fun assertBetween(from: Float, middle: Float, to: Float) {
        assertTrue("moves from $from to $to", kotlin.math.abs(to - from) > 0.02f)
        assertEquals("half way from $from to $to", (from + to) / 2, middle, 0.01f)
    }

    private fun openTool(id: String) {
        compose.onNodeWithTag("tool:$id").performScrollTo().performClick()
        compose.waitForIdle()
    }

    private val RealEditor.project get() = viewModel.state.value.project!!

    private fun RealEditor.choose(id: String) {
        viewModel.select(id)
        awaitState { it.selectedClipId == id }
        compose.waitForIdle()
    }

    private fun RealEditor.goTo(timeUs: Long) {
        viewModel.seek(timeUs)
        compose.waitForIdle()
    }

    private fun open(project: Project) = RealEditor(folder, project).also { open += it }

    /** The whole editor on [project], in Vietnamese. */
    private fun show(mode: CosmosMode = CosmosMode.Edit): RealEditor {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("vi"))
        org.robolectric.RuntimeEnvironment.setQualifiers("+vi")
        val editor = open(project)
        editor.awaitState { true }
        val actions = EditorActions({}, { _, _ -> }, { _, _ -> })
        compose.setContent {
            ClipraTheme { EditorRoute(actions, startMode = mode, viewModel = editor.viewModel) }
        }
        compose.waitForIdle()
        return editor
    }

    private object Media : MediaResolver {
        override fun source(asset: MediaAsset) = "file:///${asset.id}"

        override fun image(asset: MediaAsset) = dot()

        override fun text(spec: TextSpec, card: Boolean, width: Int, height: Int) = dot()

        private fun dot() = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
    }

    private companion object {
        const val END = 4_000_000L
        const val FROM = 500_000L
        const val MIDDLE = 1_500_000L
        const val TO = 2_500_000L
    }
}
