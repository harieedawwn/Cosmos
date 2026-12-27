package tech.idct.clipra.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A project from before the ready-made looks went still opens, with its clips and words. */
class PlainLooksMigrationTest {
    private fun clip(id: String, type: String, start: Int, rest: String) =
        """{"id":"$id","type":"$type","startUs":$start,"durationUs":4000000,$rest}"""

    private fun source(id: String) =
        """"source":{"mediaId":"$id","inPointUs":0,"outPointUs":4000000}"""

    private val old = """
        {"version":2,"id":"p","name":"Đà Lạt","layers":[
          {"id":"L1","clips":[
            ${clip(
        "a",
        "Video",
        0,
        source("a") + """,
              "effects":[{"type":"vhs","strength":0.7},{"type":"warm"}],
              "color":{"exposure":12.0,"lut":"builtin:teal_orange"},
              "animation":{"enter":"zoom_in"}""",
    )},
            ${clip(
        "b",
        "Video",
        4000000,
        source("b") + """,
              "effects":[{"type":"glitch"},{"type":"mosaic","strength":0.5}],
              "mask":{"shape":"Oval","effect":"mosaic"},
              "color":{"lut":"imported:a1"}""",
    )},
            ${clip(
        "c",
        "Video",
        8000000,
        source("c") + """,
              "effects":[{"type":"noir"}],"mask":{"shape":"Oval","effect":"noir"}""",
    )}
          ]},
          {"id":"L2","clips":[
            ${clip(
        "t",
        "Text",
        0,
        """
              "text":{"text":"Ngày hai","size":0.1,"effect":"neon"},
              "transform":{"value":{"y":0.3}},
              "animation":{"enter":"typewriter","exit":"wave","enterUs":900000}""",
    )},
            ${clip("s", "Text", 4000000, """"text":{"text":"Hết","effect":"shadow"}""")}
          ]}
        ],"transitions":[
          {"id":"t1","layerId":"L1","cutTimeUs":4000000,"type":"cube","durationUs":800000},
          {"id":"t2","layerId":"L1","cutTimeUs":8000000,"type":"fade-black","durationUs":600000}
        ]}
    """

    private val project = ProjectJson().decode(old)

    private fun clip(id: String) = project.findClip(id)!!.second

    @Test
    fun removedTransitionsDissolveOverTheSameTime() {
        assertEquals(
            listOf("dissolve" to 800_000L, "fade-black" to 600_000L),
            project.transitions.map { it.type to it.durationUs },
        )
    }

    @Test
    fun removedEffectsGoAndTheGradeStays() {
        assertEquals(emptyList<Effect>(), clip("a").effects)
        assertEquals(ColorGrade(exposure = 12f), clip("a").color)
        assertEquals("zoom_in", clip("a").animation?.enter)
        assertEquals("imported:a1", clip("b").color?.lut)
    }

    @Test
    fun aMaskStaysWhileItHidesWithBlocksOrBlur() {
        assertEquals(listOf(Effect("mosaic", 0.5f)), clip("b").effects)
        assertEquals(MaskShape.Oval, clip("b").mask?.shape)
        assertEquals(emptyList<Effect>(), clip("c").effects)
        assertNull(clip("c").mask)
    }

    @Test
    fun textKeepsItsWordsPlaceAndPlainStyle() {
        assertEquals("Ngày hai", clip("t").text?.text)
        assertEquals(0.3f, clip("t").transform.value.y)
        assertNull(clip("t").text?.effect)
        assertEquals(
            Animation(enter = "fade", exit = "fade", enterUs = 900_000),
            clip("t").animation,
        )
        assertEquals("shadow", clip("s").text?.effect)
    }
}
