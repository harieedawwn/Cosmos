package tech.idct.clipra.feature.editor.panel

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.IconAction
import tech.idct.clipra.core.designsystem.component.SilkTray
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.model.AudioSettings
import tech.idct.clipra.core.model.BlendMode
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.ShapeSpec
import tech.idct.clipra.core.model.Speed
import tech.idct.clipra.core.model.edit.KeyframeTarget
import tech.idct.clipra.feature.editor.EditorUiState
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.tools.moreAtEnd
import tech.idct.clipra.feature.editor.track.TrackActions
import tech.idct.clipra.feature.editor.track.TrackPictures

/**
 * The panels that change the chosen clip, in the place of the tools. A [whole] one takes the
 * timeline's room too; one [onPicture] changes what is seen, so the clip has to be on screen.
 */
enum class EditorPanel(
    val whole: Boolean = false,
    val onPicture: Boolean = false,
    /** What it changes that can have keyframes. */
    val keys: KeyframeTarget? = null,
) {
    Volume(keys = KeyframeTarget.Volume),
    Speed,
    Motion(whole = true, onPicture = true, keys = KeyframeTarget.Transform),

    /** Its own values have none; its place, which a finger changes meanwhile, does. */
    Shape(onPicture = true, keys = KeyframeTarget.Transform),
    Blend(onPicture = true, keys = KeyframeTarget.Opacity),
    Color(onPicture = true, keys = KeyframeTarget.Color),
}

/** What a panel shows: the chosen [clip], and the timeline's own pieces for its strip. */
class PanelScene(
    val state: EditorUiState,
    val clip: Clip,
    val playing: Boolean,
    val playheadUs: () -> Long,
    val dpPerSecond: () -> Float,
    val pictures: TrackPictures,
    val track: TrackActions,
) {
    val project: Project get() = state.project!!

    /** The playhead in the clip's own time. */
    fun clipTimeUs(): Long = (playheadUs() - clip.startUs).coerceIn(0, clip.durationUs)
}

/** What the panels change, each once per drag: one undo step. The "live" ones only show it. */
class PanelActions(
    val onClose: () -> Unit,
    val onAudio: (clipId: String, AudioSettings) -> Unit = { _, _ -> },
    val onVolume: (clipId: String, Float) -> Unit = { _, _ -> },
    /** Adds a keyframe at the playhead, or deletes the one there. */
    val onKeyframe: (KeyframeTarget) -> Unit = {},
    val onSpeed: (clipId: String, Speed) -> Unit = { _, _ -> },
    /** The whole Audio screen, and the speed curves. */
    val onMoreAudio: () -> Unit = {},
    val onCurve: () -> Unit = {},
    val onPlayPause: () -> Unit = {},
    val motion: MotionActions = MotionActions(),
    val onShape: (clipId: String, ShapeSpec) -> Unit = { _, _ -> },
    val onShapeLive: (clipId: String, ShapeSpec) -> Unit = { _, _ -> },
    val onBlend: (clipId: String, BlendMode, Float) -> Unit = { _, _, _ -> },
    val onOpacityLive: (clipId: String, Float) -> Unit = { _, _ -> },
    val color: ColorActions = ColorActions(),
)

@Composable
fun ClipPanel(
    panel: EditorPanel,
    scene: PanelScene,
    actions: PanelActions,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = actions.onClose)
    if (panel == EditorPanel.Motion) {
        MotionPanel(scene, actions, modifier.testTag("panel:${panel.name}"))
        return
    }
    val clip = scene.clip
    SilkTray(modifier = modifier.testTag("panel:${panel.name}")) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 12.dp),
        ) {
            val fill = if (panel.whole) Modifier.weight(1f) else Modifier.height(PAD_HEIGHT)
            when (panel) {
                EditorPanel.Volume -> VolumePanel(scene, actions, fill)
                EditorPanel.Speed -> SpeedPanel(clip, actions, fill)
                EditorPanel.Shape -> ShapePanel(clip, actions, fill)
                EditorPanel.Blend -> BlendPanel(scene, actions, fill)
                EditorPanel.Color -> ColorPanel(scene, actions)
                EditorPanel.Motion -> Unit
            }
        }
    }
}

/** A pad with the timeline still over it, and the 12 dp above it. */
private val PAD_HEIGHT = 152.dp

/** One choice of a panel's top row. */
class PanelTab(
    val id: String,
    val label: String,
    val selected: Boolean = false,
    @param:DrawableRes val icon: Int? = null,
    /** It goes somewhere or turns something on, rather than being one of several to choose. */
    val onClick: () -> Unit,
)

/** A row of tabs; the panel's top one has the tick that closes it. */
@Composable
internal fun PanelTabs(
    tabs: List<PanelTab>,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = ClipraTheme.colors
    val scroll = rememberScrollState()
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .moreAtEnd(scroll, colors.textSecondary)
                .horizontalScroll(scroll),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            tabs.forEach { tab ->
                val view = remember(tab.id) { BringIntoViewRequester() }
                LaunchedEffect(tab.selected) { if (tab.selected) view.bringIntoView() }
                Box(
                    modifier = Modifier
                        .bringIntoViewRequester(view)
                        .heightIn(min = 44.dp)
                        .selectable(tab.selected, role = Role.Tab, onClick = tab.onClick)
                        .testTag("tab:${tab.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    val tint = if (tab.selected) colors.onAccent else colors.textPrimary
                    // Drawn lower than what takes the touch.
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (tab.selected) colors.accent else Color.Transparent)
                            .heightIn(min = 34.dp)
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        tab.icon?.let {
                            ClipraIcon(it, contentDescription = null, tint = tint, size = 16.dp)
                        }
                        Text(
                            text = tab.label,
                            style = ClipraTheme.typography.chip,
                            color = tint,
                            maxLines = 2,
                            softWrap = false,
                        )
                    }
                }
            }
        }
        if (onClose != null) {
            IconAction(
                icon = ClipraIcons.Check,
                contentDescription = stringResource(R.string.editor_layers_done),
                onClick = onClose,
                modifier = Modifier.testTag("panel-done"),
            )
        }
    }
}
