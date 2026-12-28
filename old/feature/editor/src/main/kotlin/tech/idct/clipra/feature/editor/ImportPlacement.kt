package tech.idct.clipra.feature.editor

import tech.idct.clipra.core.data.mine.MyCosmos
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Keyframed
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.Layout
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.core.model.edit.AddClip
import tech.idct.clipra.core.model.edit.AddSound
import tech.idct.clipra.core.model.edit.AddToMosaic
import tech.idct.clipra.core.model.edit.EditRejected
import tech.idct.clipra.core.model.edit.LayerTarget
import tech.idct.clipra.core.model.edit.randomId
import tech.idct.clipra.feature.editor.mine.withNewCutsJoined
import tech.idct.clipra.feature.editor.track.mainTrack

/** All of [asset] as a clip from [startUs]; a photo stays for [photoUs]. */
internal fun mediaClip(
    project: Project,
    asset: MediaAsset,
    startUs: Long,
    photoUs: Long = PHOTO_DURATION_US,
): Clip {
    val photo = asset.kind == MediaKind.Photo
    val duration = if (photo) photoUs else asset.durationUs
    val clip = Clip(
        id = randomId(),
        type = when (asset.kind) {
            MediaKind.Video -> ClipType.Video
            MediaKind.Photo -> ClipType.Photo
            MediaKind.Audio -> ClipType.Audio
        },
        startUs = startUs,
        durationUs = duration,
        source = MediaRef(asset.id, 0, if (photo) 0 else duration),
    )
    // Whole on a Blur project, so the blurred fill shows around it (#334).
    val fit = project.format.background.fitFor(asset.kind)
    return clip.copy(transform = Keyframed(Transform(fit = fit)))
}

/**
 * The project with the just imported [asset] in it: a sound at the playhead, on the first free
 * layer above the main one; a picture after the main layer's clips, or in the next empty mosaic
 * cell (#17).
 */
internal fun placeImported(
    project: Project,
    asset: MediaAsset,
    playheadUs: Long,
    photoUs: Long = PHOTO_DURATION_US,
): Project {
    val withAsset = project.withAsset(asset)
    if (asset.kind == MediaKind.Audio) {
        return AddSound(mediaClip(project, asset, playheadUs)).apply(withAsset)
    }
    return AddToMosaic(mediaClip(project, asset, 0, photoUs), randomId()).apply(withAsset)
}

/** The project with the sound of [asset], a sound or a video that isn't shown, at the playhead. */
internal fun placeSound(project: Project, asset: MediaAsset, playheadUs: Long): Project {
    val silent = asset.kind == MediaKind.Photo ||
        (asset.kind == MediaKind.Video && !asset.hasAudio)
    if (silent) throw EditRejected(EditRejected.Reason.OutOfRange)
    val clip = mediaClip(project, asset, playheadUs).copy(type = ClipType.Audio)
    return AddSound(clip).apply(project.withAsset(asset))
}

/**
 * The same on the phone, whose main track is the lowest layer without sounds: a picture follows
 * the last one there, and gets a main track to be on when there is none.
 */
internal fun placeOnTrack(
    project: Project,
    asset: MediaAsset,
    playheadUs: Long,
    photoUs: Long = PHOTO_DURATION_US,
): Project {
    val main = project.mainTrack
    val lowest = main != null && main.id == project.layers.first().id
    if (asset.kind == MediaKind.Audio || lowest || project.format.layout != Layout.Single) {
        return placeImported(project, asset, playheadUs, photoUs)
    }
    val withAsset = project.withAsset(asset)
    val clip = mediaClip(project, asset, main?.clips?.lastOrNull()?.endUs ?: 0, photoUs)
    if (main != null) return AddClip(clip, LayerTarget.Existing(main.id)).apply(withAsset)
    return withAsset.copy(layers = listOf(Layer(randomId(), clips = listOf(clip))) + project.layers)
}

/** The project with [asset] on a layer of its own over everything, at the playhead. */
internal fun placeAbove(
    project: Project,
    asset: MediaAsset,
    playheadUs: Long,
    photoUs: Long = PHOTO_DURATION_US,
): Project =
    AddClip(mediaClip(project, asset, playheadUs, photoUs), LayerTarget.NewOnTop(randomId()))
        .apply(project.withAsset(asset))

/** Where imported media goes. */
internal enum class Place { Sound, Above, Track, Free }

/** As the user has it: how long a photo stays, and what joins the clips of the main track. */
internal fun place(
    project: Project,
    asset: MediaAsset,
    playheadUs: Long,
    to: Place,
    mine: MyCosmos,
): Project {
    val photoUs = mine.photoSeconds * 1_000_000L
    return when (to) {
        Place.Sound -> placeSound(project, asset, playheadUs)
        Place.Above -> placeAbove(project, asset, playheadUs, photoUs)
        Place.Track -> placeOnTrack(project, asset, playheadUs, photoUs)
        Place.Free -> placeImported(project, asset, playheadUs, photoUs)
    }.withNewCutsJoined(project, mine.transition)
}

private const val PHOTO_DURATION_US = 3_000_000L
