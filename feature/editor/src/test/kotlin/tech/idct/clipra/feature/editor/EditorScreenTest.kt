package tech.idct.clipra.feature.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.feel.LocalTalkBack
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.LinkGroup
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.TextSpec
import tech.idct.clipra.feature.editor.timeline.TimelineActions
import tech.idct.clipra.feature.editor.tools.ClipTools
import tech.idct.clipra.feature.editor.tools.ToolContext
import tech.idct.clipra.feature.editor.tools.ToolGroups
import tech.idct.clipra.feature.editor.voiceover.VoiceoverActions
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** The phone's editor on a project with many layers, whose sounds lie under its main track. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class EditorScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val sec = 1_000_000L

    private fun media(id: String, name: String, kind: MediaKind) = MediaAsset(
        id,
        "content://$id",
        kind,
        name,
        durationUs = 60 * sec,
        width = 1080,
        height = 1920,
        hasAudio = kind == MediaKind.Video,
    )

    private fun clip(
        id: String,
        type: ClipType,
        start: Double,
        length: Double,
        media: String? = null,
    ) = Clip(
        id = id,
        type = type,
        startUs = (start * sec).toLong(),
        durationUs = (length * sec).toLong(),
        source = media?.let { MediaRef(it, 0, (length * sec).toLong()) },
    )

    private val project = Project(
        id = "lisbon",
        name = "Lisbon weekend",
        media = listOf(
            media("guitar", "lisbon-guitar.mp3", MediaKind.Audio),
            // Recorded in Clipra (#41), so in the voice colours.
            media("voice", "voiceover.m4a", MediaKind.Audio).copy(recorded = true),
            media("sunset", "sunset.mp4", MediaKind.Video),
            media("tram", "tram.mp4", MediaKind.Video),
            media("stamp", "stamp.png", MediaKind.Photo),
            media("alfama", "alfama.mp4", MediaKind.Video),
        ),
        layers = listOf(
            Layer("L1", clips = listOf(clip("guitar", ClipType.Audio, 0.0, 42.0, "guitar"))),
            Layer("L2", clips = listOf(clip("voice", ClipType.Audio, 16.0, 10.0, "voice"))),
            Layer(
                "L3",
                clips = listOf(
                    clip("sunset", ClipType.Video, 0.0, 9.2, "sunset"),
                    clip("tram", ClipType.Video, 9.2, 4.0, "tram"),
                ),
            ),
            Layer(
                "L4",
                clips = listOf(
                    clip("stamp", ClipType.Photo, 0.0, 3.5, "stamp"),
                    clip("alfama", ClipType.Video, 5.0, 3.5, "alfama"),
                ),
            ),
            Layer(
                "L5",
                clips = listOf(
                    clip("day-one", ClipType.Text, 6.0, 3.0).copy(text = TextSpec("Day one")),
                ),
            ),
            Layer(
                "L6",
                clips = listOf(
                    clip(
                        "cap",
                        ClipType.Caption,
                        6.0,
                        3.5,
                    ).copy(text = TextSpec("We finally made it")),
                ),
            ),
        ),
        // The caption moves and gets cut with the clip it was heard in, as on the board.
        links = listOf(LinkGroup("heard", listOf("sunset", "cap"))),
    )

    private val noop = EditorCallbacks(
        onClose = {}, onExport = {}, onTool = {}, onPlayPause = {}, onUndo = {}, onRedo = {},
        onPickVisual = {}, onPickAudio = {}, onPickReplacement = {}, onSplit = {}, onDuplicate = {},
        onDelete = {
        }, onFreeze = {}, onExtract = {}, onLayers = {}, onCrop = {}, onDismissMessage = {},
        timeline = TimelineActions({}, {}, {}, { _, _, _ -> }, { _, _, _ -> }, {}),
    )

    private val options = RoborazziOptions(
        compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.001f),
    )

    /** With the system font at 200% (#75), Export, play and the clip tools stay on screen. */
    @Test
    fun editorWithLargeFonts() {
        Locale.setDefault(Locale.US)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                ClipraTheme {
                    EditorScreen(
                        state = EditorUiState(
                            project = project,
                            loaded = true,
                            selectedClipId = "sunset",
                            playheadUs = 7_120_000,
                        ),
                        playing = false,
                        callbacks = noop,
                        preview = {},
                    )
                }
            }
        }
        compose.onNodeWithTag("export").assertIsDisplayed()
        compose.onNodeWithTag("play").assertIsDisplayed()
        compose.onNodeWithTag("clip-tools").assertIsDisplayed()
        compose.onRoot().captureRoboImage(roborazziOptions = options)
    }

    /** What the screen asked for, in order. */
    private val calls = mutableListOf<String>()

    private val recording = EditorCallbacks(
        onClose = { calls += "close" },
        onExport = { calls += "export" },
        onTool = { calls += "tool:$it" },
        onPlayPause = { calls += "play" },
        onUndo = { calls += "undo" },
        onRedo = { calls += "redo" },
        onPickVisual = { calls += "pick" },
        onPickAudio = { calls += "audio" },
        onPickReplacement = { calls += "replace" },
        onSplit = { calls += "split" },
        onDuplicate = { calls += "duplicate" },
        onDelete = { calls += "delete" },
        onFreeze = { calls += "freeze" },
        onReverse = { calls += "reverse" },
        onExtract = { calls += "extract" },
        onLinked = { calls += "linked" },
        onLayers = { calls += "layers" },
        onCrop = { calls += "crop" },
        onDismissMessage = {},
        timeline = TimelineActions(
            onSeek = {},
            onZoom = {},
            onSelect = { calls += "select:$it" },
            onMove = { id, _, _ -> calls += "move:$id" },
            onTrim = { id, _, _ -> calls += "trim:$id" },
            onAddMedia = { calls += "add" },
            onMissing = { calls += "missing:$it" },
        ),
        onKeyframe = { calls += "keyframe" },
        onVoiceover = { calls += "voiceover" },
        onAddAdjustment = { calls += "adjustment" },
        onCutLeft = { calls += "cut left" },
        onCutRight = { calls += "cut right" },
        onStepFrame = { calls += "frame:$it" },
        onMoveLayer = { layer, to -> calls += "move $layer to $to" },
        onCopy = { calls += "copy" },
        onCut = { calls += "cut" },
        onPaste = { calls += "paste" },
        onRename = { calls += "rename" },
        onPickLayer = { calls += "pick layer" },
        onPanel = { calls += "panel:$it" },
        onSplitAt = { id, at -> calls += "split $id at $at" },
        onMode = { calls += "mode:$it" },
    )

    private fun show(
        talkBack: Boolean = false,
        callbacks: EditorCallbacks = recording,
        state: () -> EditorUiState,
    ) = compose.setContent {
        CompositionLocalProvider(LocalTalkBack provides talkBack) {
            ClipraTheme { EditorScreen(state(), playing = false, callbacks, preview = {}) }
        }
    }

    private val editing = EditorUiState(
        project = project,
        loaded = true,
        selectedClipId = "sunset",
        playheadUs = 7_120_000,
    )

    /** Every command of the old strips and menus has a place, and calls its own callback. */
    @Test
    fun everyToolIsReachable() {
        var state by mutableStateOf(editing.copy(selectedClipId = null, canPaste = true))
        show { state }
        ToolGroups.forEach { group ->
            compose.onNodeWithTag("group:${group.id}").performClick()
            val there = ToolContext(project, null, canPaste = true)
            group.tools.filter { it.shown(there) }.forEach {
                compose.onNodeWithTag("tool:${it.id}").performScrollTo().performClick()
            }
            compose.onNodeWithTag("tools-back").performClick()
        }
        listOf("sunset", "stamp", "guitar", "day-one", "cap").forEach { id ->
            state = editing.copy(selectedClipId = id, canPaste = true)
            compose.waitForIdle()
            ClipTools.filter { it.shown(ToolContext(project, id, canPaste = true)) }.forEach {
                compose.onNodeWithTag("tool:${it.id}").performScrollTo().performClick()
            }
        }
        listOf("export", "play", "keyframe", "close", "mode:Effect", "add-media").forEach {
            state = editing
            compose.onNodeWithTag(it).performClick()
        }
        val opened = calls.toSet()
        // Captions with captions in the project go on to editing them, as the route decides; the
        // text layer has the whole Audio and Speed screens behind the panels.
        val tools = EditorTool.entries - setOf(EditorTool.CaptionsEdit, EditorTool.Speed)
        assertEquals(emptyList<String>(), tools.map { "tool:$it" } - opened)
        val others = listOf(
            "close", "export", "play", "audio", "replace", "split", "duplicate", "delete",
            "freeze", "reverse", "extract", "linked", "layers", "crop", "add", "keyframe",
            "voiceover", "adjustment", "cut left", "cut right", "frame:true", "frame:false",
            "move L3 to 3", "move L3 to 1", "copy", "cut", "paste", "rename", "pick layer",
            "panel:Volume", "panel:Speed", "mode:Effect",
        )
        assertEquals(emptyList<String>(), others - opened)
    }

    /** Only what fits the clip is offered: a title has no speed, a sound no colour. */
    @Test
    fun theToolsFitTheClip() {
        fun ids(clip: String) =
            ClipTools.filter { it.shown(ToolContext(project, clip, false)) }.map { it.id }
        assertEquals(
            listOf("split", "speed", "volume", "color", "effects", "delete"),
            ids("sunset").take(6),
        )
        assertTrue(ids("day-one").none { it in listOf("speed", "volume", "extract", "crop") })
        assertTrue(ids("guitar").none { it in listOf("color", "effects", "mask", "blend") })
        assertTrue("paste" !in ids("sunset"))
    }

    @Test
    fun choosingAClipSwapsTheToolsAndTheArrowSwapsThemBack() {
        var state by mutableStateOf(editing.copy(selectedClipId = null))
        show { state }
        compose.onNodeWithTag("main-tools").assertIsDisplayed()
        state = editing
        compose.waitForIdle()
        compose.onNodeWithTag("clip-tools").assertIsDisplayed()
        compose.onNodeWithTag("main-tools").assertDoesNotExist()
        compose.onNodeWithTag("tools-back").performClick()
        assertEquals(listOf("select:null"), calls)
    }

    /** A screen reader finds each clip, chooses it, and gets the petals as a list. */
    @Test
    fun aScreenReaderFindsTheClips() {
        Locale.setDefault(Locale.US)
        show(talkBack = true) { editing }
        // Type, name, duration and layer, then "selected" from the state.
        compose.onNodeWithContentDescription("Video sunset.mp4, 9.2s, layer L3").assertIsSelected()
        compose.onNodeWithContentDescription("Voiceover voiceover.m4a, 10.0s, layer L2")
            .assertExists()
        compose.onNodeWithTag("clip:tram").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("select:tram", calls.last())
        compose.onNodeWithTag("clip:sunset").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithTag("petal-row:delete").performClick()
        assertEquals("delete", calls.last())
    }

    /** Gone originals (#213): the clip says so, and a tap on it asks to find the file. */
    @Test
    fun aMissingClipAsksToFindItsFile() {
        Locale.setDefault(Locale.US)
        val gone = editing.copy(
            missingMedia = setOf("tram", "alfama", "stamp"),
            previewOnlyMedia = setOf("tram"),
        )
        show(talkBack = true) { gone }
        compose.onNodeWithContentDescription(
            "Video tram.mp4, 4.0s, layer L3, Original missing: the export leaves it out",
        ).assertExists()
        compose.onNodeWithContentDescription("Video alfama.mp4, 3.5s, layer L4, Missing media")
            .assertExists()
        // alfama is right under the playhead: under the ruler, the caption's and the title's row.
        compose.onNodeWithTag("tracks").performTouchInput {
            click(Offset(centerX, (28 + 2 * 40 + 20).dp.toPx()))
        }
        assertEquals(listOf("select:alfama", "missing:alfama"), calls)
        compose.onRoot().captureRoboImage(roborazziOptions = options)
    }

    private fun showVoiceover(panel: VoiceoverState, actions: VoiceoverActions? = null) {
        compose.setContent {
            ClipraTheme {
                EditorScreen(
                    state = EditorUiState(
                        project = project,
                        loaded = true,
                        playheadUs = 16_000_000,
                        voiceover = panel,
                    ),
                    playing = panel.recording,
                    callbacks = actions?.let {
                        EditorCallbacks(
                            onClose = {}, onExport = {}, onTool = {}, onPlayPause = {},
                            onUndo = {}, onRedo = {}, onPickVisual = {}, onPickAudio = {},
                            onPickReplacement = {}, onSplit = {}, onDuplicate = {},
                            onDelete = {}, onFreeze = {}, onExtract = {}, onLayers = {},
                            onCrop = {}, onDismissMessage = {},
                            timeline = noop.timeline,
                            voiceover = it,
                        )
                    } ?: noop,
                    preview = {},
                )
            }
        }
    }

    /** A meter's worth of speech-like levels, in dBFS. */
    private val levels = List(40) { -42f + 30f * kotlin.math.abs(kotlin.math.sin(it * 0.45f)) }

    @Test
    fun voiceoverReady() {
        Locale.setDefault(Locale.US)
        var recorded = 0
        var closed = 0
        showVoiceover(
            VoiceoverState(),
            VoiceoverActions(onRecord = { recorded++ }, onStop = {}, onDiscard = {}, onClose = {
                closed++
            }),
        )
        compose.onNodeWithTag("main-tools").assertDoesNotExist()
        compose.onNodeWithText(
            "Recording lands on the first free layer at the playhead. Cleanup runs offline " +
                "while you keep editing.",
        ).assertExists()
        compose.onRoot().captureRoboImage(roborazziOptions = options)
        compose.onNodeWithTag("voiceover-record").performClick()
        compose.onNodeWithTag("voiceover-close").performClick()
        assertEquals(1, recorded)
        assertEquals(1, closed)
    }

    @Test
    fun voiceoverRecording() {
        Locale.setDefault(Locale.US)
        var stopped = 0
        var discarded = 0
        showVoiceover(
            VoiceoverState(recording = true, elapsedUs = 4_200_000, levels = levels),
            VoiceoverActions(
                onRecord = {},
                onStop = { stopped++ },
                onDiscard = { discarded++ },
                onClose = {},
            ),
        )
        compose.onNodeWithTag("voiceover-time").assertTextEquals("00:04.20")
        compose.onNodeWithContentDescription("Level ${levels.last().roundToInt()} dB")
            .assertExists()
        compose.onRoot().captureRoboImage(roborazziOptions = options)
        compose.onNodeWithTag("voiceover-stop").performClick()
        compose.onNodeWithTag("voiceover-discard").performClick()
        assertEquals(1, stopped)
        assertEquals(1, discarded)
    }

    /** Every voiceover label fits in Vietnamese (#76). */
    @Test
    @Config(qualifiers = "vi-w390dp-h844dp-xhdpi")
    fun voiceoverRecordingInVietnamese() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        showVoiceover(VoiceoverState(recording = true, elapsedUs = 4_200_000, levels = levels))
        compose.onNodeWithText("Dừng").assertExists()
        compose.onRoot().captureRoboImage(roborazziOptions = options)
    }

    @Test
    @Config(qualifiers = "vi-w390dp-h844dp-xhdpi")
    fun voiceoverReadyInVietnamese() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        showVoiceover(VoiceoverState())
        compose.onNodeWithText("Bắt đầu thu").assertExists()
        compose.onRoot().captureRoboImage(roborazziOptions = options)
    }

    /**
     * The transport on a narrow phone and with large fonts (#354): no text broken or cut, the
     * timecode always shown, nothing over anything else, and Play in the middle.
     */
    @Test
    fun theTransportFitsNarrowPhones() {
        Locale.setDefault(Locale.US)
        assertEquals(emptyList<String>(), transportAtEachSize())
    }

    @Test
    @Config(qualifiers = "vi-w390dp-h844dp-xhdpi")
    fun theTransportFitsNarrowPhonesInVietnamese() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        assertEquals(emptyList<String>(), transportAtEachSize())
    }

    /** What is wrong with the transport at 360 and 390 dp, each at 100, 130 and 200%. */
    private fun transportAtEachSize(): List<String> {
        var width by mutableStateOf(390.dp)
        var fontScale by mutableFloatStateOf(1f)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                ClipraTheme {
                    Box(modifier = Modifier.width(width).fillMaxHeight()) {
                        EditorScreen(
                            state = EditorUiState(
                                project = project,
                                loaded = true,
                                selectedClipId = "sunset",
                                playheadUs = 7_120_000,
                            ),
                            playing = false,
                            callbacks = noop,
                            preview = {},
                        )
                    }
                }
            }
        }
        val rows = listOf(360, 390).flatMap { dp -> listOf(1f, 1.3f, 2f).map { dp to it } }
        return rows.flatMap { (dp, scale) ->
            width = dp.dp
            fontScale = scale
            compose.waitForIdle()
            val problems = compose.transportProblems(
                within = "transport",
                fullSize = mapOf(
                    "play" to 44.dp,
                    "undo" to 48.dp,
                    "redo" to 48.dp,
                    "keyframe" to 48.dp,
                ),
            )
            val row = compose.onNodeWithTag("transport").getUnclippedBoundsInRoot()
            val play = compose.onNodeWithTag("play").getUnclippedBoundsInRoot()
            val off = (play.left + play.right - row.left - row.right) / 2
            val centred = if (abs(off.value) >
                0.5f
            ) {
                listOf("play $off off the middle")
            } else {
                listOf()
            }
            (problems + centred).map { "$dp dp at ${(scale * 100).roundToInt()}%: $it" }
        }
    }
}
