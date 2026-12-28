package tech.idct.clipra.feature.editor.arrange

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.data.mine.Arrangement
import tech.idct.clipra.core.data.mine.Bar
import tech.idct.clipra.core.data.mine.MyCosmos
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.IconAction
import tech.idct.clipra.core.designsystem.component.SilkTray
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.mine.LocalMine
import tech.idct.clipra.feature.editor.panel.PanelTab
import tech.idct.clipra.feature.editor.panel.PanelTabs
import tech.idct.clipra.feature.editor.tools.isPetals

/** The bars of a mode that can be arranged, in the order of their tabs. */
private fun barsOf(mode: CosmosMode): List<Bar> = if (mode == CosmosMode.Effect) {
    listOf(Bar.Effect, Bar.EffectPetals)
} else {
    listOf(Bar.Edit, Bar.Clip, Bar.EditPetals)
}

private val Bar.title: Int
    get() = when (this) {
        Bar.Edit, Bar.Effect -> R.string.editor_arrange_bar
        Bar.Clip -> R.string.editor_arrange_clip
        Bar.EditPetals, Bar.EffectPetals -> R.string.editor_arrange_petals
    }

/** The tools of the mode, to put in another order or away in a drawer; what moves is kept at once. */
@Composable
internal fun ArrangePanel(
    start: Bar,
    onChange: ((MyCosmos) -> MyCosmos) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)
    var bar by rememberSaveable(start) { mutableStateOf(start) }
    // Counts the resets, each of which starts from the defaults again.
    var resets by remember { mutableIntStateOf(0) }
    val mode = ClipraTheme.mode
    SilkTray(modifier.testTag("arrange")) {
        Column(
            Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(start = 12.dp, top = 4.dp, end = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PanelTabs(
                    barsOf(mode).map {
                        PanelTab(it.name, stringResource(it.title), it == bar) { bar = it }
                    },
                    onClose = null,
                    Modifier.weight(1f),
                )
                IconAction(
                    icon = ClipraIcons.Reset,
                    contentDescription = stringResource(R.string.editor_arrange_reset),
                    onClick = {
                        onChange { it.copy(bars = it.bars - bar) }
                        resets++
                    },
                    enabled = bar in LocalMine.current.bars,
                    modifier = Modifier.testTag("arrange-reset"),
                )
                IconAction(
                    icon = ClipraIcons.Check,
                    contentDescription = stringResource(R.string.editor_layers_done),
                    onClick = onClose,
                    modifier = Modifier.testTag("arrange-done"),
                )
            }
            key(bar, resets) {
                val keep = { next: Arrangement ->
                    onChange { it.copy(bars = it.bars + (bar to next)) }
                }
                BoxWithConstraints(Modifier.weight(1f)) {
                    val room = maxHeight - 6.dp
                    val board = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(top = 6.dp, end = 8.dp, bottom = 12.dp)
                    if (bar.isPetals) {
                        PetalBoard(bar, room, keep, board)
                    } else {
                        BarBoard(bar, room, keep, board)
                    }
                }
            }
        }
    }
}
