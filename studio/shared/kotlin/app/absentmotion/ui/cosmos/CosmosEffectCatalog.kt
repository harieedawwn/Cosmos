package app.absentmotion.ui.cosmos

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.StringRes
import app.absentmotion.R
import app.absentmotion.effects.EffectCatalog
import app.absentmotion.effects.EffectDefinition
import app.absentmotion.effects.EffectParam
import app.absentmotion.model.XmlNode
import app.absentmotion.model.effectProperty
import app.absentmotion.model.isKeyframed

internal enum class CosmosEffectGroup(@StringRes val labelRes: Int, val ids: List<String>) {
    Blur(
        R.string.cosmos_fx_blur,
        listOf(
            "absent.gaussianblur",
            "absent.directionalblur",
            "absent.radialblur",
            "absent.spinblur",
            "absent.lensblur",
            "absent.motionblur",
            "absent.shutterblur",
        ),
    ),
    Light(
        R.string.cosmos_fx_light,
        listOf(
            "absent.glow",
            "absent.softglow",
            "absent.deepglow",
            "absent.innerglow",
            "absent.edgeglow",
            "absent.rays",
            "absent.lensflare",
        ),
    ),
    Color(
        R.string.cosmos_fx_color,
        listOf(
            "absent.coloradjust",
            "absent.huesaturation",
            "absent.temperature",
            "absent.exposure",
            "absent.vignette",
            "absent.filmgrain",
            "absent.rgbsplit",
        ),
    ),
    Distort(
        R.string.cosmos_fx_distort,
        listOf(
            "absent.wavewarp",
            "absent.turbulentdisplace",
            "absent.twirl",
            "absent.bulge",
            "absent.fisheye",
            "absent.ripple",
            "absent.glitch",
        ),
    ),
    Repeat(
        R.string.cosmos_fx_repeat,
        listOf(
            "absent.tiles",
            "absent.mirror",
            "absent.kaleidoscope",
            "absent.linearrepeat",
            "absent.radialrepeat",
            "absent.echo",
        ),
    ),
    Shake(
        R.string.cosmos_fx_shake,
        listOf(
            "absent.autoshake",
            "absent.quickshake",
            "absent.oscillate",
            "absent.swing",
            "absent.spin",
            "absent.flicker",
        ),
    ),
}

private val RemovedEffectIds = setOf(
    "absent.bones",
    "absent.puppet",
    "absent.spritecontroller",
    "absent.collider2d",
    "absent.textphysics",
)

internal fun CosmosEffectGroup.definitions(catalog: EffectCatalog): List<EffectDefinition> =
    ids.mapNotNull { id -> catalog.find(id)?.takeIf { it.available && it.id !in RemovedEffectIds } }

internal fun searchCosmosEffects(catalog: EffectCatalog, query: String): List<EffectDefinition> =
    catalog.search(query).filter { it.available && it.id !in RemovedEffectIds }

/**
 * Picks the 2 or 3 most telling visible parameters to show immediately when an effect opens;
 * the remaining parameters stay cleanly behind "Thêm".
 */
internal fun splitEffectParams(
    definition: EffectDefinition,
    instance: XmlNode,
    t: Float,
    maxPrimary: Int = 3,
): Pair<List<EffectParam>, List<EffectParam>> {
    val visible = definition.params.filter { it.kind != "text" && !it.header && definition.shown(it, instance, t) }
    if (visible.size <= maxPrimary) return visible to emptyList()
    val prioritized = visible.sortedByDescending { param ->
        when {
            instance.effectProperty(param.id)?.isKeyframed == true -> 4
            param.kind == "float" || param.kind == "angle" -> 3
            param.kind == "point" -> 2
            param.kind == "color" -> 1
            else -> 0
        }
    }
    val primaryIds = prioritized.take(maxPrimary).mapTo(LinkedHashSet()) { it.id }
    val primary = visible.filter { it.id in primaryIds }
    val rest = visible.filterNot { it.id in primaryIds }
    return primary to rest
}

/**
 * Decodes only a static first frame (never animated drawables) so the effect list shows still pictures only.
 */
internal fun decodeStillEffectThumb(catalog: EffectCatalog, definition: EffectDefinition): Bitmap? {
    val bytes = catalog.bytes(definition.thumbnail) ?: return null
    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
    return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) }.getOrNull()
}
