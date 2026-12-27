package tech.idct.clipra.feature.editor

import tech.idct.clipra.core.model.BlendMode
import tech.idct.clipra.core.model.Curve
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.core.model.edit.KeyframeTarget
import tech.idct.clipra.core.model.edit.MoveKeyframe
import tech.idct.clipra.core.model.edit.SetBlend
import tech.idct.clipra.core.model.edit.SetKeyframeCurve
import tech.idct.clipra.core.model.edit.SetTransform
import tech.idct.clipra.core.model.edit.ToggleKeyframe

// What moves and fades a clip, at the playhead (#19, #20, #21).

/** At the playhead: an animated clip gets the change in its keyframe there (#21). */
internal fun EditorViewModel.setTransform(clipId: String, transform: Transform) =
    edit(SetTransform(clipId, transform, atUs = state.value.playheadUs))

internal fun EditorViewModel.toggleKeyframe(clipId: String) =
    edit(ToggleKeyframe(clipId, state.value.playheadUs, KeyframeTarget.Transform))

internal fun EditorViewModel.moveKeyframe(clipId: String, fromUs: Long, toUs: Long) =
    edit(MoveKeyframe(clipId, fromUs, toUs))

internal fun EditorViewModel.setKeyframeCurve(clipId: String, atUs: Long, curve: Curve) =
    edit(SetKeyframeCurve(clipId, atUs, curve))

internal fun EditorViewModel.setBlend(clipId: String, blend: BlendMode, opacity: Float) =
    edit(SetBlend(clipId, blend, opacity, atUs = state.value.playheadUs))
