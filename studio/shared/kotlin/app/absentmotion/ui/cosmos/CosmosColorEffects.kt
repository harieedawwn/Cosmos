package app.absentmotion.ui.cosmos

import app.absentmotion.model.Layer
import app.absentmotion.model.XmlNode
import app.absentmotion.model.addEffect
import app.absentmotion.model.effectProperty
import app.absentmotion.model.effects
import app.absentmotion.model.finiteFloat
import app.absentmotion.model.formatNumber
import app.absentmotion.model.withEffect
import app.absentmotion.model.withEffectProperty
import kotlin.math.roundToInt

/**
 * Maps Cosmos Colour panel controls onto existing AbsentMotion SkSL effects:
 * `absent.coloradjust`, `absent.temperature`, `absent.hsl`, and `absent.levels`.
 * Zero engine or C++ changes; every edit stays 100% compatible with old scenes.
 */
internal object CosmosColorEffects {
    const val ADJUST_ID = "absent.coloradjust"
    const val TEMP_ID = "absent.temperature"
    const val HSL_ID = "absent.hsl"
    const val LEVELS_ID = "absent.levels"
    private const val LUT_TAG = "cosmosLut"

    enum class AdjustParam { Brightness, Contrast, Saturation, Temperature }
    enum class HslBand(val prefix: String) {
        Red("red"), Orange("orange"), Yellow("yellow"), Green("green"),
        Cyan("cyan"), Blue("blue"), Purple("purple"), Magenta("magenta"),
    }
    enum class HslChannel(val suffix: String) { Hue("Hue"), Saturation("Saturation"), Lightness("Lightness") }
    enum class CurveParam { Blacks, Mids, Whites }
    enum class LutPreset(val id: String) { None("none"), Warm("warm"), Cool("cool"), Film("film"), Mono("mono") }

    fun readAdjust(layer: Layer, param: AdjustParam): Float = when (param) {
        AdjustParam.Brightness -> (effectFloat(layer, ADJUST_ID, "brightness", 0f) * 100f).coerceIn(-100f, 100f)
        AdjustParam.Contrast -> (effectFloat(layer, ADJUST_ID, "contrast", 0f) * 100f).coerceIn(-100f, 100f)
        AdjustParam.Saturation -> ((effectFloat(layer, ADJUST_ID, "saturation", 1f) - 1f) * 100f).coerceIn(-100f, 100f)
        AdjustParam.Temperature -> {
            val kelvin = effectFloat(layer, TEMP_ID, "kelvin", 6500f)
            if (kelvin <= 6500f) ((6500f - kelvin) / 35f).coerceIn(0f, 100f)
            else -((kelvin - 6500f) / 55f).coerceIn(0f, 100f)
        }
    }

    fun writeAdjust(layer: Layer, param: AdjustParam, display: Float): Layer {
        val v = display.coerceIn(-100f, 100f)
        return when (param) {
            AdjustParam.Brightness -> updateEffect(layer, ADJUST_ID, ::neutralColorAdjust, "brightness", v / 100f)
            AdjustParam.Contrast -> updateEffect(layer, ADJUST_ID, ::neutralColorAdjust, "contrast", v / 100f)
            AdjustParam.Saturation -> updateEffect(layer, ADJUST_ID, ::neutralColorAdjust, "saturation", (1f + v / 100f).coerceIn(0f, 2f))
            AdjustParam.Temperature -> {
                val kelvin = if (v >= 0f) 6500f - v * 35f else 6500f + (-v) * 55f
                updateEffect(layer, TEMP_ID, ::neutralTemperature, "kelvin", kelvin)
            }
        }
    }

    fun isAutoEnhanced(layer: Layer): Boolean {
        val b = readAdjust(layer, AdjustParam.Brightness).roundToInt()
        val c = readAdjust(layer, AdjustParam.Contrast).roundToInt()
        val s = readAdjust(layer, AdjustParam.Saturation).roundToInt()
        return b == 4 && c == 14 && s == 12
    }

    fun toggleAutoEnhance(layer: Layer): Layer {
        if (isAutoEnhanced(layer)) {
            return writeAdjust(writeAdjust(writeAdjust(layer, AdjustParam.Brightness, 0f), AdjustParam.Contrast, 0f), AdjustParam.Saturation, 0f)
        }
        var next = updateEffect(layer, ADJUST_ID, ::neutralColorAdjust, "brightness", 0.04f)
        next = updateEffect(next, ADJUST_ID, ::neutralColorAdjust, "contrast", 0.14f)
        next = updateEffect(next, ADJUST_ID, ::neutralColorAdjust, "saturation", 1.12f)
        return updateEffect(next, ADJUST_ID, ::neutralColorAdjust, "vibrance", 0.18f)
    }

    fun readHsl(layer: Layer, band: HslBand, channel: HslChannel): Float =
        effectFloat(layer, HSL_ID, band.prefix + channel.suffix, 0f).coerceIn(-100f, 100f)

    fun writeHsl(layer: Layer, band: HslBand, channel: HslChannel, value: Float): Layer {
        var next = updateEffect(layer, HSL_ID, ::neutralHsl, "range", band.ordinal.toFloat())
        next = updateEffect(next, HSL_ID, ::neutralHsl, band.prefix + channel.suffix, value.coerceIn(-100f, 100f))
        return next
    }

