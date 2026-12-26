package tech.idct.clipra.feature.editor.panel

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.IconAction
import tech.idct.clipra.core.designsystem.component.SilkTray
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.pad.PadAxis
import tech.idct.clipra.core.designsystem.pad.PrecisionPad
import tech.idct.clipra.core.designsystem.pad.PrecisionPad2
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Curve
import tech.idct.clipra.core.model.NamedCurve
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.core.model.keyframeAt
import tech.idct.clipra.core.model.transformAt
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.timeline.TimelineActions
import tech.idct.clipra.feature.editor.timeline.clipName
import tech.idct.clipra.feature.editor.track.PhoneTimeline
import tech.idct.clipra.feature.editor.track.TrackActions
import tech.idct.clipra.feature.editor.track.TrackLook

class MotionActions(
    /** The transform a finger is making right now, on the preview or here; null for none. */
    val live: () -> Transform? = { null },
    val onLive: (clipId: String, Transform) -> Unit = { _, _ -> },
    val onTransform: (clipId: String, Transform) -> Unit = { _, _ -> },
    val onKeyframe: (clipId: String) -> Unit = {},
    /** Gives the part that starts at the keyframe at [timeUs], in clip time, another curve. */
    val onCurve: (clipId: String, timeUs: Long, Curve) -> Unit = { _, _, _ -> },
)

private enum class Motion(@param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    Position(R.string.editor_panel_position, ClipraIcons.Motion),
    Rotation(R.string.editor_panel_rotation, ClipraIcons.Reset),
    Scale(R.string.editor_panel_scale, ClipraIcons.Rescale),
}

/** Moves the clip: where, turned how far, how large, and how it gets from keyframe to keyframe. */
@Composable
internal fun MotionPanel(scene: PanelScene, actions: PanelActions, modifier: Modifier) {
    val clip = scene.clip
    val motion = actions.motion
    var kind by rememberSaveable { mutableStateOf(Motion.Position) }
    val transform by remember(clip, motion) {
        derivedStateOf { motion.live() ?: clip.transformAt(scene.clipTimeUs()) }
    }
    val frame = scene.project.format.outputSize
    val values = MotionValues(frame.width, frame.height)
    val live = { next: Transform -> motion.onLive(clip.id, next) }
    val commit = { next: Transform -> motion.onTransform(clip.id, next) }
    Column(modifier = modifier) {
        Strip(scene, actions)
        SilkTray(modifier = Modifier.weight(1f)) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KeyframeToggle(scene) { motion.onKeyframe(clip.id) }
                    Values(kind, transform, values, commit, Modifier.weight(1f))
                    PanelButton(
                        ClipraIcons.Check,
                        stringResource(R.string.editor_layers_done),
                        actions.onClose,
                        Modifier.testTag("panel-done"),
                        on = true,
                    )
                }
                Row(
                    modifier = Modifier.weight(1.25f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val pad = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                    when (kind) {
                        Motion.Position -> PrecisionPad2(
                            label = stringResource(kind.label),
                            value = values.position(transform),
                            x = values.x,
                            y = values.y,
                            text = { "X ${tenths(it.x)}, Y ${tenths(it.y)}" },
                            onCommit = { commit(values.moved(transform, it)) },
                            modifier = pad,
                            onChange = { live(values.moved(transform, it)) },
                            trail = remember(clip, values) { values.trail(clip) },
                        )

                        Motion.Rotation -> PrecisionPad(
                            label = stringResource(kind.label),
                            value = transform.rotation,
                            axis = MotionValues.ROTATION,
                            text = { "${tenths(it)}°" },
                            onCommit = { commit(transform.copy(rotation = it)) },
                            modifier = pad,
                            onChange = { live(transform.copy(rotation = it)) },
                            number = false,
                        )

                        Motion.Scale -> PrecisionPad(
                            label = stringResource(kind.label),
                            value = transform.scale * 100,
                            axis = MotionValues.SCALE,
                            text = { "${tenths(it)} %" },
                            onCommit = { commit(transform.copy(scale = it / 100)) },
                            modifier = pad,
                            onChange = { live(transform.copy(scale = it / 100)) },
                            number = false,
                        )
                    }
                    Kinds(kind) { kind = it }
                }
                CurvePart(scene, motion, Modifier.weight(1f))
            }
        }
    }
}

