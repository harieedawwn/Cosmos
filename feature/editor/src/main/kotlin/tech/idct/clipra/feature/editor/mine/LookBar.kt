package tech.idct.clipra.feature.editor.mine

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.IconAction
import tech.idct.clipra.core.designsystem.component.SilkTray
import tech.idct.clipra.core.designsystem.component.TextAction
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.feature.editor.R

/** In the place of the tools while the look of one clip is given to the ones tapped. */
@Composable
internal fun LookBar(actions: QuickActions) {
    BackHandler(onBack = actions.onLookDone)
    SilkTray(
        Modifier
            .fillMaxWidth()
            .testTag("look-bar"),
    ) {
        Row(
            Modifier
                .navigationBarsPadding()
                .heightIn(min = 58.dp)
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.editor_look_tap),
                style = ClipraTheme.typography.chip,
                color = ClipraTheme.colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            TextAction(
                text = stringResource(R.string.editor_look_all),
                onClick = actions.onLookForAll,
                modifier = Modifier.testTag("look-all"),
            )
            IconAction(
                icon = ClipraIcons.Check,
                contentDescription = stringResource(R.string.editor_layers_done),
                onClick = actions.onLookDone,
                modifier = Modifier.testTag("look-done"),
            )
        }
    }
}
