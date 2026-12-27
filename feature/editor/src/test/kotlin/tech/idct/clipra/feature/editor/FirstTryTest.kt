package tech.idct.clipra.feature.editor

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import java.io.File

/**
 * What was just added is chosen, in both modes, so its keyframe button and its petals are there
 * at once: added in the real editor by a finger (P13).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class FirstTryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val compose = createComposeRule()

    private var open: RealEditor? = null

    @After
    fun tearDown() {
        open?.close()
    }

    private val video = Clip("video", ClipType.Video, 0, END, MediaRef("v", 0, END))
    private val project = Project(
        id = "first",
        name = "First try",
        media = listOf(
            MediaAsset("v", "content://gone/v", MediaKind.Video, "v", END, 1080, 1920, 0, true),
        ),
        layers = listOf(Layer("L1", clips = listOf(video))),
    )

    @Test
    fun aNewTitleIsChosenInEffect() {
        val editor = show(CosmosMode.Effect)
        add("add-text")
        assertChosen(editor, ClipType.Text)
    }

    @Test
    fun aNewShapeIsChosenInEffect() {
        val editor = show(CosmosMode.Effect)
        add("add-shape")
        assertChosen(editor, ClipType.Shape)
    }

    @Test
    fun aNewPhotoIsChosenInEffect() {
        val editor = show(CosmosMode.Effect)
        add("add-visual")
        assertChosen(editor, ClipType.Photo)
    }

    @Test
    fun aNewTitleIsChosenInEdit() {
        val editor = show(CosmosMode.Edit)
        compose.onNodeWithTag("group:text").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("tool:add-text").performScrollTo().performClick()
        assertChosen(editor, ClipType.Text)
    }

    @Test
    fun aNewPhotoOnALayerIsChosenInEdit() {
        val editor = show(CosmosMode.Edit)
        compose.onNodeWithTag("group:layer").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("tool:add-layer").performScrollTo().performClick()
        assertChosen(editor, ClipType.Photo)
    }

    /** At the end of the main track, where the button is and the playhead then stands. */
    @Test
    fun aNewPhotoOnTheMainTrackIsChosenInEdit() {
        val editor = show(CosmosMode.Edit)
        editor.viewModel.seek(END)
        compose.waitForIdle()
        compose.onNodeWithTag("add-media").performClick()
        assertChosen(editor, ClipType.Photo)
    }

    /** The clip just added is chosen, and its keyframe button works at the first tap. */
    private fun assertChosen(editor: RealEditor, type: ClipType) {
        compose.waitUntil(10_000) {
            editor.awaitState { true }.project!!.layers.sumOf { it.clips.size } == 2
        }
        val state = editor.awaitState { !it.importing }
        compose.waitForIdle()
        val added = state.project!!.layers.flatMap { it.clips }.single { it.id != video.id }
        assertEquals(type, added.type)
        assertEquals(added.id, editor.viewModel.state.value.selectedClipId)
        assertNull(editor.viewModel.state.value.message)
        compose.onNodeWithTag("keyframe").assertIsEnabled().performClick()
        val keyed = editor.awaitState { state.project != it.project }
        assertEquals(1, keyed.project!!.findClip(added.id)!!.second.transform.keyframes.size)
    }

    /** The button under the layers, then the petal [id]. */
    private fun add(id: String) {
        compose.onNodeWithTag("add-media").performClick()
        compose.waitForIdle()
        val petal = compose.onNodeWithTag("petal:$id", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        compose.onNodeWithTag("petal-menu").performTouchInput {
            click(
                Offset(
                    ((petal.left + petal.right) / 2).toPx(),
                    ((petal.top + petal.bottom) / 2).toPx(),
                ),
            )
        }
        compose.waitForIdle()
    }

    /** The whole editor on [project]; every picker hands over one photo at once. */
    private fun show(mode: CosmosMode): RealEditor {
        val editor = RealEditor(folder, project).also { open = it }
        editor.awaitState { true }
        val pickers = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?,
                ) {
                    dispatchResult(requestCode, listOf(photo()))
                }
            }
        }
        val actions = EditorActions({}, { _, _ -> }, { _, _ -> })
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides pickers) {
                ClipraTheme { EditorRoute(actions, startMode = mode, viewModel = editor.viewModel) }
            }
        }
        compose.waitForIdle()
        return editor
    }

    private fun photo(): Uri {
        val file = File(folder.newFolder("camera"), "tram.png")
        file.outputStream().use {
            Bitmap.createBitmap(60, 80, Bitmap.Config.ARGB_8888)
                .compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        val provider = Robolectric.setupContentProvider(PhotoPickerProvider::class.java, "media")
        provider.items["7"] = PhotoPickerProvider.Item(file, "image/png", 0L)
        return PhotoPickerProvider.uri("7")
    }

    private companion object {
        const val END = 4_000_000L
    }
}