/** Play, and the clip by itself with its keyframes: drag it to go through the time. */
@Composable
private fun Strip(scene: PanelScene, actions: PanelActions) {
    val colors = ClipraTheme.colors
    val timeline = scene.track.timeline
    val track = remember(timeline) {
        TrackActions(
            timeline = TimelineActions(
                onSeek = timeline.onSeek,
                onZoom = timeline.onZoom,
                onSelect = {},
                onMove = { _, _, _ -> },
                onTrim = { _, _, _ -> },
                onAddMedia = {},
                onMoveKeyframe = timeline.onMoveKeyframe,
            ),
            onKeyframe = { _, timeUs -> timeline.onSeek(timeUs) },
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(colors.timelineBackground),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAction(
            icon = if (scene.playing) ClipraIcons.Pause else ClipraIcons.Play,
            contentDescription = stringResource(
                if (scene.playing) R.string.editor_pause else R.string.editor_play,
            ),
            onClick = actions.onPlayPause,
            modifier = Modifier.testTag("play"),
        )
        val name = clipName(scene.project, scene.clip)
            .ifEmpty { scene.clip.shape?.let { stringResource(it.kind.look.first) }.orEmpty() }
        Text(
            text = name,
            style = ClipraTheme.typography.toolLabel,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(88.dp),
        )
        PhoneTimeline(
            state = scene.state,
            playheadUs = scene.playheadUs,
            dpPerSecond = scene.dpPerSecond,
            actions = track,
            pictures = scene.pictures,
            modifier = Modifier
                .weight(1f)
                .padding(top = 8.dp)
                .height(40.dp),
            look = TrackLook.Strip,
        )
    }
}

/** Puts a keyframe at the playhead, or takes away the one there. */
@Composable
private fun KeyframeToggle(scene: PanelScene, onClick: () -> Unit) {
    val clip = scene.clip
    val here by remember(clip) {
        derivedStateOf { clip.transform.keyframeAt(scene.clipTimeUs()) != null }
    }
    PanelButton(
        icon = if (here) ClipraIcons.Keyframe else ClipraIcons.KeyframeAdd,
        label = stringResource(
            if (here) R.string.editor_keyframe_delete else R.string.editor_keyframe,
        ),
        onClick = onClick,
        modifier = Modifier.testTag("keyframe"),
        on = here,
    )
}

/** The exact numbers; a tap on one types it. */
@Composable
private fun Values(
    kind: Motion,
    transform: Transform,
    values: MotionValues,
    onSet: (Transform) -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier = modifier
            .clip(ClipraTheme.shapes.segment)
            .background(Color.Black.copy(alpha = 0.34f)),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        val at = values.position(transform)
        when (kind) {
            Motion.Position -> {
                ValueField(
                    "X",
                    tenths(at.x),
                    { onSet(values.moved(transform, Offset(it, at.y))) },
                    Modifier.testTag("value:x"),
                )
                ValueField(
                    "Y",
                    tenths(at.y),
                    { onSet(values.moved(transform, Offset(at.x, it))) },
                    Modifier.testTag("value:y"),
                )
            }

            Motion.Rotation -> ValueField(
                "°",
                tenths(transform.rotation),
                { onSet(transform.copy(rotation = MotionValues.ROTATION.rounded(it))) },
                Modifier.testTag("value:rotation"),
            )

            Motion.Scale -> ValueField(
                "%",
                tenths(transform.scale * 100),
                { onSet(transform.copy(scale = MotionValues.SCALE.rounded(it) / 100)) },
                Modifier.testTag("value:scale"),
            )
        }
    }
}

