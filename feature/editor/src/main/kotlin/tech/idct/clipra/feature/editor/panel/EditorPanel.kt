package tech.idct.clipra.feature.editor.panel

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.IconAction
import tech.idct.clipra.core.designsystem.component.SilkTray
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.model.AudioSettings
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Speed
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.tools.fadeEnd

/** The panels that change one value on the precision pad, in the place of timeline and tools. */
enum class EditorPanel { Volume, Speed }

/** What the panels change, each once per drag: one undo step. */
class PanelActions(
    val onClose: () -> Unit,
    val onAudio: (clipId: String, AudioSettings) -> Unit = { _, _ -> },
    val onSpeed: (clipId: String, Speed) -> Unit = { _, _ -> },
    /** The whole Audio screen, and the speed curves. */
    val onMoreAudio: () -> Unit = {},
    val onCurve: () -> Unit = {},
)

@Composable
fun ClipPanel(
    panel: EditorPanel,
    clip: Clip,
    actions: PanelActions,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = actions.onClose)
    SilkTray(modifier = modifier.testTag("panel:${panel.name}")) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
        ) {
            when (panel) {
                EditorPanel.Volume -> VolumePanel(clip, actions, Modifier.weight(1f))
                EditorPanel.Speed -> SpeedPanel(clip, actions, Modifier.weight(1f))
            }
        }
    }
}

/** One choice of a panel's top row. */
class PanelTab(
    val id: String,
    val label: String,
    val selected: Boolean = false,
    /** It goes somewhere or turns something on, rather than being one of several to choose. */
    val onClick: () -> Unit,
)

/** The top row of a panel: its tabs, and the tick that closes it. */
@Composable
internal fun PanelTabs(tabs: List<PanelTab>, onClose: () -> Unit) {
    val colors = ClipraTheme.colors
    val scroll = rememberScrollState()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fadeEnd(scroll)
                .horizontalScroll(scroll),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tabs.forEach { tab ->
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(CircleShape)
                        .background(if (tab.selected) colors.accent else Color.Transparent)
                        .selectable(tab.selected, role = Role.Tab, onClick = tab.onClick)
                        .padding(horizontal = 12.dp)
                        .testTag("tab:${tab.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab.label,
                        style = ClipraTheme.typography.chip,
                        color = if (tab.selected) colors.onAccent else colors.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        IconAction(
            icon = ClipraIcons.Check,
            contentDescription = stringResource(R.string.editor_layers_done),
            onClick = onClose,
            modifier = Modifier.testTag("panel-done"),
        )
    }
}
