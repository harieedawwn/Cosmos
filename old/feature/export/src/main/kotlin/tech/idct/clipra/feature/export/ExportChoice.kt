package tech.idct.clipra.feature.export

import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Resolution
import tech.idct.clipra.core.model.export.ExportQuality
import tech.idct.clipra.core.model.export.ExportSettings

/** The two ready answers Export offers before any setting of one's own (docs/ref/ui-2). */
enum class ExportChoice { Light, Sharpest }

/**
 * The settings [choice] stands for in [project], from the codec, captions and extras of
 * [current]. Both are honest: Light never goes above 1080p, and Sharpest never above what the
 * project's pictures hold, or the phone can encode; where that is no more than Light's, it
 * spends more data on the same size instead.
 */
internal fun ExportChoice.settings(
    project: Project,
    current: ExportSettings,
    support: EncoderSupport,
): ExportSettings {
    val base = current.copy(
        frameRate = project.format.frameRate,
        quality = ExportQuality.Recommended,
        customMbps = null,
    )
    val light = minOf(project.format.resolution, Resolution.FHD).within(support)
    if (this == ExportChoice.Light) return base.copy(resolution = light)
    val sharpest = maxOf(project.format.resolution, project.sourceResolution()).within(support)
    return if (sharpest > light) {
        base.copy(resolution = sharpest)
    } else {
        base.copy(resolution = light, quality = ExportQuality.High)
    }
}

/** The choice [current] is, or null when it is settings of one's own. */
internal fun chosen(
    project: Project,
    current: ExportSettings,
    support: EncoderSupport,
): ExportChoice? = ExportChoice.entries.firstOrNull {
    it.settings(project, current, support) == current
}

/** The largest resolution the phone encodes that is not above this one. */
private fun Resolution.within(support: EncoderSupport): Resolution =
    support.resolutions.filter { it <= this }.maxOrNull() ?: Resolution.HD

/**
 * The resolution that keeps every detail of the photos and videos on the timeline. Without any,
 * the project is words and shapes, which are drawn as sharp as asked.
 */
private fun Project.sourceResolution(): Resolution {
    val used = layers.flatMap { it.clips }.mapNotNull { it.source?.mediaId }.toSet()
    val sides = media.filter { it.id in used }
        .map { minOf(it.displaySize.width, it.displaySize.height) }
        .filter { it > 0 }
    val side = sides.maxOrNull() ?: return if (used.isEmpty()) Resolution.UHD else Resolution.HD
    return Resolution.entries.lastOrNull { it.shortSide <= side } ?: Resolution.HD
}
