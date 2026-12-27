package tech.idct.clipra.core.engine.render

import tech.idct.clipra.core.model.Animations
import tech.idct.clipra.core.model.ColorGrade
import tech.idct.clipra.core.model.Cutout
import tech.idct.clipra.core.model.Mask
import tech.idct.clipra.core.model.Transform

// What a clip draws at a time, with the values of a gesture in progress ([LiveEdits]) in place
// of its own. The compositor draws a clip with them, and the Blur background (#334) chooses and
// draws its fills with the same ones, so a clip and its fill can't disagree.

/** The clip's transform and opacity from its animation (#33), over its keyframed transform. */
internal fun RenderClip.drawnMotionAt(timeUs: Long, live: LiveEdits?): Animations.Motion =
    motionAt(timeUs, live?.transform(clipId) ?: transformAt(timeUs))

/**
 * The opacity the clip draws with at [timeUs]: its keyframes, its animation and its dissolve in.
 * At 0 or below it draws nothing.
 */
internal fun RenderClip.drawnOpacityAt(
    timeUs: Long,
    live: LiveEdits?,
    motion: Animations.Motion = drawnMotionAt(timeUs, live),
): Float {
    val keyed = live?.opacity(clipId) ?: keyedOpacityAt(timeUs)
    return opacityAt(timeUs, keyed * motion.opacity)
}

/**
 * The settings of the clip's cutout when it draws (#50, #51), or null: a chroma key always does,
 * the person cutout once its masks are made.
 */
internal fun RenderClip.drawnCutout(live: LiveEdits?): Cutout? {
    val cut = cutout ?: return null
    val settings = live?.cutout(clipId) ?: cut.settings
    return settings.takeIf { it.key != null || cut.masks != null }
}

/** The grade the clip draws with, or null when it changes nothing. */
internal fun RenderClip.drawnGrade(timeUs: Long, live: LiveEdits?): ColorGrade? =
    (live?.color(clipId)?.grade ?: gradeAt(timeUs))?.takeIf { !it.isNeutral }

internal fun RenderClip.drawnMask(timeUs: Long, live: LiveEdits?): Mask? =
    live?.mask(clipId) ?: maskAt(timeUs)

/** What the compositor draws one clip with at one moment. */
data class DrawnValues(
    val transform: Transform,
    val opacity: Float,
    val grade: ColorGrade?,
    val mask: Mask?,
)

/** The values [clipId] is drawn with at [timeUs]; null while it isn't on screen. For checks. */
fun RenderTimeline.drawn(clipId: String, timeUs: Long, live: LiveEdits? = null): DrawnValues? {
    val clip = layers.flatMap { it.clips }
        .firstOrNull { it.clipId == clipId && it.isActiveAt(timeUs) }
        ?: return null
    val motion = clip.drawnMotionAt(timeUs, live)
    return DrawnValues(
        motion.transform,
        clip.drawnOpacityAt(timeUs, live, motion),
        clip.drawnGrade(timeUs, live),
        clip.drawnMask(timeUs, live),
    )
}
