package tech.idct.clipra.feature.effects.color

import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.center
import androidx.compose.ui.test.centerY
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import tech.idct.clipra.core.data.db.ProjectIndexDao
import tech.idct.clipra.core.data.db.ProjectIndexEntry
import tech.idct.clipra.core.data.project.OpenProjects
import tech.idct.clipra.core.data.project.ProjectFiles
import tech.idct.clipra.core.data.project.ProjectRepository
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.engine.render.MediaResolver
import tech.idct.clipra.core.engine.render.ProjectRender
import tech.idct.clipra.core.engine.render.drawn
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Recordings
import tech.idct.clipra.core.model.SharedCopies
import tech.idct.clipra.core.model.TextSpec
import java.io.File

/**
 * The colour keyed by touch on the full Colour screen (P13): the same diamond as over the Colour
 * panel, a slider, the way to the other keyframe, and what the compositor then draws.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class ColorKeyframesByTouchTest {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val compose = createComposeRule()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun theColourChangesBetweenTwoKeyframes() {
        val video = MediaAsset("v", "content://gone/v", MediaKind.Video, "v", END, 1080, 1920)
        val clip = Clip("video", ClipType.Video, START, END, MediaRef("v", 0, END))
        val layers = listOf(Layer("L1", clips = listOf(clip)))
        val project = Project("colour", "Colour", media = listOf(video), layers = layers)
        val files = ProjectFiles(folder.newFolder("projects")).also { it.write(project) }
        val repository = ProjectRepository(
            files,
            NoIndex,
            { 0L },
            Dispatchers.IO,
            SharedCopies(File(folder.root, "shared")),
            Recordings(File(folder.root, Recordings.FOLDER)),
        )
        val projects = OpenProjects(repository, scope)
        val cache = MediaCache(folder.newFolder("cache"))
        val session = runBlocking { projects.acquire(project.id) }!!
        val context: Context = ApplicationProvider.getApplicationContext()
        // The board opens at the editor's playhead, so it is opened once for each moment.
        val boards = listOf(FROM, TO).map { at ->
            val open = mapOf("projectId" to project.id, "clipId" to clip.id, "playheadUs" to at)
            ColorViewModel(context, projects, cache, scope, SavedStateHandle(open))
        }
        var board by mutableStateOf(boards[0])
        compose.setContent {
            ClipraTheme { key(board) { ColorDestination({}, board) } }
        }
        val awaitEdit = { from: Project ->
            compose.waitUntil(5_000) {
                shadowOf(Looper.getMainLooper()).idle()
                session.project != from
            }
            compose.waitForIdle()
        }
        // The exposure, at a part of its slider's width.
        val expose = { part: Float ->
            val before = session.project
            compose.onNodeWithTag("color-adjust:0").performTouchInput {
                down(center)
                moveTo(Offset(width * (part + 0.5f) / 2, centerY))
                moveTo(Offset(width * part, centerY))
                up()
            }
            awaitEdit(before)
        }
        compose.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            boards.all { it.state.value.clip != null }
        }

        compose.onNodeWithTag("keyframe").performClick()
        awaitEdit(project)
        expose(0.4f)
        compose.runOnIdle { board = boards[1] }
        compose.waitForIdle()
        expose(0.7f)

        val (preview, export) = listOf(540 to 960, 1080 to 1920).map { (width, height) ->
            val timeline = ProjectRender.timeline(session.project, Dots, width, height)
            listOf(FROM, (FROM + TO) / 2, TO).map { timeline.drawn(clip.id, it)!!.grade!!.exposure }
        }
        assertEquals(preview, export)
        val (start, middle, end) = preview
        assertTrue("goes from $start to $end", end - start > 10f)
        assertEquals((start + end) / 2, middle, 0.5f)

        // On the second one now; the way to the first shows its colour and lights the diamond.
        compose.onNodeWithTag("keyframe-after").assertIsNotEnabled()
        compose.onNodeWithTag("keyframe-before").assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(FROM, board.state.value.playheadUs)
        assertEquals(start, board.state.value.grade.exposure, 0.01f)
        compose.onNodeWithTag("keyframe-before").assertIsNotEnabled()
        // Tapped on a keyframe, the diamond takes it away.
        val both = session.project
        compose.onNodeWithTag("keyframe").performClick()
        awaitEdit(both)
        assertEquals(1, session.project.findClip(clip.id)!!.second.colorKeyframes.size)
    }

    private object Dots : MediaResolver {
        override fun source(asset: MediaAsset) = "file:///${asset.id}"

        override fun image(asset: MediaAsset) = dot()

        override fun text(spec: TextSpec, card: Boolean, width: Int, height: Int) = dot()

        private fun dot() = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
    }

    private object NoIndex : ProjectIndexDao {
        override fun observeAll(): Flow<List<ProjectIndexEntry>> = flowOf(emptyList())

        override suspend fun get(id: String): ProjectIndexEntry? = null

        override suspend fun upsert(entry: ProjectIndexEntry) = Unit

        override suspend fun delete(id: String) = Unit
    }

    private companion object {
        /** The clip starts later than the project, as keyframes are in its own time. */
        const val START = 1_000_000L
        const val END = 4_000_000L
        const val FROM = 1_500_000L
        const val TO = 3_500_000L
    }
}
