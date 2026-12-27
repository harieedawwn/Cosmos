package tech.idct.clipra.core.model.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.idct.clipra.core.model.AudioSettings
import tech.idct.clipra.core.model.BlendMode
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.ColorGrade
import tech.idct.clipra.core.model.Curve
import tech.idct.clipra.core.model.HslShift
import tech.idct.clipra.core.model.HueRange
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.Mask
import tech.idct.clipra.core.model.MaskShape
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.ProjectJson
import tech.idct.clipra.core.model.Speed
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.core.model.colorAt
import tech.idct.clipra.core.model.isSilent
import tech.idct.clipra.core.model.keyframeTimes
import tech.idct.clipra.core.model.maskAt
import tech.idct.clipra.core.model.opacityAt
import tech.idct.clipra.core.model.transformAt
import tech.idct.clipra.core.model.volumeAt

/** Every value of a clip that can have keyframes: each by itself, and all of them at once. */
class KeyedPropertiesTest {
    private val clip = Clip(
        id = "c",
        type = ClipType.Video,
        startUs = 0,
        durationUs = 4_000_000,
        source = MediaRef("v", 0, 4_000_000),
        mask = Mask(shape = MaskShape.Oval, x = 0.2f),
    )
    private val video =
        MediaAsset("v", "content://v", MediaKind.Video, durationUs = 10_000_000, hasAudio = true)
    private val project =
        Project(
            id = "p",
            name = "Keys",
            media = listOf(video),
            layers = listOf(Layer("L1", clips = listOf(clip))),
        )

    private val Project.c get() = findClip("c")!!.second

    private fun Project.then(vararg commands: EditCommand) =
        commands.fold(this) { project, command -> command.apply(project) }

    /** A keyframe of all at the start; then one change of each at 2 s. */
    private fun animated() = project.then(
        ToggleKeyframe("c", 0, KeyframeTarget.All),
        SetTransform("c", Transform(x = 0.4f, scale = 2f, rotation = 90f), atUs = 2_000_000),
        SetBlend("c", BlendMode.Normal, 0f, atUs = 2_000_000),
        SetColor("c", ColorGrade(exposure = 80f), atUs = 2_000_000),
        SetVolume("c", 0f, atUs = 2_000_000),
        SetMask("c", clip.mask!!.copy(x = 0.8f), atUs = 2_000_000),
    )

    /** What the clip shows and plays at a time, to compare edits by. */
    private fun Clip.shown(at: Long) = listOf(
        transformAt(at).x,
        transformAt(at).scale,
        transformAt(at).rotation,
        opacityAt(at),
        colorAt(at).exposure,
        volumeAt(at),
        maskAt(at)!!.x,
    )

    private fun assertShown(expected: Clip, at: Long, actual: Clip, actualAt: Long) =
        expected.shown(at).zip(actual.shown(actualAt)).forEachIndexed { i, (a, b) ->
            assertEquals("value $i at $at", a, b, 1e-3f)
        }

    @Test
    fun aKeyframeOfAllMakesEveryLaterChangeMove() {
        val c = animated().c
        assertEquals(listOf(0f, 1f, 0f, 1f, 0f, 1f, 0.2f), c.shown(0))
        listOf(0.2f, 1.5f, 45f, 0.5f, 40f, 0.5f, 0.5f).zip(c.shown(1_000_000))
            .forEach { (wanted, got) -> assertEquals(wanted, got, 1e-4f) }
        assertEquals(listOf(0.4f, 2f, 90f, 0f, 80f, 0f, 0.8f), c.shown(2_000_000))
        KeyframeTarget.entries.forEach {
            assertEquals("$it", listOf(0L, 2_000_000L), c.keyframeTimes(it))
        }
    }

    @Test
    fun oneKeysOnlyItsOwn() {
        KeyframeTarget.entries.filter { it != KeyframeTarget.All }.forEach { target ->
            val c = ToggleKeyframe("c", 1_000_000, target).apply(project).c
            KeyframeTarget.entries.filter { it != KeyframeTarget.All }.forEach {
                val wanted = if (it == target) listOf(1_000_000L) else emptyList()
                assertEquals("$it after $target", wanted, c.keyframeTimes(it))
            }
        }
    }

    @Test
    fun aChangeToWhatIsThereAlreadyChangesNothing() {
        val before = animated()
        val c = before.c
        val after = before.then(
            SetTransform("c", c.transformAt(1_000_000), atUs = 1_000_000),
            SetBlend("c", BlendMode.Normal, c.opacityAt(1_000_000), atUs = 1_000_000),
            SetColor("c", c.colorAt(1_000_000), atUs = 1_000_000),
            SetVolume("c", c.volumeAt(1_000_000), atUs = 1_000_000),
            SetMask("c", c.maskAt(1_000_000), atUs = 1_000_000),
        )
        assertEquals(before, after)
        // Another blend mode is the whole clip's, and adds no keyframe of the opacity.
        val blended = SetBlend("c", BlendMode.Screen, c.opacityAt(1_000_000), 1_000_000)
            .apply(before).c
        assertEquals(BlendMode.Screen, blended.blend)
        assertEquals(listOf(0L, 2_000_000L), blended.keyframeTimes(KeyframeTarget.Opacity))
    }

