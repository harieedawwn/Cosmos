package tech.idct.clipra.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import tech.idct.clipra.core.data.mine.AddSide
import tech.idct.clipra.core.data.mine.MyCosmos
import tech.idct.clipra.core.data.mine.MyCosmosStore
import tech.idct.clipra.core.data.mine.OpenIn
import tech.idct.clipra.core.data.mine.PadPace
import tech.idct.clipra.core.data.mine.PreviewLook
import tech.idct.clipra.core.data.mine.TrackHeight
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.HeaderNavigation
import tech.idct.clipra.core.designsystem.component.ScreenHeader
import tech.idct.clipra.core.designsystem.component.TextAction
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.model.AspectRatio
import tech.idct.clipra.core.model.FrameRate
import tech.idct.clipra.core.model.Transitions
import javax.inject.Inject

@HiltViewModel
class MyCosmosViewModel @Inject constructor(val store: MyCosmosStore) : ViewModel()

@Composable
internal fun MyCosmosDestination(
    actions: SettingsNavigationActions,
    viewModel: MyCosmosViewModel = hiltViewModel(),
) {
    val mine by viewModel.store.state.collectAsStateWithLifecycle()
    SettingsGround {
        MyCosmosScreen(
            mine = mine ?: return@SettingsGround,
            onChange = viewModel.store::change,
            onReset = viewModel.store::reset,
            onBack = actions.onBack,
            transitionName = actions.transitionName,
        )
    }
}

/** How the user has Cosmos, in short groups. Every choice holds from the moment it is made. */
@Composable
fun MyCosmosScreen(
    mine: MyCosmos,
    onChange: ((MyCosmos) -> MyCosmos) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    transitionName: @Composable (type: String) -> String = { it },
) {
    var asking by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ClipraTheme.colors.background)
            .safeDrawingPadding()
            .testTag("screen:MyCosmos"),
    ) {
        ScreenHeader(
            title = stringResource(R.string.settings_mine),
            navigation = HeaderNavigation.Back,
            onNavigate = onBack,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionLabel(R.string.settings_mine_timeline)
            Choice(
                R.string.settings_track_height,
                TrackHeight.entries,
                mine.trackHeight,
                { stringResource(it.label) },
                "track-height",
            ) { next -> onChange { it.copy(trackHeight = next) } }
            Choice(
                R.string.settings_add_side,
                AddSide.entries,
                mine.addSide,
                { stringResource(it.label) },
                "add-side",
            ) { next -> onChange { it.copy(addSide = next) } }
            Switched(R.string.settings_snapping, mine.snapping, "snapping") { on ->
                onChange { it.copy(snapping = on) }
            }
            Choice(
                R.string.settings_photo,
                MyCosmos.PHOTO_SECONDS,
                mine.photoSeconds,
                { it.toString() },
                "photo",
            ) { next -> onChange { it.copy(photoSeconds = next) } }
            Pick(
                R.string.settings_transition,
                listOf(null) + Transitions.all,
                mine.transition,
                { if (it == null) stringResource(R.string.settings_none) else transitionName(it) },
                "transition",
            ) { next -> onChange { it.copy(transition = next) } }

            SectionLabel(R.string.settings_mine_hands)
            Choice(
                R.string.settings_pad,
                PadPace.entries,
                mine.padPace,
                { stringResource(it.label) },
                "pad",
            ) { next -> onChange { it.copy(padPace = next) } }
            Switched(R.string.settings_haptics, mine.haptics, "haptics") { on ->
                onChange { it.copy(haptics = on) }
            }
            Hands(mine, onChange)

            SectionLabel(R.string.settings_mine_projects)
            Choice(
                R.string.settings_open_in,
                OpenIn.entries,
                mine.openIn,
                { stringResource(it.label) },
                "open-in",
            ) { next -> onChange { it.copy(openIn = next) } }
            Pick(
                R.string.settings_ratio,
                listOf(null) + AspectRatio.entries,
                mine.ratio,
                { it?.label ?: stringResource(R.string.settings_ask) },
                "ratio",
            ) { next -> onChange { it.copy(ratio = next) } }
            Pick(
                R.string.settings_frame_rate,
                listOf(null) + FrameRate.entries,
                mine.frameRate,
                { it?.fps?.toString() ?: stringResource(R.string.settings_ask) },
                "frame-rate",
            ) { next -> onChange { it.copy(frameRate = next) } }

            SectionLabel(R.string.settings_mine_look)
            Choice(
                R.string.settings_preview,
                PreviewLook.entries,
                mine.preview,
                { stringResource(it.label) },
                "preview",
            ) { next -> onChange { it.copy(preview = next) } }
            Switched(
                R.string.settings_measures,
                mine.measures,
                "measures",
                note = R.string.settings_measures_note,
            ) { on -> onChange { it.copy(measures = on) } }
            AccentRow(R.string.settings_accent_edit, CosmosMode.Edit, mine.editAccent) { id ->
                onChange { it.copy(editAccent = id) }
            }
            AccentRow(R.string.settings_accent_effect, CosmosMode.Effect, mine.effectAccent) { id ->
                onChange { it.copy(effectAccent = id) }
            }

            TextAction(
                text = stringResource(R.string.settings_reset),
                onClick = { asking = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .testTag("mine-reset"),
            )
        }
    }
    if (asking) {
        ResetDialog(
            onReset = {
                asking = false
                onReset()
            },
            onDismiss = { asking = false },
        )
    }
}

