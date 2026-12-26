package tech.idct.clipra.feature.editor.panel

import androidx.annotation.StringRes
import java.text.Normalizer
import tech.idct.clipra.core.designsystem.pad.PadAxis
import tech.idct.clipra.core.model.EffectValues
import tech.idct.clipra.core.model.Filters
import tech.idct.clipra.feature.editor.R

/** One value of an effect, on the pad in percent; it can have keyframes. */
internal class EffectValue(
    val id: String,
    @param:StringRes val label: Int,
    val axis: PadAxis,
    val get: (EffectValues) -> Float,
    val set: EffectValues.(Float) -> EffectValues,
)

/** An effect the panel offers: a new one is a line in [EffectKinds]. */
internal class EffectKind(val type: String, val values: List<EffectValue>)

private val Strength = EffectValue(
    "strength",
    R.string.editor_effect_strength,
    PadAxis(0f..100f, Filters.DEFAULT_STRENGTH * 100, unit = 0.5f, snaps = listOf(50f), step = 1f),
    { it.strength },
) { copy(strength = it) }

private val BlockSize = EffectValue(
    "size",
    R.string.editor_effect_block,
    PadAxis(2f..20f, Filters.DEFAULT_MOSAIC_SIZE * 100, unit = 0.05f, step = 0.1f),
    { it.params[Filters.MOSAIC_SIZE] ?: Filters.DEFAULT_MOSAIC_SIZE },
) { copy(params = params + (Filters.MOSAIC_SIZE to it)) }

/** The base's effects, the ones that change most first. */
internal val EffectKinds: List<EffectKind> =
    (Filters.stylized + Filters.looks).map { type ->
        EffectKind(type, if (type == "mosaic") listOf(Strength, BlockSize) else listOf(Strength))
    }

/** Whether [name] has [typed] in it, with or without the marks: "am" finds "Ấm". */
internal fun nameMatches(name: String, typed: String): Boolean =
    plain(typed.trim()) in plain(name)

private fun plain(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
    .replace(MARKS, "")
    .lowercase()
    .replace('đ', 'd')

private val MARKS = Regex("\\p{Mn}+")
