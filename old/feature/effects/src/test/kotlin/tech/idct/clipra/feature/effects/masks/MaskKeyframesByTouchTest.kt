package tech.idct.clipra.feature.effects.masks

import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.center
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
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
import tech.idct.clipra.core.engine.media.FaceFinder
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.engine.render.MediaResolver
import tech.idct.clipra.core.engine.render.ProjectRender
import tech.idct.clipra.core.engine.render.drawn
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Effect
import tech.idct.clipra.core.model.FaceBox
import tech.idct.clipra.core.model.FaceSample
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.Mask
import tech.idct.clipra.core.model.MaskShape
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Recordings
import tech.idct.clipra.core.model.SharedCopies
import tech.idct.clipra.core.model.TextSpec
import java.io.File
import kotlin.math.abs

/**
 * A mask keyed by touch (#21): the diamond at one moment, the mask dragged there and at another,
 * and what the compositor then limits the effect to, for the preview and for an export.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class MaskKeyframesByTouchTest {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val compose = createComposeRule()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun theMaskMovesBetweenTwoKeyframes() {
        val photo = MediaAsset("p", "content://gone/p", MediaKind.Photo, "p", 0, 1080, 1920)
        // Large, so that a finger in the middle takes the mask and none of its handles.
        val mask = Mask(MaskShape.Oval, y = 0.5f, width = 0.8f, height = 0.8f, effect = "mosaic")
        val clip = Clip(
            "photo",
            ClipType.Photo,
            0,
            4_000_000,
            MediaRef("p", 0, 4_000_000),
            effects = listOf(Effect("mosaic", 1f)),
            mask = mask,
        )
        val layers = listOf(Layer("L1", clips = listOf(clip)))
        val project = Project("masks", "Masks", media = listOf(photo), layers = layers)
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
        // The board opens at the editor's playhead, so it is opened once for each moment.
        val boards = listOf(FROM, TO).map { at ->
            val open = mapOf("projectId" to project.id, "clipId" to clip.id, "playheadUs" to at)
            MasksViewModel(projects, FollowFaces(NoFaces), cache, scope, SavedStateHandle(open))
        }
        var board by mutableStateOf(boards[0])
        compose.setContent {
            ClipraTheme { key(board) { MasksDestination({}, board) } }
        }
        val awaitEdit = { from: Project ->
            compose.waitUntil(5_000) {
                shadowOf(Looper.getMainLooper()).idle()
                session.project != from
            }
            compose.waitForIdle()
        }
        // In parts of the preview, which is much wider than the picture.
        val drag = { part: Float ->
            val before = session.project
            compose.onNodeWithTag("mask-overlay").performTouchInput {
                down(center)
                repeat(5) { moveBy(Offset(part * width / 5, 0f)) }
                up()
            }
            awaitEdit(before)
        }
        compose.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            boards.all { it.state.value.clip != null }
        }

        compose.onNodeWithTag("mask-keyframe").performScrollTo().performClick()
        awaitEdit(project)
        drag(-0.02f)
        compose.runOnIdle { board = boards[1] }
        compose.waitForIdle()
        drag(0.05f)

        val (preview, export) = listOf(540 to 960, 1080 to 1920).map { (width, height) ->
            val timeline = ProjectRender.timeline(session.project, Dots, width, height)
            listOf(FROM, (FROM + TO) / 2, TO).map { timeline.drawn(clip.id, it)!!.mask!!.x }
        }
        assertEquals(preview, export)
        val (start, middle, end) = preview
        assertTrue("moves from $start to $end", abs(end - start) > 0.02f)
        assertEquals((start + end) / 2, middle, 0.01f)
    }

    private object NoFaces : FaceFinder {
        override fun find(
            asset: MediaAsset,
            clip: Clip,
            atUs: Long,
            near: FaceBox?,
            onProgress: (Float) -> Unit,
            stopped: () -> Boolean,
        ): List<FaceSample>? = null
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
        const val FROM = 500_000L
        const val TO = 2_500_000L
    }
}
