package tech.idct.clipra.feature.editor

import tech.idct.clipra.core.model.BlendMode
import tech.idct.clipra.core.model.ColorGrade
import tech.idct.clipra.core.model.Curve
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.core.model.edit.KeyframeTarget
import tech.idct.clipra.core.model.edit.MoveKeyframe
import tech.idct.clipra.core.model.edit.SetBlend
import tech.idct.clipra.core.model.edit.SetColor
import tech.idct.clipra.core.model.edit.SetKeyframeCurve
import tech.idct.clipra.core.model.edit.SetTransform
import tech.idct.clipra.core.model.edit.SetVolume
import tech.idct.clipra.core.model.edit.ToggleKeyframe

// What can have keyframes, set at the playhead: a value that has some gets the change in the
// keyframe there, added if there is none (#21).

internal fun EditorViewModel.setTransform(clipId: String, transform: Transform) =
    edit(SetTransform(clipId, transform, atUs = state.value.playheadUs))

internal fun EditorViewModel.toggleKeyframe(clipId: String, target: KeyframeTarget) =
    edit(ToggleKeyframe(clipId, state.value.playheadUs, target))

internal fun EditorViewModel.moveKeyframe(clipId: String, fromUs: Long, toUs: Long) =
    edit(MoveKeyframe(clipId, fromUs, toUs))

internal fun EditorViewModel.setKeyframeCurve(clipId: String, atUs: Long, curve: Curve) =
    edit(SetKeyframeCurve(clipId, atUs, curve))

internal fun EditorViewModel.setBlend(clipId: String, blend: BlendMode, opacity: Float) =
    edit(SetBlend(clipId, blend, opacity, atUs = state.value.playheadUs))

/** Grades a picture clip (#28); null takes the grade away, with its keyframes. */
internal fun EditorViewModel.setColor(clipId: String, grade: ColorGrade?) =
    edit(SetColor(clipId, grade, atUs = state.value.playheadUs))

internal fun EditorViewModel.setVolume(clipId: String, volume: Float) =
    edit(SetVolume(clipId, volume, atUs = state.value.playheadUs))
