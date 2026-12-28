package tech.idct.clipra.feature.editor.mine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import tech.idct.clipra.core.data.mine.MyCosmos
import tech.idct.clipra.core.data.mine.OpenIn
import tech.idct.clipra.core.data.mine.TrackHeight
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.cuts
import tech.idct.clipra.core.model.transitionOn
import tech.idct.clipra.feature.editor.Place
import tech.idct.clipra.feature.editor.find.Command
import tech.idct.clipra.feature.editor.find.find
import tech.idct.clipra.feature.editor.find.used
import tech.idct.clipra.feature.editor.place
import tech.idct.clipra.feature.editor.track.TrackLook
import tech.idct.clipra.feature.editor.track.TrackModel

/** What the user chose changes what is made, and the search finds what is typed. */
class OwnChoicesTest {
    private val photo = MediaAsset(
        "photo",
        "content://photo",
        MediaKind.Photo,
        "photo.jpg",
        durationUs = 0,
        width = 100,
        height = 100,
        hasAudio = false,
    )
    private val empty = Project(id = "p", name = "P")

    private fun Project.with(mine: MyCosmos) = place(this, photo, 0, Place.Track, mine)

    @Test
    fun photosLastAsLongAsChosen() {
        listOf(3, 8).forEach { seconds ->
            val clip = empty.with(MyCosmos(photoSeconds = seconds)).layers.first().clips.single()
            assertEquals(seconds * 1_000_000L, clip.durationUs)
        }
    }

    @Test
    fun newCutsGetTheChosenTransition() {
        val none = empty.with(MyCosmos()).with(MyCosmos())
        assertNull(none.transitionOn(none.cuts().single()))
        val mine = MyCosmos(transition = "dissolve")
        val joined = none.with(mine)
        val (old, new) = joined.cuts()
        // The cut that was there stays as it was.
        assertNull(joined.transitionOn(old))
        assertEquals("dissolve", joined.transitionOn(new)!!.type)
        assertNull(none.with(MyCosmos(transition = "gone")).let { it.transitionOn(it.cuts()[1]) })
    }

    @Test
    fun rowsAreAsTallAsChosen() {
        fun height(size: TrackHeight, look: TrackLook) = TrackModel.of(
            empty.with(MyCosmos()),
            look = look,
            scale = size.scale,
        ).rows.first().height
        for (look in listOf(TrackLook.Tracks, TrackLook.Layers)) {
            assert(height(TrackHeight.Thin, look) < height(TrackHeight.Normal, look))
            assert(height(TrackHeight.Normal, look) < height(TrackHeight.Large, look))
        }
    }

    @Test
    fun projectsOpenInTheChosenMode() {
        assertEquals(CosmosMode.Edit, MyCosmos(lastEffect = true).startMode)
        assertEquals(CosmosMode.Effect, MyCosmos(openIn = OpenIn.Effect).startMode)
        assertEquals(CosmosMode.Effect, MyCosmos(openIn = OpenIn.Last, lastEffect = true).startMode)
        assertEquals(CosmosMode.Edit, MyCosmos(openIn = OpenIn.Last).startMode)
    }

    @Test
    fun jumpsGoToTheNextCutOnEachSide() {
        val clip = { id: String, start: Long ->
            Clip(id, ClipType.Photo, startUs = start * 1_000_000, durationUs = 2_000_000)
        }
        val project = empty.copy(
            layers = listOf(Layer("L", clips = listOf(clip("a", 0), clip("b", 2)))),
        )
        assertEquals(2_000_000L, project.nextCut(1_000_000, later = true))
        assertEquals(4_000_000L, project.nextCut(2_000_000, later = true))
        assertEquals(0L, project.nextCut(2_000_000, later = false))
        assertNull(project.nextCut(4_000_000, later = true))
    }

    private fun command(id: String, name: String) = Command(id, name, "", 0) {}

    private val commands = listOf(
        command("tool:extract", "Tách tiếng"),
        command("tool:cutout", "Tách nền"),
        command("tool:split", "Tách"),
        command("effect:blur", "Mờ"),
        command("tool:motion", "Chuyển động"),
        command("tool:fade", "Đổ mờ"),
    )

    private fun ids(typed: String, recent: List<String> = emptyList()) =
        find(commands, typed, recent).map { it.id }

    @Test
    fun theSearchNeedsNoMarksAndPutsTheBestFirst() {
        assertEquals(listOf("tool:cutout"), ids("tach nen"))
        assertEquals(listOf("tool:cutout"), ids("  Tách NỀN "))
        assertEquals(listOf("tool:cutout"), ids("nen"))
        // Its beginning first, then a word of it, then its English name (motion).
        assertEquals(listOf("effect:blur", "tool:fade", "tool:motion"), ids("mo"))
        assertEquals(listOf("tool:motion"), ids("dong"))
        assertEquals(listOf("tool:fade"), ids("do mo"))
        // By its English name as well.
        assertEquals(listOf("effect:blur"), ids("blur"))
        assertEquals(emptyList<String>(), ids("xyz"))
    }

    @Test
    fun theLastCommandsComeFirstUnlessTheyAreNotKept() {
        val mine = MyCosmos().used("effect:blur").used("tool:split").used("effect:blur")
        assertEquals(listOf("effect:blur", "tool:split"), mine.recent)
        assertEquals(
            listOf("effect:blur", "tool:split", "tool:extract"),
            ids("", mine.recent).take(3),
        )
        assertEquals(emptyList<String>(), MyCosmos(recentCommands = false).used("a").recent)
        assertNotNull(find(commands, "", listOf("gone")).singleOrNull { it.id == "tool:split" })
    }
}
