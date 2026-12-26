package tech.idct.clipra.feature.editor

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Looper
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaMetadataRetriever
import org.robolectric.shadows.util.DataSource
import tech.idct.clipra.core.data.db.ProjectIndexDao
import tech.idct.clipra.core.data.db.ProjectIndexEntry
import tech.idct.clipra.core.data.project.OpenProjects
import tech.idct.clipra.core.data.project.ProjectFiles
import tech.idct.clipra.core.data.project.ProjectRepository
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.engine.media.Cutouts
import tech.idct.clipra.core.engine.media.DecodedSounds
import tech.idct.clipra.core.engine.media.LastingAccess
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.engine.media.MediaImporter
import tech.idct.clipra.core.engine.media.Proxies
import tech.idct.clipra.core.engine.media.ReversedSounds
import tech.idct.clipra.core.engine.media.ReversedVideos
import tech.idct.clipra.core.engine.media.SoundAnalyzer
import tech.idct.clipra.core.engine.media.Stabilizer
import tech.idct.clipra.core.engine.media.VoiceCleaner
import tech.idct.clipra.core.engine.media.VoiceRecorder
import tech.idct.clipra.core.engine.preview.PreviewPlayer
import tech.idct.clipra.core.engine.render.MediaResolver
import tech.idct.clipra.core.engine.render.ProjectRender
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Curve
import tech.idct.clipra.core.model.Effect
import tech.idct.clipra.core.model.EffectValues
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.ProjectJson
import tech.idct.clipra.core.model.Recordings
import tech.idct.clipra.core.model.ShapeKind
import tech.idct.clipra.core.model.SharedCopies
import tech.idct.clipra.core.model.TextSpec
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.core.model.at
import tech.idct.clipra.core.models.ModelStore
import tech.idct.clipra.feature.editor.panel.EditorPanel
import tech.idct.clipra.feature.editor.panel.turnedInto
import tech.idct.clipra.feature.editor.track.mainTrack
import java.io.File