/** The gestures that can surprise, each on its own while they are on at all. */
@Composable
private fun Hands(mine: MyCosmos, onChange: ((MyCosmos) -> MyCosmos) -> Unit) {
    Switched(
        R.string.settings_gestures,
        mine.gestures,
        "gestures",
        note = R.string.settings_gestures_note,
    ) { on -> onChange { it.copy(gestures = on) } }
    if (mine.gestures) {
        Switched(R.string.settings_loop, mine.holdToLoop, "loop") { on ->
            onChange { it.copy(holdToLoop = on) }
        }
        Switched(R.string.settings_jump, mine.jumpToCut, "jump") { on ->
            onChange { it.copy(jumpToCut = on) }
        }
    }
    Switched(R.string.settings_recent, mine.recentCommands, "recent") { on ->
        // What was remembered goes as well.
        onChange { it.copy(recentCommands = on, recent = if (on) it.recent else emptyList()) }
    }
}

@Composable
private fun ResetDialog(onReset: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_reset_title)) },
        text = { Text(stringResource(R.string.settings_reset_body)) },
        confirmButton = {
            TextButton(onClick = onReset, modifier = Modifier.testTag("mine-reset-confirm")) {
                Text(stringResource(R.string.settings_reset_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) }
        },
    )
}

private val TrackHeight.label
    get() = when (this) {
        TrackHeight.Thin -> R.string.settings_thin
        TrackHeight.Normal -> R.string.settings_normal
        TrackHeight.Large -> R.string.settings_large
    }

private val AddSide.label
    get() = if (this == AddSide.Left) R.string.settings_left else R.string.settings_right

private val PadPace.label
    get() = when (this) {
        PadPace.Slow -> R.string.settings_slow
        PadPace.Normal -> R.string.settings_normal
        PadPace.Fast -> R.string.settings_fast
    }

private val OpenIn.label
    get() = when (this) {
        OpenIn.Edit -> R.string.settings_open_edit
        OpenIn.Effect -> R.string.settings_open_effect
        OpenIn.Last -> R.string.settings_open_last
    }

private val PreviewLook.label
    get() = when (this) {
        PreviewLook.Auto -> R.string.settings_preview_auto
        PreviewLook.Sharp -> R.string.settings_preview_sharp
        PreviewLook.Light -> R.string.settings_preview_light
    }
