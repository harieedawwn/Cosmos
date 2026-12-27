package tech.idct.clipra.core.model.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Covers
import tech.idct.clipra.core.model.Effect
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.Mask
import tech.idct.clipra.core.model.MaskShape
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.cover

/** A mask (#27) and what it hides with, blocks or a blur. */
class MaskCommandsTest {
    private fun clip(id: String) =
        Clip(id, ClipType.Photo, 0, 1_000_000, MediaRef(id, 0, 1_000_000))

    private val project = Project(
        id = "p",
        name = "p",
        layers = listOf(
            Layer("L1", clips = listOf(clip("a"))),
            Layer("L2", clips = listOf(clip("locked")), locked = true),
        ),
    )
    private val oval = Mask(MaskShape.Oval, feather = 0.05f, effect = Covers.MOSAIC)
    private val masked = SetMask("a", oval, Covers.MOSAIC).apply(project)

    private fun Project.clip(id: String) = findClip(id)!!.second

    @Test
    fun aMaskComesWithItsCoverAtFullStrengthAndTakesItAway() {
        assertEquals(oval, masked.clip("a").mask)
        assertEquals(listOf(Effect(Covers.MOSAIC, 1f)), masked.clip("a").effects)
        val none = SetMask("a", null).apply(masked).clip("a")
        assertNull(none.mask)
        assertEquals(emptyList<Effect>(), none.effects)
    }

    @Test
    fun aCoverKeepsItsSettingsUntilAnotherTakesItsPlace() {
        var edited = SetCoverStrength("a", 0.5f).apply(masked)
        edited = SetCoverParam("a", Covers.MOSAIC_SIZE, 0.12f).apply(edited)
        val set = Effect(Covers.MOSAIC, 0.5f, mapOf(Covers.MOSAIC_SIZE to 0.12f))
        edited = SetMask("a", oval.copy(invert = true), Covers.MOSAIC).apply(edited)
        assertEquals(set, edited.clip("a").cover)
        edited = SetMask("a", oval.copy(effect = Covers.BLUR), Covers.BLUR).apply(edited)
        assertEquals(listOf(Effect(Covers.BLUR, 1f)), edited.clip("a").effects)
    }

    @Test
    fun aCoverShowsOnlyInsideAMask() {
        val effects = listOf(Effect(Covers.BLUR, 1f))
        assertNull(Covers.drawn(effects, null))
        assertNull(Covers.drawn(effects, Mask(MaskShape.None)))
        assertNull(Covers.drawn(effects, oval))
        assertEquals(effects[0], Covers.drawn(effects, oval.copy(effect = Covers.BLUR)))
    }

    @Test
    fun refusals() {
        assertThrows(EditRejected::class.java) {
            SetMask("locked", oval, Covers.MOSAIC).apply(project)
        }
        assertThrows(EditRejected::class.java) { SetCoverStrength("a", 1f).apply(project) }
        assertThrows(IllegalArgumentException::class.java) {
            SetMask("a", oval, "sparkle").apply(project)
        }
    }
}