/**
 * Edit and Effect are two looks at one project: going between them changes nothing in it, and
 * what is made in one is there in the other. Also the sound of a video that isn't in the project.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class EditorModesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The editor's work that outlives it, apart from the autosaver, so a test can wait for it. */
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var cache: MediaCache
    private lateinit var work: TestProxyWork

    /** A project as New project makes it: one empty layer. */
    private val project = Project(id = "modes", name = "Lisbon weekend")

    @Before
    fun setUp() {
        work = TestProxyWork(context)
        cache = MediaCache(folder.newFolder("cache"))
    }

    @After
    fun tearDown() {
        work.close(background)
        scope.cancel()
        background.cancel()
    }

    /** A title that flies in with a curve, made as the Motion panel makes it. */
    @Test
    fun aKeyframedTitleIsTheSameAfterFiveTimesBetweenTheModes() {
        val editor = editor()
        editor.awaitState { true }
        val host = host(editor, CosmosMode.Effect)
        val panel = panelActions(host)
        val id = editor.addText("Sáng nay")!!
        editor.awaitState { it.project!!.findClip(id) != null }
        editor.select(id)
        editor.seek(500_000)
        panel.motion.onKeyframe(id)
        panel.motion.onTransform(id, Transform(x = -0.3f, y = 0.2f, scale = 0.5f))
        editor.seek(2_000_000)
        panel.motion.onKeyframe(id)
        panel.motion.onTransform(id, Transform(x = 0.1f, rotation = 20f))
        panel.motion.onCurve(id, 500_000, Curve.Bounce)
        panel.effects.onAdd(id, "blur")
        panel.effects.onKeyframe(id, 0)
        panel.effects.onValues(id, 0, EffectValues(0.2f))
        val made = editor.awaitState {
            it.project!!.findClip(id)!!.second.effects.singleOrNull()?.strengthAt(2_000_000) == 0.2f
        }
        editor.zoom(1.5f)
        val before = editor.awaitState { it.dpPerSecond != made.dpPerSecond }
        val document = ProjectJson().encode(before.project!!)
        val drawn = values(before.project!!, 540, 960)

        val callbacks = editorCallbacks(host, noPickers, {}, {})
        repeat(5) {
            callbacks.onMode(CosmosMode.Edit)
            assertEquals(CosmosMode.Edit, host.mode)
            callbacks.onEffect()
            assertEquals(CosmosMode.Effect, host.mode)
        }
        callbacks.onMode(CosmosMode.Edit)

        val after = editor.awaitState { true }
        // The chosen clip, the playhead, the zoom and what can be undone are in here too.
        assertEquals(before, after)
        assertEquals(document, ProjectJson().encode(after.project!!))
        // The preview's compositor and the export's are told the same.
        assertEquals(drawn, values(after.project!!, 1080, 1920))
        assertTrue(drawn.map { it.first }.distinct().size > 20)
        editor.undo()
        editor.awaitState { it.project != after.project }
    }

    /** The look goes to a tapped clip, or to every clip, in one step each. */
    @Test
    fun aLookIsGivenInOneUndoStep() {
        val editor = editor()
        editor.awaitState { true }
        val host = host(editor, CosmosMode.Edit)
        val callbacks = editorCallbacks(host, noPickers, {}, {})
        val ids = List(3) {
            editor.addText("Chữ $it")!!.also { id ->
                editor.awaitState { state -> state.project!!.findClip(id) != null }
            }
        }
        val looks = { state: EditorUiState ->
            ids.map { id -> state.project!!.findClip(id)!!.second.effects.map { it.type } }
        }
        editor.select(ids[0])
        editor.awaitState { it.selectedClipId == ids[0] }
        callbacks.quick.onEffect("blur")
        val blurred = listOf("blur")
        val none = emptyList<String>()
        editor.awaitState { looks(it) == listOf(blurred, none, none) }

        callbacks.quick.onCopyLook()
        assertNull(host.panel)
        callbacks.timeline.onSelect(ids[1])
        editor.awaitState { looks(it) == listOf(blurred, blurred, none) }
        // The clip it comes from stays chosen, and a tap beside the clips gives nothing.
        callbacks.timeline.onSelect(null)
        assertEquals(ids[0], editor.state.value.selectedClipId)
        editor.undo()
        editor.awaitState { looks(it) == listOf(blurred, none, none) }

        callbacks.quick.onLookForAll()
        assertNull(host.lookFrom)
        editor.awaitState { looks(it) == listOf(blurred, blurred, blurred) }
        editor.undo()
        editor.awaitState { looks(it) == listOf(blurred, none, none) }
    }

    @Test
    fun aDoubleTapOpensWhatTheKindWasLastChangedWith() {
        val editor = editor()
        editor.awaitState { true }
        val host = host(editor, CosmosMode.Edit)
        val quick = editorCallbacks(host, noPickers, {}, {}).quick
        val id = editor.addText("Sáng nay")!!
        editor.awaitState { it.project!!.findClip(id) != null }
        editor.select(id)
        editor.awaitState { it.selectedClipId == id }
        host.openPanel(EditorPanel.Blend)
        host.panel = null
        quick.onLastPanel(id)
        assertEquals(EditorPanel.Blend, host.panel)
        // The mode is remembered too, for who opens projects in the last one.
        host.mode = CosmosMode.Effect
        assertTrue(editor.mine.now.lastEffect)
    }

    @Test
    fun snappingIsTheUsersEverywhere() {
        val editor = editor()
        editor.awaitState { it.snap }
        editor.mine.change { it.copy(snapping = false) }
        editor.awaitState { !it.snap }
        editor.setSnap(true)
        assertTrue(editor.mine.now.snapping)
        editor.awaitState { it.snap }
    }

    @Test
    fun aShapeIsAddedChosenAndChanged() {
        val editor = editor()
        editor.awaitState { true }
        val host = host(editor, CosmosMode.Effect)

        editorCallbacks(host, noPickers, {}, {}).onAddShape()

        val state = editor.awaitState { it.selectedClipId != null }
        assertEquals(EditorPanel.Shape, host.panel)
        val shape = state.project!!.findClip(state.selectedClipId!!)!!.second.shape!!
        val oval = shape.turnedInto(ShapeKind.Oval)
        panelActions(host).onShape(state.selectedClipId!!, oval)
        editor.awaitState { it.project!!.findClip(state.selectedClipId!!)!!.second.shape == oval }
        // A line shows its outline only, so it is given one; back from it, there is a fill again.
        val line = oval.turnedInto(ShapeKind.Line)
        assertNotNull(line.stroke)
        assertNotNull(line.turnedInto(ShapeKind.Rectangle).fill)
    }

    @Test
    fun aLookTakesThePlaceOfTheOneBeforeAndLeavesOtherEffects() {
        val editor = editor()
        editor.awaitState { true }
        val panel = panelActions(host(editor, CosmosMode.Effect))
        val id = editor.addText("Sáng nay")!!
        editor.awaitState { it.project!!.findClip(id) != null }

        panel.color.onLook(id, "warm", 0.8f)
        panel.effects.onAdd(id, "blur")
        panel.color.onLook(id, "noir", 0.5f)
        val types = { state: EditorUiState ->
            state.project!!.findClip(id)!!.second.effects.map { it.type }
        }
        editor.awaitState { types(it) == listOf("noir", "blur") }
        panel.color.onLook(id, null, 0.5f)
        editor.awaitState { types(it) == listOf("blur") }
    }

    @Test
    fun theSoundOfAnOutsideVideoComesWithoutItsPicture() {
        val editor = editor()
        editor.awaitState { true }

        editor.importSound(listOf(video("concert", sound = true)))

        val state = editor.awaitState { s ->
            !s.importing && s.project!!.layers.any { it.clips.isNotEmpty() }
        }
        val project = state.project!!
        val clip = project.layers.flatMap { it.clips }.single()
        assertEquals(ClipType.Audio, clip.type)
        assertEquals(4_000_000L, clip.durationUs)
        assertEquals(MediaKind.Video, project.asset(clip.source!!.mediaId)!!.kind)
        assertTrue(project.hasSound)
        assertTrue(project.mainTrack!!.clips.isEmpty())
        assertNull(state.message)
    }

    @Test
    fun aVideoWithoutSoundIsRefused() {
        val editor = editor()
        editor.awaitState { true }

        editor.importSound(listOf(video("screen", sound = false)))

        val state = editor.awaitState { !it.importing && it.message != null }
        assertEquals(EditorMessage.SilentVideo, state.message)
        assertTrue(state.project!!.layers.all { it.clips.isEmpty() })
    }

    private fun Effect.strengthAt(timeUs: Long) = at(timeUs).strength

    private fun host(editor: EditorViewModel, mode: CosmosMode) =
        EditorHost(editor, PreviewPlayer(context, cache), mutableStateOf(mode))
            .also { it.actions = EditorActions({}, { _, _ -> }, { _, _ -> }) }

    private val noPickers = EditorPickers({}, {}, {}, {}, {}, {})

    /** What the compositor is told of every clip, 30 times a second, in a frame of this size. */
    private fun values(project: Project, width: Int, height: Int): List<Pair<Any, Any>> {
        val timeline = ProjectRender.timeline(project, Words, width, height)
        val clips = timeline.layers.flatMap { it.clips }
        assertTrue(clips.isNotEmpty())
        return (0L until timeline.durationUs step 33_333).flatMap { time ->
            clips.map { it.motionAt(time, it.transformAt(time)) to it.effectsAt(time) }
        }
    }

    private object Words : MediaResolver {
        override fun source(asset: MediaAsset): String? = null

        override fun image(asset: MediaAsset): Bitmap? = null

        override fun text(spec: TextSpec, card: Boolean, width: Int, height: Int): Bitmap =
            Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
    }

    /** A 4 s video named [name], with a sound track when [sound], as a picked file. */
    private fun video(name: String, sound: Boolean): Uri {
        val file = File(folder.newFolder(name), "$name.mp4")
            .apply { writeBytes(ByteArray(4_096) { (it * name.length).toByte() }) }
        val uri = Uri.fromFile(file)
        val source = DataSource.toDataSource(context, uri)
        ShadowMediaMetadataRetriever.addMetadata(
            source,
            MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO,
            "yes",
        )
        if (sound) {
            ShadowMediaMetadataRetriever.addMetadata(
                source,
                MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO,
                "yes",
            )
        }
        ShadowMediaMetadataRetriever.addMetadata(
            source,
            MediaMetadataRetriever.METADATA_KEY_DURATION,
            "4000",
        )
        return uri
    }

    private fun editor(): EditorViewModel {
        val files = ProjectFiles(folder.newFolder("projects"))
        files.write(project)
        val copies = SharedCopies(File(folder.root, "shared"))
        val recordings = Recordings(File(folder.root, Recordings.FOLDER))
        val repository =
            ProjectRepository(files, NoIndex, { 0L }, Dispatchers.IO, copies, recordings)
        val voices = VoiceCleaner(context, cache, ModelStore(folder.newFolder("models")))
        val proxies = Proxies(context, cache)
        return EditorViewModel(
            context = context,
            projects = OpenProjects(repository, scope),
            importer = MediaImporter(context, cache, proxies, copies, LastingAccess.of(context)),
            mediaCache = cache,
            proxies = proxies,
            voices = voices,
            analyzer = SoundAnalyzer(cache, voices),
            recorder = VoiceRecorder(context, recordings),
            cutouts = Cutouts(context, cache),
            stabilizer = Stabilizer(context, cache),
            reversedSounds = ReversedSounds(context, cache),
            reversedVideos = ReversedVideos(context, cache),
            decodedSounds = DecodedSounds(context, cache),
            appScope = background,
            savedState = SavedStateHandle(mapOf("projectId" to project.id)),
        )
    }

    /** Runs the main looper until [done], while the editor's work off the main thread ends. */
    private fun EditorViewModel.awaitState(done: (EditorUiState) -> Boolean): EditorUiState {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (state.value.loaded && done(state.value)) return state.value
            Thread.sleep(10)
        }
        error("The editor never got there: ${state.value}")
    }

    /** Home's index, which the editor doesn't read. */
    private object NoIndex : ProjectIndexDao {
        override fun observeAll(): Flow<List<ProjectIndexEntry>> = flowOf(emptyList())

        override suspend fun get(id: String): ProjectIndexEntry? = null

        override suspend fun upsert(entry: ProjectIndexEntry) = Unit

        override suspend fun delete(id: String) = Unit
    }
}