    fun readCurve(layer: Layer, param: CurveParam): Float = when (param) {
        CurveParam.Blacks -> (effectFloat(layer, LEVELS_ID, "inBlack", 0f) * 100f).coerceIn(0f, 90f)
        CurveParam.Mids -> ((1f - effectFloat(layer, LEVELS_ID, "gamma", 1f)) * 100f).coerceIn(-100f, 80f)
        CurveParam.Whites -> (effectFloat(layer, LEVELS_ID, "inWhite", 1f) * 100f).coerceIn(10f, 100f)
    }

    fun writeCurve(layer: Layer, param: CurveParam, display: Float): Layer = when (param) {
        CurveParam.Blacks -> updateEffect(layer, LEVELS_ID, ::neutralLevels, "inBlack", (display / 100f).coerceIn(0f, 0.9f))
        CurveParam.Mids -> updateEffect(layer, LEVELS_ID, ::neutralLevels, "gamma", (1f - display / 100f).coerceIn(0.2f, 3.0f))
        CurveParam.Whites -> updateEffect(layer, LEVELS_ID, ::neutralLevels, "inWhite", (display / 100f).coerceIn(0.1f, 1.0f))
    }

    fun activeLut(layer: Layer): LutPreset {
        val tag = layer.effects.firstOrNull { it[LUT_TAG] != null }?.get(LUT_TAG) ?: return LutPreset.None
        return LutPreset.entries.firstOrNull { it.id == tag } ?: LutPreset.None
    }

    fun applyLut(layer: Layer, preset: LutPreset): Layer {
        val cleaned = layer.copy(node = layer.node.copy(children = layer.node.children.filterNot { it.name == "effect" && it[LUT_TAG] != null }))
        return when (preset) {
            LutPreset.None -> cleaned
            LutPreset.Warm -> cleaned
                .addEffect(lutColorAdjust(0.03f, 0.12f, 1.15f, 0.2f, preset.id))
                .addEffect(lutTemp(4600f, 0.55f, preset.id))
            LutPreset.Cool -> cleaned
                .addEffect(lutColorAdjust(0.0f, 0.10f, 0.95f, 0.08f, preset.id))
                .addEffect(lutTemp(9200f, 0.65f, preset.id))
            LutPreset.Film -> cleaned
                .addEffect(lutColorAdjust(-0.02f, 0.22f, 0.86f, 0.10f, preset.id))
                .addEffect(lutTemp(5600f, 0.35f, preset.id))
            LutPreset.Mono -> cleaned
                .addEffect(lutColorAdjust(0.02f, 0.28f, 0.0f, 0.0f, preset.id))
        }
    }

    private fun effectFloat(layer: Layer, effectId: String, prop: String, default: Float): Float {
        val fx = layer.effects.firstOrNull { it["id"] == effectId && it[LUT_TAG] == null } ?: return default
        return fx.effectProperty(prop)?.get("value")?.finiteFloat() ?: default
    }

    private fun updateEffect(
        layer: Layer,
        effectId: String,
        factory: () -> XmlNode,
        prop: String,
        value: Float,
    ): Layer {
        val idx = layer.effects.indexOfFirst { it["id"] == effectId && it[LUT_TAG] == null }
        val formatted = formatNumber(value)
        return if (idx >= 0) {
            layer.withEffect(idx) { it.withEffectProperty(prop, "float", formatted, layer.t, layer.snap) }
        } else {
            val fresh = factory().withEffectProperty(prop, "float", formatted, layer.t, layer.snap)
            layer.addEffect(fresh)
        }
    }

    private fun neutralColorAdjust() = XmlNode(
        "effect", mapOf("id" to ADJUST_ID, "hidden" to "false"),
        listOf(
            prop("brightness", "0"),
            prop("contrast", "0"),
            prop("saturation", "1"),
            prop("vibrance", "0"),
        ),
    )

    private fun lutColorAdjust(b: Float, c: Float, s: Float, v: Float, tag: String) = XmlNode(
        "effect", mapOf("id" to ADJUST_ID, "hidden" to "false", LUT_TAG to tag),
        listOf(
            prop("brightness", formatNumber(b)),
            prop("contrast", formatNumber(c)),
            prop("saturation", formatNumber(s)),
            prop("vibrance", formatNumber(v)),
        ),
    )

    private fun neutralTemperature() = XmlNode(
        "effect", mapOf("id" to TEMP_ID, "hidden" to "false"),
        listOf(prop("kelvin", "6500"), prop("strength", "1")),
    )

    private fun lutTemp(kelvin: Float, strength: Float, tag: String) = XmlNode(
        "effect", mapOf("id" to TEMP_ID, "hidden" to "false", LUT_TAG to tag),
        listOf(prop("kelvin", formatNumber(kelvin)), prop("strength", formatNumber(strength))),
    )

    private fun neutralHsl() = XmlNode(
        "effect", mapOf("id" to HSL_ID, "hidden" to "false"),
        listOf(prop("range", "0", "choice")),
    )

    private fun neutralLevels() = XmlNode(
        "effect", mapOf("id" to LEVELS_ID, "hidden" to "false"),
        listOf(
            prop("inBlack", "0"),
            prop("inWhite", "1"),
            prop("gamma", "1"),
            prop("outBlack", "0"),
            prop("outWhite", "1"),
        ),
    )

    private fun prop(name: String, value: String, type: String = "float") =
        XmlNode("property", mapOf("name" to name, "type" to type, "value" to value))
}
