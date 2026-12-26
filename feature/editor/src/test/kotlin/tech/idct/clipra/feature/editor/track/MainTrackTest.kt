package tech.idct.clipra.feature.editor.track

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.LinkGroup
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.TextSpec
import tech.idct.clipra.core.model.edit.Edge
import tech.idct.clipra.core.model.edit.EditRejected
import tech.idct.clipra.core.model.edit.LayerTarget
import tech.idct.clipra.feature.editor.placeAbove
import tech.idct.clipra.feature.editor.placeOnTrack

/** The phone's main track keeps its clips end to end, and what is linked goes along. */
class MainTrackTest {
    private val sec = 1_000_000L
    private val film = MediaAsset("film", "content://film", MediaKind.Video, durationUs = 60 * sec)
    private val song = MediaAsset("song", "content://song", MediaKind.Audio, durationUs = 30 * sec)

    /** [length] seconds from [start], of the media from its 10th second on. */
    private fun video(id: String, start: Long, length: Long) = Clip(
        id,
        ClipType.Video,
        start * sec,
        length * sec,
        MediaRef("film", 10 * sec, (10 + length) * sec),
    )

    private fun text(id: String, start: Long, length: Long) =
        Clip(id, ClipType.Text, start * sec, length * sec, text = TextSpec(id))

    private val project = Project(
        id = "p",
        name = "P",
        media = listOf(film, song),
        layers = listOf(
            Layer("main", clips = listOf(video("a", 0, 4), video("b", 4, 3), video("c", 7, 5))),
            Layer("words", clips = listOf(text("t", 5, 1), text("free", 9, 1))),
        ),
        links = listOf(LinkGroup("l", listOf("b", "t"))),
    )

    private fun Project.places(layer: String) = layers.first { it.id == layer }.clips
        .joinToString { "${it.id} ${it.startUs / sec}-${it.endUs / sec}" }

    private fun main(id: String = "main") = LayerTarget.Existing(id)

    @Test
    fun trimmingTheEndClosesUpAndMakesRoom() {
        val shorter = TrimOnTrack("a", Edge.End, 2 * sec).apply(project)
        assertEquals("a 0-2, b 2-5, c 5-10", shorter.places("main"))
        assertEquals("t 3-4, free 9-10", shorter.places("words"))
        val longer = TrimOnTrack("a", Edge.End, 6 * sec).apply(project)
        assertEquals("a 0-6, b 6-9, c 9-14", longer.places("main"))
    }

    @Test
    fun trimmingTheStartKeepsTheClipInItsPlace() {
        val shorter = TrimOnTrack("b", Edge.Start, 5 * sec).apply(project)
        assertEquals("a 0-4, b 4-6, c 6-11", shorter.places("main"))
        assertEquals(11 * sec, shorter.findClip("b")!!.second.source!!.inPointUs)
        val longer = TrimOnTrack("b", Edge.Start, 2 * sec).apply(project)
        assertEquals("a 0-4, b 4-9, c 9-14", longer.places("main"))
        assertEquals(8 * sec, longer.findClip("b")!!.second.source!!.inPointUs)
    }

    @Test
    fun aTrimElsewhereMovesNothingElse() {
        val trimmed = TrimOnTrack("free", Edge.End, 12 * sec).apply(project)
        assertEquals("t 5-6, free 9-12", trimmed.places("words"))
        assertEquals(project.places("main"), trimmed.places("main"))
    }

    @Test
    fun aClipDroppedOnTheMainTrackGoesBetweenTheOthers() {
        val moved = MoveOnTrack("c", 0, main()).apply(project)
        assertEquals("c 0-5, a 5-9, b 9-12", moved.places("main"))
        assertEquals("the caption stays with its clip", "free 9-10, t 10-11", moved.places("words"))
        // Let go anywhere past the end, it is still the last one, with no gap.
        val last = MoveOnTrack("a", 50 * sec, main()).apply(project)
        assertEquals("b 0-3, c 3-8, a 8-12", last.places("main"))
        // Where it already is, it stays.
        val same = MoveOnTrack("b", 4 * sec + 1, main()).apply(project)
        assertEquals(project.places("main"), same.places("main"))
    }

    @Test
    fun takingAClipOffTheMainTrackLeavesNoGap() {
        val moved = MoveOnTrack("b", 20 * sec, LayerTarget.NewOnTop("top")).apply(project)
        assertEquals("a 0-4, c 4-9", moved.places("main"))
        assertEquals("b 20-23", moved.places("top"))
    }

    @Test
    fun whereAnotherClipIsInTheWayTheClipGetsItsOwnLayer() {
        val moved = MoveOnTrack("t", 9 * sec, main("words"), newId = { "new" }).apply(
            project.copy(links = emptyList()),
        )
        assertEquals("free 9-10", moved.places("words"))
        assertEquals("t 9-10", moved.places("new"))
    }

    @Test
    fun wordsDoNotGoOnTheMainTrack() {
        assertThrows(EditRejected::class.java) { MoveOnTrack("t", 0, main()).apply(project) }
    }

    @Test
    fun theMainTrackLiesOverSoundsAndUnderWords() {
        val sound = Layer(
            "s",
            clips = listOf(Clip("s1", ClipType.Audio, 0, sec, MediaRef("song", 0, sec))),
        )
        assertEquals("main", project.copy(layers = listOf(sound) + project.layers).mainTrack?.id)
        assertNull(project.copy(layers = listOf(sound, project.layers[1])).mainTrack)
        val placed = placeOnTrack(project.copy(layers = listOf(sound)), film, 0)
        assertEquals(listOf(true, false), placed.layers.map { it.clips.single().isPicture })
    }

    @Test
    fun addedVideosFollowTheMainTrackOrLieAboveAtThePlayhead() {
        val after = placeOnTrack(project, film, 3 * sec)
        assertEquals(12 * sec, after.layers.first().clips.last().startUs)
        val above = placeAbove(project, film, 3 * sec)
        assertEquals(3 * sec, above.layers.last().clips.single().startUs)
        assertEquals(project.places("main"), above.places("main"))
    }
}
