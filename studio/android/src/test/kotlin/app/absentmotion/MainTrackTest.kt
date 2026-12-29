package app.absentmotion

import app.absentmotion.editor.EditHistory
import app.absentmotion.editor.MainTrack
import app.absentmotion.editor.inARow
import app.absentmotion.model.Layer
import app.absentmotion.model.Scene
import app.absentmotion.model.XmlNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MainTrackTest {

    private fun clip(id: Long, startMs: Int, endMs: Int, label: String = "Clip $id"): Layer = Layer(
        XmlNode(
            "shape",
            linkedMapOf(
                "id" to "$id",
                "label" to label,
                "startTime" to "$startMs",
                "endTime" to "$endMs",
                "fillType" to "color",
                "s" to ".rect",
            ),
        ),
    )

    private fun title(id: Long, startMs: Int, endMs: Int, text: String = "Title $id"): Layer = Layer(
        XmlNode(
            "text",
            linkedMapOf(
                "id" to "$id",
                "label" to text,
                "startTime" to "$startMs",
                "endTime" to "$endMs",
            ),
            listOf(XmlNode("content", text = text)),
        ),
    )

    private fun baseScene(withField: Boolean = true): Scene {
        val attr = if (withField) """ mainTrack="true"""" else ""
        return Scene.parse(
            """
            <scene title="Test" width="1080" height="1920" fps="30" totalTime="9000" bgcolor="#ff121113"$attr>
              <shape id="1" label="A" startTime="0" endTime="2999" fillType="color" s=".rect"/>
              <shape id="2" label="B" startTime="3000" endTime="5999" fillType="color" s=".rect"/>
              <shape id="3" label="C" startTime="6000" endTime="8999" fillType="color" s=".rect"/>
              <text id="10" label="T2" startTime="3500" endTime="4999"><content>T2</content></text>
              <audio id="20" label="BGM" startTime="0" endTime="9000" src="content://audio/song"/>
            </scene>
            """.trimIndent(),
        )
    }

    private fun assertNoGapNoOverlap(scene: Scene, context: String) {
        val clips = MainTrack.clips(scene)
        if (clips.isEmpty()) return
        assertEquals("$context: first clip must start at frame 0", 0, clips.first().startTime)
        for (i in 0 until clips.lastIndex) {
            val a = clips[i]
            val b = clips[i + 1]
            assertEquals(
                "$context: gap or overlap between clip ${a.id} (${a.startTime}..${a.endTime}) and ${b.id} (${b.startTime}..${b.endTime})",
                a.endTime + 1,
                b.startTime,
            )
            assertTrue("$context: clip ${a.id} must show at least 1 frame", scene.drawnFrames(a.startTime, a.endTime) >= 1)
        }
        val last = clips.last()
        assertTrue("$context: last clip must show at least 1 frame", scene.drawnFrames(last.startTime, last.endTime) >= 1)
    }

    @Test
    fun sceneWithoutMainTrackFieldStillOpensAndWorks() {
        val oldScene = baseScene(withField = false)
        assertFalse(oldScene.mainTrack)
        assertEquals(listOf(1L, 2L, 3L), MainTrack.clips(oldScene).map { it.id })

        val deleted = MainTrack.delete(oldScene, 2L)
        assertTrue(deleted.mainTrack)
        assertEquals(listOf(1L, 3L), MainTrack.clips(deleted).map { it.id })
        assertNoGapNoOverlap(deleted, "delete on legacy scene")
    }

    @Test
    fun insertAtStartMiddleAndEndClosesGapsAndCarriesTitle() {
        val scene = baseScene()
        val insertedMiddle = MainTrack.insert(scene, clip(4L, 0, 1999), index = 1)
        assertEquals(listOf(1L, 4L, 2L, 3L), MainTrack.clips(insertedMiddle).map { it.id })
        assertNoGapNoOverlap(insertedMiddle, "insert middle")
        // Clip 2 shifted from 3000 -> 5000, so title T2 shifted from 3500 -> 5500.
        assertEquals(5500, insertedMiddle.layer(10L)?.startTime)

        val insertedStart = MainTrack.insert(insertedMiddle, clip(5L, 0, 999), index = 0)
        assertEquals(listOf(5L, 1L, 4L, 2L, 3L), MainTrack.clips(insertedStart).map { it.id })
        assertNoGapNoOverlap(insertedStart, "insert start")
        assertEquals(6500, insertedStart.layer(10L)?.startTime)

        val insertedEnd = MainTrack.insert(insertedStart, clip(6L, 0, 1499))
        assertEquals(listOf(5L, 1L, 4L, 2L, 3L, 6L), MainTrack.clips(insertedEnd).map { it.id })
        assertNoGapNoOverlap(insertedEnd, "insert end")
    }

    @Test
    fun deleteClosesGapAndCarriesOverlayOnFollowingClip() {
        val scene = baseScene().add(title(11L, 6500, 7500, "T3"))
        val after = MainTrack.delete(scene, 2L)
        assertEquals(listOf(1L, 3L), MainTrack.clips(after).map { it.id })
        assertNoGapNoOverlap(after, "after delete")
        // Clip 3 shifted left by 3000ms (6000 -> 3000), so T3 moves 6500 -> 3500.
        assertEquals(3500, after.layer(11L)?.startTime)
        // Title inside deleted clip is preserved (never silently lost).
        assertEquals(3500, after.layer(10L)?.startTime)
        // Soundtrack stays independent at 0..9000.
        assertEquals(0, after.layer(20L)?.startTime)
        assertEquals(9000, after.layer(20L)?.endTime)
    }

    @Test
    fun trimBothEndsRipplesFollowingClipsAndCarriesOverlays() {
        val scene = baseScene().add(title(11L, 6500, 7500, "T3"))
        // Trim clip 2 end from frame 179 (5999ms) to frame 149 (4999ms): -1000ms ripple.
        val trimmedEnd = MainTrack.trimEnd(scene, 2L, newEndFrame = 149)
        assertNoGapNoOverlap(trimmedEnd, "trimEnd")
        assertEquals(4999, trimmedEnd.layer(2L)?.endTime)
        assertEquals(5000, trimmedEnd.layer(3L)?.startTime)
        assertEquals(5500, trimmedEnd.layer(11L)?.startTime)
        assertEquals(3500, trimmedEnd.layer(10L)?.startTime)

        // Trim clip 2 start forward from frame 90 (3000ms) to frame 105 (3500ms): -500ms duration.
        val trimmedStart = MainTrack.trimStart(trimmedEnd, 2L, newStartFrame = 105)
        assertNoGapNoOverlap(trimmedStart, "trimStart")
        assertEquals(3000, trimmedStart.layer(2L)?.startTime)
        assertEquals(4499, trimmedStart.layer(2L)?.endTime)
        assertEquals(4500, trimmedStart.layer(3L)?.startTime)
        assertEquals(5000, trimmedStart.layer(11L)?.startTime)
        // Overlay T2 started 500ms into clip 2; trimming 500ms off start keeps it glued to frame 0 of clip 2.
        assertEquals(3000, trimmedStart.layer(10L)?.startTime)
    }

    @Test
    fun moveOverTwoNeighboursReordersAndCarriesAttachedTitle() {
        val scene = baseScene()
        // Move clip A (index 0) past B and C to index 2 -> [B, C, A].
        val movedRight = MainTrack.move(scene, 1L, targetIndex = 2)
        assertEquals(listOf(2L, 3L, 1L), MainTrack.clips(movedRight).map { it.id })
        assertNoGapNoOverlap(movedRight, "move 0->2")
        // B moved 3000 -> 0, so T2 (originally 3500) moved 3500 -> 500!
        assertEquals(500, movedRight.layer(10L)?.startTime)

        // Move clip A back from index 2 to index 0 -> [A, B, C].
        val movedBack = MainTrack.move(movedRight, 1L, targetIndex = 0)
        assertEquals(listOf(1L, 2L, 3L), MainTrack.clips(movedBack).map { it.id })
        assertNoGapNoOverlap(movedBack, "move 2->0")
        assertEquals(3500, movedBack.layer(10L)?.startTime)
    }

    @Test
    fun undoRestoresIdenticalScene() {
        var current = baseScene()
        val history = EditHistory({ current }, { next, _ -> current = next })
        val snapshotBefore = current.layers.map { Triple(it.id, it.startTime, it.endTime) }

        history.edit(null, MainTrack.move(current, 1L, 2))
        history.endGesture()
        assertEquals(listOf(2L, 3L, 1L), MainTrack.clips(current).map { it.id })

        history.edit(null, MainTrack.trimEnd(current, 2L, 60))
        history.endGesture()
        history.edit(null, MainTrack.delete(current, 3L))
        history.endGesture()

        org.junit.Assert.assertNotNull(history.undo())
        org.junit.Assert.assertNotNull(history.undo())
        org.junit.Assert.assertNotNull(history.undo())
        assertEquals(snapshotBefore, current.layers.map { Triple(it.id, it.startTime, it.endTime) })
    }

    @Test
    fun twoHundredRandomEditsLeaveNoGapAndNoOverlap() {
        val rng = Random(2026_23)
        var scene = baseScene()
        var nextId = 100L
        repeat(200) { step ->
            val clips = MainTrack.clips(scene)
            val action = if (clips.size <= 1) 0 else rng.nextInt(6)
            scene = when (action) {
                0 -> {
                    val frames = rng.nextInt(5, 90)
                    val endMs = scene.frameEnd(frames - 1)
                    val at = rng.nextInt(0, clips.size + 1)
                    MainTrack.insert(scene, clip(nextId++, 0, endMs), index = at)
                }
                1 -> MainTrack.delete(scene, clips[rng.nextInt(clips.size)].id)
                2 -> {
                    val target = clips[rng.nextInt(clips.size)]
                    val s = scene.firstShownFrame(target.startTime)
                    val e = scene.lastShownFrame(target.endTime)
                    val cut = rng.nextInt(s, e + 1)
                    MainTrack.trimStart(scene, target.id, cut)
                }
                3 -> {
                    val target = clips[rng.nextInt(clips.size)]
                    val s = scene.firstShownFrame(target.startTime)
                    val e = scene.lastShownFrame(target.endTime)
                    val nextEnd = rng.nextInt(s, e + 45)
                    MainTrack.trimEnd(scene, target.id, nextEnd)
                }
                4 -> {
                    val target = clips[rng.nextInt(clips.size)]
                    MainTrack.move(scene, target.id, rng.nextInt(clips.size))
                }
                else -> {
                    val target = clips[rng.nextInt(clips.size)]
                    val s = scene.firstShownFrame(target.startTime)
                    val e = scene.lastShownFrame(target.endTime)
                    if (e - s >= 2) MainTrack.split(scene, target.id, rng.nextInt(s + 1, e), nextId++)
                    else scene
                }
            }
            assertNoGapNoOverlap(scene, "step $step (action $action)")
        }
        assertTrue(MainTrack.clips(scene).isNotEmpty())
    }

    @Test
    fun cutOnBeatsCutsEveryOneTwoFourEightBeats() {
        val beats = List(20) { (it + 1) * 500.0 } // 500ms per beat (120 BPM)
        val scene = baseScene()
        val cut1 = MainTrack.cutOnBeats(scene, beats, everyBeats = 1)
        assertNoGapNoOverlap(cut1, "every 1 beat")
        assertEquals(listOf(500, 1000, 1500), MainTrack.clips(cut1).map { it.endTime + 1 })

        val cut2 = MainTrack.cutOnBeats(scene, beats, everyBeats = 2)
        assertNoGapNoOverlap(cut2, "every 2 beats")
        assertEquals(listOf(500, 1500, 2500), MainTrack.clips(cut2).map { it.endTime + 1 })

        val cut4 = MainTrack.cutOnBeats(scene, beats, everyBeats = 4)
        assertNoGapNoOverlap(cut4, "every 4 beats")
        assertEquals(listOf(500, 2500, 4500), MainTrack.clips(cut4).map { it.endTime + 1 })
    }

    @Test
    fun multiplePickedVideosLandSequentiallyInTappedOrder() {
        val scene = Scene.parse("""<scene title="Multi" width="1080" height="1920" fps="30" totalTime="0" bgcolor="#ff121113"/>""")
            .withMainTrack(true)
            .add(clip(1L, 0, 999))
            .add(clip(2L, 0, 1999))
            .add(clip(3L, 0, 1499))
        val sequential = scene.inARow(listOf(2L, 1L, 3L))
        assertEquals(0, sequential.layer(2L)?.startTime)
        assertEquals(2000, sequential.layer(1L)?.startTime)
        assertEquals(3000, sequential.layer(3L)?.startTime)
    }
}
