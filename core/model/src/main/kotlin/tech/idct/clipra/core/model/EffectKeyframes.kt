package tech.idct.clipra.core.model

import kotlinx.serialization.Serializable

/** What an effect is set to at one moment: its strength and its parameters. */
@Serializable
data class EffectValues(val strength: Float, val params: Map<String, Float> = emptyMap())

/** The effect's settings with their keyframes, in clip time. */
val Effect.keyed: Keyframed<EffectValues>
    get() = Keyframed(EffectValues(strength, params), keyframes)

/** The effect with the settings and keyframes of [keyed]. */
fun Effect.with(keyed: Keyframed<EffectValues>): Effect = copy(
    strength = keyed.value.strength,
    params = keyed.value.params,
    keyframes = keyed.keyframes,
)

/** The effect with one strength for the whole clip, its other settings kept. */
fun Effect.withStrength(strength: Float): Effect = with(
    keyed.mapped { it.copy(strength = strength.coerceIn(0f, 1f)) },
)

/** The effect with [key] at one [value] for the whole clip, its other settings kept. */
fun Effect.withParam(key: String, value: Float): Effect = with(
    keyed.mapped { it.copy(params = it.params + (key to value)) },
)

private fun <T> Keyframed<T>.mapped(change: (T) -> T) =
    Keyframed(change(value), keyframes.map { it.copy(value = change(it.value)) })

/** The effect as it is at [clipTimeUs], with plain settings; itself when it has no keyframes. */
fun Effect.at(clipTimeUs: Long): Effect {
    if (keyframes.isEmpty()) return this
    val now = keyed.at(clipTimeUs, Keyframes::effect)
    return copy(strength = now.strength, params = now.params, keyframes = emptyList())
}

/** Every effect as it is at [clipTimeUs]; the same list when none has keyframes. */
fun List<Effect>.at(clipTimeUs: Long): List<Effect> =
    if (none { it.keyframes.isNotEmpty() }) this else map { it.at(clipTimeUs) }
