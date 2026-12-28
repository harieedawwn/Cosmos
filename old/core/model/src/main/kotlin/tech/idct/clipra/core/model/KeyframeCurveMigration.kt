package tech.idct.clipra.core.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Schema 1 to 2: a keyframe's `easing` name becomes the `curve` that moves the same. */
internal val keyframeCurves = ProjectJson.Migration { document ->
    document.changed("layers") { layers ->
        layers.eachObject { layer ->
            layer.changed("clips") { clips -> clips.eachObject(::clipWithCurves) }
        }
    }
}

private fun clipWithCurves(clip: JsonObject): JsonObject = clip
    .changed("transform") { it.withCurves() }
    .changed("opacity") { it.withCurves() }
    .changed("maskKeyframes") { it.eachObject(::keyframeWithCurve) }

private fun JsonElement.withCurves(): JsonElement =
    (this as? JsonObject)?.changed("keyframes") { it.eachObject(::keyframeWithCurve) } ?: this

private fun keyframeWithCurve(keyframe: JsonObject): JsonObject {
    val name = (keyframe["easing"] as? JsonPrimitive)?.contentOrNull ?: return keyframe
    val curve = (Easing.entries.firstOrNull { it.name == name } ?: Easing.EaseInOut).curve
    val numbers = JsonObject(
        mapOf(
            "x1" to JsonPrimitive(curve.x1),
            "y1" to JsonPrimitive(curve.y1),
            "x2" to JsonPrimitive(curve.x2),
            "y2" to JsonPrimitive(curve.y2),
        ),
    )
    return JsonObject(keyframe - "easing" + ("curve" to numbers))
}

internal fun JsonObject.changed(key: String, change: (JsonElement) -> JsonElement): JsonObject {
    val old = this[key] ?: return this
    return JsonObject(this + (key to change(old)))
}

internal fun JsonElement.eachObject(change: (JsonObject) -> JsonObject): JsonElement =
    if (this is JsonArray) JsonArray(map { if (it is JsonObject) change(it) else it }) else this
