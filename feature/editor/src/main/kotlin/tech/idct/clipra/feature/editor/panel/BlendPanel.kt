package tech.idct.clipra.feature.editor.panel

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import tech.idct.clipra.core.designsystem.pad.PadAxis
import tech.idct.clipra.core.designsystem.pad.PrecisionPad
import tech.idct.clipra.core.model.BlendMode
import tech.idct.clipra.core.model.opacityAt
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.layers.blendLabel

/** How the clip mixes with what is under it, and how much of it shows. */
@Composable
internal fun BlendPanel(scene: PanelScene, actions: PanelActions, modifier: Modifier) {
    val clip = scene.clip
    val opacity by remember(clip) { derivedStateOf { clip.opacityAt(scene.clipTimeUs()) } }
    PanelTabs(
        BlendMode.entries.map { mode ->
            PanelTab(mode.name, blendLabel(mode), selected = mode == clip.blend) {
                actions.onBlend(clip.id, mode, opacity)
            }
        },
        onClose = actions.onClose,
    )
    PrecisionPad(
        label = stringResource(R.string.editor_panel_opacity),
        value = opacity * 100,
        axis = OPACITY,
        text = { "${it.roundToInt()} %" },
        onCommit = { actions.onBlend(clip.id, clip.blend, it / 100) },
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        onChange = { actions.onOpacityLive(clip.id, it / 100) },
    )
}

private val OPACITY = PadAxis(0f..100f, 100f, unit = 0.5f, snaps = listOf(0f, 50f, 100f), step = 1f)
