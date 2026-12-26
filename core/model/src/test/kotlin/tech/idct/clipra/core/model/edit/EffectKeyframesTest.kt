package tech.idct.clipra.core.model.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Curve
import tech.idct.clipra.core.model.Effect
import tech.idct.clipra.core.model.EffectValues
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.TextSpec
import tech.idct.clipra.core.model.at
import tech.idct.clipra.core.model.keyframeTimes

class EffectKeyframesTest {
    private val title = Clip(
        id = "t",
        type = ClipType.Text,
        startUs = 1_000_000,
        durationUs = 4_000_000,
        text = TextSpec("Cosmos"),
        effects = listOf(Effect("mosaic", 0f, mapOf("size" to 0.02f))),
    )
    private val project = Project("p", "P", layers = listOf(Layer("L1", clips = listOf(title))))

    private fun Project.t() = layers.single().clips.first()

    @Test
    fun anEffectsValuesMoveBetweenItsKeyframes() {
        var edited = ToggleEffectKeyframe("t", 0, 1_000_000).apply(project)
        edited = SetEffectValues("t", 0, EffectValues(1f, mapOf("size" to 0.2f)), 3_000_000)
            .apply(edited)
        assertEquals(listOf(0L, 2_000_000L), edited.t().keyframeTimes)

        edited = SetKeyframeCurve("t", 0, Curve.Linear).apply(edited)
        val half = edited.t().effects.at(1_000_000).single()
        assertEquals(0.5f, half.strength, 1e-6f)
        assertEquals(0.11f, half.params.getValue("size"), 1e-6f)
        assertTrue(half.keyframes.isEmpty())

        // A split keeps each half's keyframes where they were on the timeline.
        val halves = SplitClip("t", 2_000_000).apply(edited).layers.single().clips
        assertEquals(1f, halves[1].effects.at(1_000_000).single().strength, 1e-6f)

        // Taking both away leaves the last value.
        edited = ToggleEffectKeyframe("t", 0, 3_000_000).apply(edited)
        edited = ToggleEffectKeyframe("t", 0, 1_000_000).apply(edited)
        assertEquals(Effect("mosaic", 0f, mapOf("size" to 0.02f)), edited.t().effects.single())
    }

    /** The older screens set a strength for the whole clip: it shows, with keyframes too. */
    @Test
    fun aStrengthForTheWholeClipReachesEveryKeyframe() {
        var edited = ToggleEffectKeyframe("t", 0, 1_000_000).apply(project)
        edited = SetEffectStrength("t", 0, 0.6f).apply(edited)
        assertEquals(0.6f, edited.t().effects.at(2_000_000).single().strength, 0f)
    }
}
