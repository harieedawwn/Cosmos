package tech.idct.clipra.feature.editor.panel

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.model.ColorGrade
import tech.idct.clipra.core.model.HslShift
import tech.idct.clipra.core.model.HueRange
import tech.idct.clipra.feature.editor.R

/** One thing the colour panel adjusts, -100 to 100: a new one is a line in [ColorKinds]. */
internal class ColorKind(
    val id: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    val get: (ColorGrade) -> Float,
    val set: ColorGrade.(Float) -> ColorGrade,
)

internal val ColorKinds = listOf(
    ColorKind("light", R.string.editor_color_light, ClipraIcons.Light, { it.exposure }) {
        copy(exposure = it)
    },
    ColorKind("contrast", R.string.editor_color_contrast, ClipraIcons.Contrast, { it.contrast }) {
        copy(contrast = it)
    },
    ColorKind(
        "saturation",
        R.string.editor_color_saturation,
        ClipraIcons.Saturation,
        { it.saturation },
    ) { copy(saturation = it) },
    ColorKind("warmth", R.string.editor_color_warmth, ClipraIcons.Warmth, { it.temperature }) {
        copy(temperature = it)
    },
    ColorKind("shadows", R.string.editor_color_shadows, ClipraIcons.Shadows, { it.shadows }) {
        copy(shadows = it)
    },
    ColorKind(
        "highlights",
        R.string.editor_color_highlights,
        ClipraIcons.Highlights,
        { it.highlights },
    ) { copy(highlights = it) },
    ColorKind("tint", R.string.editor_color_tint, ClipraIcons.Tint, { it.tint }) {
        copy(tint = it)
    },
    ColorKind("vignette", R.string.editor_color_vignette, ClipraIcons.Vignette, { it.vignette }) {
        copy(vignette = it)
    },
)

/** What can change of the colours in one hue range. */
internal class HslKind(
    val id: String,
    @param:StringRes val label: Int,
    val get: (HslShift) -> Float,
    val set: HslShift.(Float) -> HslShift,
)

internal val HslKinds = listOf(
    HslKind("hue", R.string.editor_color_hue, { it.hue }) { copy(hue = it) },
    HslKind("saturation", R.string.editor_color_saturation, { it.saturation }) {
        copy(saturation = it)
    },
    HslKind("luminance", R.string.editor_color_luminance, { it.luminance }) {
        copy(luminance = it)
    },
)

internal val HueRange.label: Int
    @StringRes get() = when (this) {
        HueRange.Reds -> R.string.editor_hue_reds
        HueRange.Oranges -> R.string.editor_hue_oranges
        HueRange.Yellows -> R.string.editor_hue_yellows
        HueRange.Greens -> R.string.editor_hue_greens
        HueRange.Aquas -> R.string.editor_hue_aquas
        HueRange.Blues -> R.string.editor_hue_blues
        HueRange.Purples -> R.string.editor_hue_purples
        HueRange.Magentas -> R.string.editor_hue_magentas
    }
