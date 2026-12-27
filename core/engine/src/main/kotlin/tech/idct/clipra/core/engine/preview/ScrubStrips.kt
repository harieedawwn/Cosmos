package tech.idct.clipra.core.engine.preview

import android.graphics.Bitmap
import tech.idct.clipra.core.engine.media.StripStore
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.mediaTimeAt

/** Finds the filmstrip's pictures for the preview: the first stage of scrubbing. */
internal class ScrubStrips(private val store: StripStore<Bitmap> = StripStore.shared) {
    /** Whether a video on screen at [timeUs] has a picture near what it plays then. */
    fun has(project: Project?, timeUs: Long): Boolean = project != null && project.layers.any {
        !it.hidden && it.clips.any { clip ->
            val media = clip.source?.mediaId
            clip.type == ClipType.Video && media != null && clip.contains(timeUs) &&
                clip.mediaTimeAt(timeUs - clip.startUs)?.let { at -> store.nearest(media, at) } !=
                null
        }
    }

    /** The lookup for the compositor, which knows a video by the path it plays from. */
    fun of(
        project: Project,
        source: (MediaAsset) -> String?,
    ): ((path: String, timeUs: Long) -> StripStore.Strip<Bitmap>?)? {
        if (!PreviewTuning.isOn(PreviewTuning.Switch.Strips)) return null
        val media = HashMap<String, String>()
        project.media.filter { it.kind == MediaKind.Video }.forEach { asset ->
            source(asset)?.let { media[it] = asset.id }
        }
        return { path, timeUs -> media[path]?.let { store.nearest(it, timeUs) } }
    }
}
