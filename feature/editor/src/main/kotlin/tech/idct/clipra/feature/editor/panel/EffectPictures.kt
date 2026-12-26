package tech.idct.clipra.feature.editor.panel

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.engine.media.Thumbnails
import tech.idct.clipra.core.engine.render.RenderClip
import tech.idct.clipra.core.engine.render.RenderLayer
import tech.idct.clipra.core.engine.render.RenderSource
import tech.idct.clipra.core.engine.render.RenderTimeline
import tech.idct.clipra.core.engine.render.StillRenderer
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Effect
import tech.idct.clipra.core.model.Filters
import tech.idct.clipra.core.model.Fit
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.core.model.mediaTimeAt

/**
 * A small picture of [clip] through each effect, by the effect's type, and as it is under "".
 * A clip without a picture of its own shows the project's first one. Empty until they are made.
 */
@Composable
internal fun rememberEffectPictures(
    project: Project,
    clip: Clip,
    cache: MediaCache,
    timeUs: () -> Long,
): Map<String, Bitmap> {
    val context = LocalContext.current.applicationContext
    val pictures by produceState(emptyMap<String, Bitmap>(), clip.id) {
        value = runCatching { make(context, project, clip, cache, timeUs()) }
            .getOrDefault(emptyMap())
    }
    return pictures
}

private suspend fun make(
    context: Context,
    project: Project,
    clip: Clip,
    cache: MediaCache,
    timeUs: Long,
): Map<String, Bitmap> {
    val own = clip.source?.let { project.asset(it.mediaId) }
    val asset = own ?: project.media.firstOrNull { it.kind != MediaKind.Audio }
        ?: return emptyMap()
    val at = if (own != null) clip.mediaTimeAt(timeUs) ?: 0 else 0
    val still = withContext(Dispatchers.IO) {
        Thumbnails.still(context, asset, cache, at, SIDE * 2)?.let(::square)
    } ?: return emptyMap()
    val types = listOf("") + Filters.all
    val renderer = StillRenderer(context)
    try {
        val sheet = renderer.render(sheetOf(still, types), 0)
        return types.withIndex().associate { (i, type) ->
            type to Bitmap.createBitmap(sheet, i % GRID * SIDE, i / GRID * SIDE, SIDE, SIDE)
        }
    } finally {
        renderer.release()
    }
}

private fun square(picture: Bitmap): Bitmap {
    val side = minOf(picture.width, picture.height)
    val left = (picture.width - side) / 2
    val top = (picture.height - side) / 2
    return Bitmap.createScaledBitmap(
        Bitmap.createBitmap(picture, left, top, side, side),
        SIDE,
        SIDE,
        true,
    )
}

/** All of them in one frame, five by five: one drawing instead of twenty five. */
private fun sheetOf(still: Bitmap, types: List<String>) = RenderTimeline(
    width = SIDE * GRID,
    height = SIDE * GRID,
    frameRate = 30,
    durationUs = 1_000_000,
    background = 0xFF000000.toInt(),
    layers = listOf(
        RenderLayer(
            types.mapIndexed { i, type ->
                RenderClip(
                    id = "tile$i",
                    startUs = 0,
                    durationUs = 1_000_000,
                    source = RenderSource.Image(still),
                    transform = Transform(
                        x = (i % GRID + 0.5f) / GRID - 0.5f,
                        y = (i / GRID + 0.5f) / GRID - 0.5f,
                        scale = 1f / GRID,
                        fit = Fit.Fit,
                    ),
                    effects = if (type.isEmpty()) emptyList() else listOf(Effect(type, 1f)),
                )
            },
        ),
    ),
)

private const val GRID = 5
private const val SIDE = 160
