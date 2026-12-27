package tech.idct.clipra.feature.editor.panel

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.pad.PadAxis
import tech.idct.clipra.core.designsystem.pad.PrecisionPad
import tech.idct.clipra.core.model.volumeAt
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.track.secondsText
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private enum class VolumeTab { Volume, FadeIn, FadeOut }

/** How loud a clip is, 0 to 200 %, and how long it takes to come in and go. */
@Composable
internal fun VolumePanel(scene: PanelScene, actions: PanelActions, modifier: Modifier) {
    var tab by rememberSaveable { mutableStateOf(VolumeTab.Volume) }
    val clip = scene.clip
    val audio = clip.audio
    val volume by remember(clip) { derivedStateOf { clip.volumeAt(scene.clipTimeUs()) } }
    val names = mapOf(
        VolumeTab.Volume to stringResource(R.string.editor_tool_volume),
        VolumeTab.FadeIn to stringResource(R.string.editor_tablet_fade_in),
        VolumeTab.FadeOut to stringResource(R.string.editor_tablet_fade_out),
    )
    PanelTabs(
        tabs = VolumeTab.entries.map { entry ->
            PanelTab(entry.name, names.getValue(entry), selected = entry == tab) { tab = entry }
        } + PanelTab("more", stringResource(R.string.editor_panel_more)) { actions.onMoreAudio() },
        onClose = actions.onClose,
    )
    val pad = modifier
        .fillMaxWidth()
        .padding(top = 12.dp)
    if (tab == VolumeTab.Volume) {
        val axis = remember { PadAxis(0f..200f, 100f, snaps = listOf(0f, 100f, 200f)) }
        PrecisionPad(
            label = names.getValue(tab),
            value = volume * 100,
            axis = axis,
            text = { "${it.roundToInt()} %" },
            onCommit = { actions.onVolume(clip.id, it / 100) },
            modifier = pad,
        )
        return
    }
    // A fade is at most as long as the clip; one pad unit is a fiftieth of a second.
    val longest = (clip.durationUs / 1_000_000f).coerceIn(0.1f, LONGEST_FADE)
    val axis = remember(longest) {
        PadAxis(0f..longest, 0f, unit = 0.02f, snaps = listOf(0f), step = 0.1f)
    }
    val seconds = stringResource(R.string.editor_animate_seconds)
    val fadeIn = tab == VolumeTab.FadeIn
    PrecisionPad(
        label = names.getValue(tab),
        value = (if (fadeIn) audio.fadeInUs else audio.fadeOutUs) / 1_000_000f,
        axis = axis,
        text = { seconds.format(secondsText((it * 1_000_000).roundToLong())) },
        onCommit = {
            val us = (it * 1_000_000).roundToLong()
            actions.onAudio(
                clip.id,
                if (fadeIn) audio.copy(fadeInUs = us) else audio.copy(fadeOutUs = us),
            )
        },
        modifier = pad,
    )
}

private const val LONGEST_FADE = 10f
