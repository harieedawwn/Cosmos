package tech.idct.clipra.core.engine.render

import android.graphics.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import tech.idct.clipra.core.model.AudioSettings
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.ColorGrade
import tech.idct.clipra.core.model.Format
import tech.idct.clipra.core.model.FrameRate
import tech.idct.clipra.core.model.Keyframe
import tech.idct.clipra.core.model.Keyframed
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Speed
import tech.idct.clipra.core.model.TextSpec
import tech.idct.clipra.core.model.Transform

/** Which edits take a new composition: only those that change the sound, the length or the format. */
class CompositionPlanTest {
    private val resolver = object : MediaResolver {
        override fun source(asset: MediaAsset): String = "/proxies/${asset.id}.mp4"
        override fun image(asset: MediaAsset): Bitmap? = null
        override fun text(spec: TextSpec, card: Boolean, width: Int, height: Int): Bitmap? = null
    }

    private val clip =
        Clip("a", ClipType.Video, 0, 4_000_000, MediaRef("v", 1_000_000, 5_000_000))
    private val silent =
        Clip("s", ClipType.Video, 0, 2_000_000, MediaRef("mute", 0, 2_000_000))

    private fun project(vararg clips: Clip, over: List<Clip> = listOf(silent)) = Project(
        id = "p",
        name = "Plan",
        media = listOf(
            MediaAsset(
                "v",
                "content://v",
                MediaKind.Video,
                durationUs = 9_000_000,
                hasAudio = true,
            ),
            MediaAsset(
                "mute",
                "content://m",
                MediaKind.Video,
                durationUs = 9_000_000,
                hasAudio = false,
            ),
        ),
        layers = listOf(Layer("L1", clips = clips.toList()), Layer("L2", clips = over)),
    )

    private fun plan(project: Project) =
        CompositionFactory.plan(ProjectRender.timeline(project, resolver, 360, 640), null)

    private val before = plan(project(clip))

    @Test
    fun anEditOfThePictureKeepsTheComposition() {
        val moved = Transform(x = 0.2f)
        val edits = mapOf(
            "colour" to project(clip.copy(color = ColorGrade(exposure = 20f))),
            "move" to project(clip.copy(transform = Keyframed(moved))),
            "keyframe" to project(
                clip.copy(transform = Keyframed(moved, listOf(Keyframe(0, moved)))),
            ),
            "opacity" to project(clip.copy(opacity = Keyframed(0.5f))),
            "text" to project(
                clip,
                over = listOf(Clip("t", ClipType.Text, 0, 1_000_000, text = TextSpec("Hi"))),
            ),
            "a silent clip moved" to
                project(clip, over = listOf(silent.copy(startUs = 1_000_000))),
            "a silent clip gone" to project(clip, over = emptyList()),
        )
        for ((edit, project) in edits) assertEquals(edit, before, plan(project))
    }

    @Test
    fun aSplitSoundsTheSame() {
        val first = clip.copy(durationUs = 1_500_000, source = MediaRef("v", 1_000_000, 2_500_000))
        val second = clip.copy(
            id = "b",
            startUs = 1_500_000,
            durationUs = 2_500_000,
            source = MediaRef("v", 2_500_000, 5_000_000),
        )
        assertEquals(before, plan(project(first, second)))
        val quieter = second.copy(audio = AudioSettings(volume = 0.5f))
        assertNotEquals(before, plan(project(first, quieter)))
    }

    @Test
    fun soundLengthAndFormatTakeANewOne() {
        val edits = mapOf(
            "volume" to project(clip.copy(audio = AudioSettings(volume = 0.5f))),
            "fade" to project(clip.copy(audio = AudioSettings(fadeOutUs = 500_000))),
            "trim" to project(
                clip.copy(durationUs = 3_000_000, source = MediaRef("v", 1_000_000, 4_000_000)),
            ),
            "speed" to project(clip.copy(speed = Speed(rate = 2.0), durationUs = 2_000_000)),
            "another place" to project(clip.copy(startUs = 500_000)),
            "rate" to project(clip).copy(format = Format(frameRate = FrameRate.Fps60)),
        )
        for ((edit, project) in edits) assertNotEquals(edit, before, plan(project))
    }
}
