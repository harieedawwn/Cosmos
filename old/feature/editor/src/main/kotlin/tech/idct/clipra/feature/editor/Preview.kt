package tech.idct.clipra.feature.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import tech.idct.clipra.core.designsystem.component.VideoSurface
import tech.idct.clipra.core.engine.preview.PreviewPlayer
import tech.idct.clipra.feature.editor.mine.LocalMine

/** The preview: the player's picture, and how it does when the user wants to know. */
@Composable
fun PreviewSurface(player: PreviewPlayer, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        VideoSurface(
            onAttach = { surface, width, height -> player.attach(surface, width, height) },
            onDetach = player::detach,
            modifier = Modifier
                .fillMaxSize()
                .testTag("preview-surface"),
        )
        if (LocalMine.current.measures) PreviewMeasures(player, Modifier.align(Alignment.TopStart))
    }
}
