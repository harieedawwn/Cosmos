package tech.idct.clipra.core.model

/**
 * What a mask hides the picture with, stored as the clip's [Effect] whose type is the cover's
 * id. A cover is drawn only inside its mask.
 */
object Covers {
    const val MOSAIC = "mosaic"
    const val BLUR = "blur"

    val all = listOf(MOSAIC, BLUR)

    /**
     * Strength of a new cover (#239): full, so it hides what the mask covers instead of letting
     * the picture show through.
     */
    const val STRENGTH = 1f

    /** Mosaic's block size, a fraction of the clip's shorter side. */
    const val MOSAIC_SIZE = "size"
    const val DEFAULT_MOSAIC_SIZE = 0.08f

    /** The one of [effects] that [mask] shows, if it shows any. */
    fun drawn(effects: List<Effect>, mask: Mask?): Effect? {
        if (mask == null || mask.shape == MaskShape.None) return null
        return effects.firstOrNull {
            it.enabled && it.strength > 0f && it.type in all &&
                (mask.effect == null || mask.effect == it.type)
        }
    }
}

/** What the clip's mask hides with, if it has a mask. */
val Clip.cover: Effect? get() = effects.firstOrNull { it.type in Covers.all }
