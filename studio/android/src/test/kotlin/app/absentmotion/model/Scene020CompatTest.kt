package app.absentmotion.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies that a project saved by Cosmos 0.2.0 — including standard layers,
 * keyframes, effects, and legacy drawing/3D model/bones/puppet/sprite/physics
 * layers whose authoring screens were removed in P20 — still parses and opens cleanly.
 */
class Scene020CompatTest {
    @Test fun sceneSavedBy020OpensCleanly() {
        val xml = """
            <scene title="Cosmos 0.2.0 Project" width="1080" height="1920" fps="60" totalTime="5000" bgcolor="#ff141418">
                <shape id="1" label="Card" startTime="0" endTime="5000" s=".rect" fillType="color">
                    <transform>
                        <location value="540.0,960.0,0.0">
                            <kf t="0.0" v="540.0,960.0,0.0"/>
                            <kf t="1.0" v="540.0,800.0,0.0" e="cubicBezier 0.2 0.0 0.2 1.0"/>
                        </location>
                        <opacity value="1.0"/>
                    </transform>
                    <fillColor value="#ffff5c28"/>
                    <effect id="absent.gaussianblur">
                        <property name="strength" type="float" value="0.15"/>
                    </effect>
                </shape>
                <text id="2" label="Title" startTime="250" endTime="4500" size="48.0" align="center">
                    <content>Xin chao Cosmos</content>
                    <transform><location value="540.0,420.0,0.0"/></transform>
                    <effect id="absent.textphysics">
                        <property name="gravity" type="float" value="1.0"/>
                    </effect>
                </text>
                <audio id="3" label="Voice" startTime="0" endTime="5000" src="media://voice.wav">
                    <transform/>
                </audio>
                <drawing id="4" label="Legacy Sketch" startTime="0" endTime="3000">
                    <transform><location value="540.0,960.0,0.0"/></transform>
                </drawing>
                <model id="5" label="Legacy 3D Model" startTime="0" endTime="3000" src="media://cube.glb">
                    <transform><location value="540.0,960.0,0.0"/></transform>
                </model>
                <shape id="6" label="Legacy Rigged" startTime="0" endTime="4000" s=".rect" fillType="color">
                    <transform><location value="540.0,960.0,0.0"/></transform>
                    <effect id="absent.bones"/>
                    <effect id="absent.puppet"/>
                    <effect id="absent.spritecontroller"/>
                    <effect id="absent.collider2d"/>
                </shape>
            </scene>
        """.trimIndent()

        val scene = Scene.parse(xml)

        assertEquals("Cosmos 0.2.0 Project", scene.title)
        assertEquals(1080, scene.width)
        assertEquals(1920, scene.height)
        assertEquals(60, scene.fps)
        assertEquals(5000, scene.totalTime)
        assertEquals(6, scene.layers.size)

        val card = scene.layer(1L)
        assertNotNull(card)
        assertEquals("shape", card!!.kind)
        assertEquals(1, card.effects.size)
        assertEquals("absent.gaussianblur", card.effects[0]["id"])

        val title = scene.layer(2L)
        assertNotNull(title)
        assertEquals("text", title!!.kind)
        assertEquals("absent.textphysics", title.effects.single()["id"])

        assertEquals("audio", scene.layer(3L)?.kind)
        assertEquals("drawing", scene.layer(4L)?.kind)
        assertEquals("model", scene.layer(5L)?.kind)

        val rigged = scene.layer(6L)
        assertNotNull(rigged)
        assertEquals(
            listOf("absent.bones", "absent.puppet", "absent.spritecontroller", "absent.collider2d"),
            rigged!!.effects.map { it["id"] },
        )

        // Round-trip serialization preserves every layer and effect cleanly.
        val reparsed = Scene.parse(scene.toXml())
        assertEquals(scene.layers.size, reparsed.layers.size)
        assertTrue(reparsed.layer(4L)?.kind == "drawing")
        assertTrue(reparsed.layer(5L)?.kind == "model")
        assertEquals(4, reparsed.layer(6L)?.effects?.size)
    }
}
