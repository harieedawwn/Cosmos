package tech.idct.clipra.feature.effects.color

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import tech.idct.clipra.core.designsystem.component.KeyframeBar
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.KeyframePlace
import tech.idct.clipra.core.model.edit.KeyframeTarget
import tech.idct.clipra.core.model.keyframeTimes
import tech.idct.clipra.feature.effects.R

/** The colour's keyframes, as over the Colour panel of the Effect mode. */
@Composable
internal fun ColorKeyframes(clip: Clip, playheadUs: Long, actions: ColorActions) {
    val times = remember(clip) { clip.keyframeTimes(KeyframeTarget.Color) }
    val place = KeyframePlace.of(times, playheadUs - clip.startUs, clip.durationUs)
    KeyframeBar(
        name = stringResource(R.string.effects_color_title),
        on = place.on,
        enabled = place.inside,
        onKeyframe = actions.onKeyframe,
        onBefore = place.before?.let { { actions.onSeek(clip.startUs + it) } },
        onAfter = place.after?.let { { actions.onSeek(clip.startUs + it) } },
    )
}