@Composable
private fun Kinds(chosen: Motion, onPick: (Motion) -> Unit) {
    val colors = ClipraTheme.colors
    Column(
        modifier = Modifier
            .width(78.dp)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Motion.entries.forEach { kind ->
            val on = kind == chosen
            val tint = if (on) colors.onAccent else colors.textPrimary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(ClipraTheme.shapes.segment)
                    .background(if (on) colors.accent else colors.trayControl)
                    .selectable(on, role = Role.Tab) { onPick(kind) }
                    .testTag("motion:${kind.name}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(
                    5.dp,
                    Alignment.CenterHorizontally,
                ),
            ) {
                ClipraIcon(kind.icon, contentDescription = null, tint = tint, size = 16.dp)
                Text(
                    text = stringResource(kind.label),
                    style = ClipraTheme.typography.toolLabel,
                    color = tint,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The curve of the part the playhead is in, and the four that have a name. */
@Composable
private fun CurvePart(scene: PanelScene, motion: MotionActions, modifier: Modifier) {
    val colors = ClipraTheme.colors
    val clip = scene.clip
    val part by remember(clip) { derivedStateOf { clip.partAt(scene.clipTimeUs()) } }
    val from = part
    val curve = from?.let { time -> clip.transform.keyframeAt(time)?.curve } ?: Curve.Smooth
    val set = { next: Curve -> if (from != null) motion.onCurve(clip.id, from, next) }
    CurveEditor(
        label = stringResource(R.string.editor_curve_editor),
        curve = curve,
        enabled = from != null,
        onCommit = set,
        modifier = modifier.fillMaxWidth(),
    )
    Row(
        modifier = Modifier.alpha(if (from != null) 1f else 0.4f),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        NamedCurve.entries.forEach { named ->
            val on = from != null && curve == named.curve
            val tint = if (on) colors.background else colors.textPrimary
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(ClipraTheme.shapes.segment)
                    .background(if (on) colors.textPrimary else colors.trayControl)
                    .selectable(on, enabled = from != null, role = Role.RadioButton) {
                        set(named.curve)
                    }
                    .testTag("curve:${named.name}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(
                    5.dp,
                    Alignment.CenterHorizontally,
                ),
            ) {
                Canvas(Modifier.size(15.dp)) { drawCurveIcon(named.curve, tint) }
                Text(
                    text = stringResource(named.label),
                    style = ClipraTheme.typography.toolLabel,
                    color = tint,
                    maxLines = 1,
                )
            }
        }
    }
}

private val NamedCurve.label: Int
    @StringRes get() = when (this) {
        NamedCurve.Smooth -> R.string.editor_curve_smooth
        NamedCurve.Bounce -> R.string.editor_curve_bounce
        NamedCurve.Rush -> R.string.editor_curve_rush
        NamedCurve.Gentle -> R.string.editor_curve_gentle
    }

/** The keyframe that starts the part of the motion at or nearest [timeUs]; null without parts. */
internal fun Clip.partAt(timeUs: Long): Long? {
    val times = transform.keyframes.map { it.timeUs }.sorted()
    if (times.size < 2) return null
    return times.dropLast(1).lastOrNull { it <= timeUs } ?: times.first()
}

/** A transform in the numbers the panel shows: pixels of the finished video, degrees, percent. */
internal data class MotionValues(val width: Int, val height: Int) {
    val x = axis(width)
    val y = axis(height)

    fun position(transform: Transform) =
        Offset((transform.x + 0.5f) * width, (transform.y + 0.5f) * height)

    fun moved(transform: Transform, to: Offset): Transform =
        transform.copy(x = to.x / width - 0.5f, y = to.y / height - 0.5f)

    /** Where the clip goes over its whole length; nothing for one that stays. */
    fun trail(clip: Clip): List<Offset> {
        val times = clip.transform.keyframes.map { it.timeUs }
        if (times.size < 2) return emptyList()
        val from = times.min()
        val length = times.max() - from
        return List(TRAIL + 1) { position(clip.transformAt(from + length * it / TRAIL)) }
    }

    private fun axis(length: Int) = PadAxis(
        range = -length * 0.5f..length * 1.5f,
        default = length / 2f,
        unit = length / 400f,
        snaps = listOf(length / 2f),
        step = 0.1f,
    )

    companion object {
        private const val TRAIL = 48
        val ROTATION = PadAxis(
            range = -360f..360f,
            default = 0f,
            unit = 0.5f,
            snaps = (-8..8).map { it * 45f },
            step = 0.1f,
        )
        val SCALE = PadAxis(5f..2000f, 100f, snaps = listOf(100f), step = 0.1f)
    }
}
