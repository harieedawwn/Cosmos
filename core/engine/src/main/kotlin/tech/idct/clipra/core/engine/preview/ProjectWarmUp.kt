package tech.idct.clipra.core.engine.preview

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.engine.media.ProjectMediaResolver
import tech.idct.clipra.core.engine.render.WarmVideo
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.mediaTimeAt
import javax.inject.Inject

/** Opens the decoders of a tapped project's first picture, beside the screen that will show it. */
class ProjectWarmUp @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val cache: MediaCache,
) {
    /** Returns once the decoders are opening. */
    suspend fun start(project: Project): Unit = withContext(Dispatchers.IO) {
        if (!PreviewTuning.isOn(PreviewTuning.Switch.Warm)) return@withContext
        val media = ProjectMediaResolver(context, cache, forExport = false, maxImageSide = 0)
        val firsts = firstVideos(project).mapNotNull { first ->
            project.asset(first.mediaId)?.let(media::source)?.let { it to first.timeUs }
        }
        val toleranceUs = 500_000L / project.format.frameRate.fps
        WarmDecoders.shared.start(firsts.map { it.first }) { index ->
            val (path, timeUs) = firsts[index]
            try {
                WarmVideo(context, path, timeUs, toleranceUs)
            } catch (e: Exception) {
                // The preview tries again and says what is wrong.
                Log.w("ProjectWarmUp", "A video could not be opened ahead", e)
                null
            }
        }
    }

    internal class First(val mediaId: String, val timeUs: Long)

    internal companion object {
        /** The videos of [project]'s first picture that play forwards, as many as open at once. */
        fun firstVideos(project: Project): List<First> = project.layers.filterNot { it.hidden }
            .flatMap { it.clips }
            .filter { it.type == ClipType.Video && it.contains(0) && !it.speed.reverse }
            .mapNotNull { clip ->
                clip.source?.let { First(it.mediaId, clip.mediaTimeAt(0) ?: it.inPointUs) }
            }
            .take(PreviewTuning.WARM_MOST)
    }
}
