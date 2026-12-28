package tech.idct.clipra.core.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Schema 2 to 3: the ready-made looks are gone. A removed transition becomes Mờ dần, a removed
 * text animation a fade; removed effects, filters, looks and text styles are dropped, and the
 * words and their place stay. Mosaic and Blur stay where a mask hides something with them.
 */
internal val plainLooks = ProjectJson.Migration { document ->
    document
        .changed("transitions") { it.eachObject(::plainTransition) }
        .changed("layers") { layers ->
            layers.eachObject { layer ->
                layer.changed("clips") { clips -> clips.eachObject(::plainClip) }
            }
        }
}

private fun plainTransition(transition: JsonObject): JsonObject =
    if (transition.word("type") in Transitions.all) {
        transition
    } else {
        JsonObject(transition + ("type" to JsonPrimitive(Transitions.DISSOLVE)))
    }

private fun plainClip(clip: JsonObject): JsonObject {
    val words = clip.word("type") in setOf(ClipType.Text.name, ClipType.TextCard.name)
    return withPlainMask(clip)
        .changed("text") { it.without("effect") { effect -> effect !in TextEffects.all } }
        .changed("color") { it.without("lut") { lut -> !lut.startsWith(Luts.IMPORTED) } }
        .changed("animation") { if (words) plainAnimation(it) else it }
}

/** The clip with the one effect its mask shows; a mask that showed a removed one goes with it. */
private fun withPlainMask(clip: JsonObject): JsonObject {
    val effects = (clip["effects"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
    val mask = clip["mask"] as? JsonObject
    val limited = mask?.word("effect") ?: effects.firstOrNull()?.word("type")
    if (limited == null) return clip
    val shaped = mask?.word("shape").let { it != null && it != MaskShape.None.name }
    val cover = effects.firstOrNull { it.word("type") == limited }
        ?.takeIf { shaped && limited in Covers.all }
        ?: return JsonObject(clip - "effects" - "mask" - "maskKeyframes")
    return JsonObject(clip + ("effects" to JsonArray(listOf(cover))))
}

private fun plainAnimation(animation: JsonElement): JsonElement {
    if (animation !is JsonObject) return animation
    val fade = JsonPrimitive(Animations.FADE)
    return JsonObject(
        animation.filterKeys { it != "loop" }.mapValues { (key, value) ->
            if (key in setOf("enter", "exit") && value !is JsonNull) fade else value
        },
    )
}

/** This object without [key] when [gone] says so of its word. */
private fun JsonElement.without(key: String, gone: (String) -> Boolean): JsonElement =
    if (this is JsonObject && word(key)?.let(gone) == true) JsonObject(this - key) else this

private fun JsonObject.word(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