    @Test
    fun aChangeBesideTheClipLandsOnItsEdge() {
        val c = SetTransform("c", Transform(x = 1f), atUs = 9_000_000).apply(animated()).c
        assertEquals(listOf(0L, 2_000_000L, 4_000_000L), c.keyframeTimes(KeyframeTarget.Transform))
    }

    @Test
    fun trimAndSplitKeepKeyframesOnTheTimeline() {
        val before = animated()
        val trimmed = TrimClip("c", Edge.Start, 500_000).apply(before).c
        val parts = SplitClip("c", 1_000_000) { "r" }.apply(before).layers.single().clips
        for (at in 500_000L..3_500_000L step 250_000) {
            assertShown(before.c, at, trimmed, at - 500_000)
            val part = parts.last { at >= it.startUs }
            assertShown(before.c, at, part, at - part.startUs)
        }
    }

    @Test
    fun anotherSpeedKeepsKeyframesOnTheirPictures() {
        val before = animated()
        val fast = SetSpeed("c", Speed(rate = 2.0)).apply(before)
        assertEquals(listOf(0L, 1_000_000L), fast.c.keyframeTimes(KeyframeTarget.All))
        for (at in 0L..2_000_000L step 250_000) assertShown(before.c, at * 2, fast.c, at)
        // Through a ramp and back again they are where they were.
        val ramp = SetSpeed("c", Speed(ramp = "hero")).apply(before)
        val back = SetSpeed("c", Speed()).apply(ramp)
        back.c.keyframeTimes(KeyframeTarget.All).zip(listOf(0L, 2_000_000L)).forEach { (a, b) ->
            assertEquals(b.toFloat(), a.toFloat(), 100f)
        }
    }

    @Test
    fun aCopyMovesAsTheClipDoes() {
        val before = animated()
        val copy = DuplicateClip("c") { "copy" }.apply(before).findClip("copy")!!.second
        val copied = CopiedClips.of(before, "c")
        val pasted = PasteClips(copied, 4_000_000) { "pasted" }.apply(before)
            .findClip("pasted")!!.second
        for (at in 0L..4_000_000L step 500_000) {
            assertShown(before.c, at, copy, at)
            assertShown(before.c, at, pasted, at)
        }
    }

    @Test
    fun aHeldFrameLooksAsItsMomentDid() {
        val before = animated()
        val still = FreezeFrame("c", 1_000_000) { java.util.UUID.randomUUID().toString() }
            .apply(before).layers.single().clips.single { it.speed.rate == 0.0 }
        assertTrue(still.keyframeTimes(KeyframeTarget.All).isEmpty())
        assertEquals(before.c.colorAt(1_000_000), still.color)
        assertEquals(before.c.transformAt(1_000_000), still.transform.value)
    }

    @Test
    fun aDetachedSoundTakesTheVolumeAlong() {
        val edited = ExtractAudio("c") { java.util.UUID.randomUUID().toString() }.apply(animated())
        val sound = edited.layers.flatMap { it.clips }.single { it.type == ClipType.Audio }
        assertTrue(edited.c.isSilent)
        assertEquals(0f, edited.c.volumeAt(0), 0f)
        assertEquals(0.5f, sound.volumeAt(1_000_000), 1e-4f)
        assertEquals(
            listOf(KeyframeTarget.All, KeyframeTarget.Volume),
            KeyframeTarget.entries
                .filter { sound.keyframeTimes(it).isNotEmpty() },
        )
    }

    @Test
    fun coloursMeetInTheMiddle() {
        val from = ColorGrade(hsl = mapOf(HueRange.Reds to HslShift(hue = 40f)))
        val to = ColorGrade(tone = listOf(0f, 0.5f, 0.5f, 0.75f, 1f), highlights = -50f)
        val edited = project.then(
            SetColor("c", from),
            ToggleKeyframe("c", 0, KeyframeTarget.Color),
            SetColor("c", to, atUs = 2_000_000),
            SetKeyframeCurve("c", 0, Curve.Linear),
        )
        val half = edited.c.colorAt(1_000_000)
        assertEquals(20f, half.hsl.getValue(HueRange.Reds).hue, 1e-4f)
        assertEquals(0.375f, half.tone!![1], 1e-4f)
        assertEquals(-25f, half.highlights, 1e-4f)
        // The LUT is the whole clip's.
        val graded = SetColor("c", to.copy(lut = "clipra:x"), atUs = 2_000_000).apply(edited).c
        assertEquals("clipra:x", graded.colorAt(0).lut)
        // No grade takes the keyframes too.
        val plain = SetColor("c", null).apply(edited).c
        assertNull(plain.color)
        assertTrue(plain.colorKeyframes.isEmpty())
    }

    @Test
    fun aProjectWithoutTheNewKeyframesOpensAndOneWithThemComesBack() {
        val json = ProjectJson()
        val old = json.encode(project).replace(Regex(""","(color|volume)Keyframes":\[]"""), "")
        assertTrue("colorKeyframes" !in old && "volumeKeyframes" !in old)
        assertEquals(project, json.decode(old))
        assertEquals(animated(), json.decode(json.encode(animated())))
    }

    @Test
    fun aFadeKeepsAKeyedVolume() {
        val c = SetAudio("c", AudioSettings(fadeInUs = 500_000)).apply(animated()).c
        assertEquals(0.5f, c.volumeAt(1_000_000), 1e-4f)
        assertSame(ClipType.Video, c.type)
    }
}
