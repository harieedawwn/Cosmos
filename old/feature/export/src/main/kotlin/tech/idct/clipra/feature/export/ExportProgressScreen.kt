package tech.idct.clipra.feature.export

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import tech.idct.clipra.core.data.project.ProjectRepository
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraCard
import tech.idct.clipra.core.designsystem.component.HeaderNavigation
import tech.idct.clipra.core.designsystem.component.OnDeviceCard
import tech.idct.clipra.core.designsystem.component.PrimaryButton
import tech.idct.clipra.core.designsystem.component.ScreenHeader
import tech.idct.clipra.core.designsystem.component.SecondaryButton
import tech.idct.clipra.core.designsystem.component.TextAction
import tech.idct.clipra.core.designsystem.component.openStorageSettings
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.engine.export.ExportEvent
import tech.idct.clipra.core.engine.export.ExportFailure
import tech.idct.clipra.core.engine.export.ExportManager
import tech.idct.clipra.core.engine.export.ExportState
import tech.idct.clipra.core.model.export.ExportSettings
import javax.inject.Inject

@HiltViewModel
class ExportProgressViewModel @Inject constructor(
    private val exports: ExportManager,
    projects: ProjectRepository,
    @param:ApplicationContext private val context: Context,
    savedState: SavedStateHandle,
) : ViewModel() {
    val state: StateFlow<ExportState> = exports.state

    /** Android ended Clipra, or its activity, with this screen open, and brought it back. */
    private val restored = savedState.get<Boolean>("opened") == true

    /** The export ended with the process: there is nothing to show. */
    val gone = restored && exports.state.value == ExportState.Idle

    /** This screen has had an export to show. */
    private var shown = false

    /** Another task of Clipra's has shown or cancelled this export: nothing is left to show. */
    val shownElsewhere: Boolean get() = shown && exports.state.value == ExportState.Idle

    init {
        savedState["opened"] = true
        // Opened from Export with a project, to start it, once (unless one is running).
        val starting = savedState.get<String>("projectId")
            ?.takeIf { !restored && exports.state.value !is ExportState.Running }
        // The last export's result, finished while no one watched, isn't this one's. Taken for
        // it, this screen opened the saved video before the new export had even started.
        if (starting != null) exports.dismiss()
        // Only after that: the last result must not count as this screen's export.
        viewModelScope.launch {
            exports.state.first { it != ExportState.Idle }
            shown = true
        }
        // Opened from Export with a project: start it. Opened from the notification: just show.
        if (starting != null) {
            viewModelScope.launch {
                val project = projects.load(starting) ?: return@launch
                exports.start(
                    project,
                    project.exportSettings ?: ExportSettings.forProject(project.format),
                )
                ExportService.start(context)
            }
        }
    }

    fun pause() = exports.pause()

    fun resume() = exports.resume()

    fun cancel() = exports.cancel()

    fun setVisible(visible: Boolean) = exports.setProgressScreenVisible(visible)
}

/**
 * Exporting (ExportProgress board): percent, frame count and time left, the progress bar, the
 * files being saved, Pause or Resume, Keep editing and Cancel export.
 */
@Composable
fun ExportProgressScreen(
    state: ExportState,
    onKeepEditing: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    /** Back to the editor to find the files a failed export missed; null without an editor. */
    onFindMissing: (() -> Unit)? = null,
) {
    val colors = ClipraTheme.colors
    val type = ClipraTheme.typography
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .testTag("screen:ExportProgress"),
    ) {
        ScreenHeader(
            title = stringResource(
                if (state is ExportState.Failed) {
                    R.string.export_title_export
                } else {
                    R.string.export_progress_title
                },
            ),
            navigation = HeaderNavigation.Close,
            onNavigate = onKeepEditing,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when {
                state is ExportState.Running -> Running(state)
                state is ExportState.Failed -> Failure(state.failure)
            }
        }
        if (state is ExportState.Running) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrimaryButton(
                    text = stringResource(R.string.export_keep_editing),
                    onClick = onKeepEditing,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = stringResource(
                        if (state.paused) R.string.export_resume else R.string.export_pause,
                    ),
                    onClick = if (state.paused) onResume else onPause,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .testTag("pause"),
                )
            }
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                TextAction(
                    text = stringResource(R.string.export_cancel),
                    onClick = onCancel,
                    color = colors.danger,
                    modifier = Modifier.testTag("cancel"),
                )
            }
        } else {
            // What failed says what to do next; the cross above always goes back.
            val context = LocalContext.current
            val failure = (state as? ExportState.Failed)?.failure
            val (label, action) = when {
                failure == ExportFailure.Storage ->
                    R.string.export_open_storage to { context.openStorageSettings() }

                failure == ExportFailure.MissingMedia && onFindMissing != null ->
                    R.string.export_left_out_find to onFindMissing

                else -> R.string.export_back_to_editing to onKeepEditing
            }
            PrimaryButton(
                text = stringResource(label),
                onClick = action,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            )
        }
    }
}

@Composable
private fun Running(state: ExportState.Running) {
    val colors = ClipraTheme.colors
    val type = ClipraTheme.typography
    val percent = (state.progress * 100).toInt()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "$percent%",
            style = type.numberLarge,
            color = colors.textPrimary,
            modifier = Modifier.testTag("percent"),
        )
        Text(
            text = stringResource(R.string.export_frames, state.framesDone, state.framesTotal),
            style = type.meta.copy(fontSize = type.body.fontSize),
            color = colors.textSecondary,
        )
        val left = state.secondsLeft
        Text(
            text = when {
                state.paused -> stringResource(R.string.export_paused)
                left == null -> stringResource(R.string.export_starting)
                else -> stringResource(R.string.export_seconds_left, left)
            },
            style = type.meta.copy(fontSize = type.body.fontSize),
            color = colors.textSecondary,
        )
    }
    ProgressBar(state.progress, if (state.paused) colors.textTertiary else colors.accent)
    Text(
        text = stringResource(
            R.string.export_settings_line,
            state.settings.codecLabel(),
            state.width,
            state.height,
            state.settings.frameRate.fps,
        ),
        style = type.meta.copy(fontSize = type.chip.fontSize),
        color = colors.textSecondary,
    )
    OnDeviceCard(
        title = stringResource(R.string.export_leave_title),
        subtitle = stringResource(R.string.export_leave_body),
        icon = ClipraIcons.Notification,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        text = stringResource(R.string.export_saving),
        style = type.sectionLabel,
        color = colors.textSecondary,
    )
    ClipraCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = state.fileName,
                style = type.bodyStrong,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(text = "$percent%", style = type.chip, color = colors.accent)
        }
    }
}

@Composable
private fun ProgressBar(progress: Float, color: androidx.compose.ui.graphics.Color) {
    val colors = ClipraTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape)
            .background(colors.surfaceRaised),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(8.dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

@Composable
private fun Failure(failure: ExportFailure) {
    val colors = ClipraTheme.colors
    val type = ClipraTheme.typography
    Spacer(Modifier.size(8.dp))
    Text(
        text = stringResource(R.string.export_failed_title),
        style = type.screenTitle,
        color = colors.textPrimary,
    )
    Text(
        text = stringResource(
            when (failure) {
                ExportFailure.Unsupported -> R.string.export_failed_unsupported
                ExportFailure.MissingMedia -> R.string.export_failed_media
                ExportFailure.Storage -> R.string.export_failed_storage
                ExportFailure.Other -> R.string.export_failed_other
            },
        ),
        style = type.body,
        color = colors.textSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .testTag("failure"),
    )
}

internal fun ExportSettings.codecLabel(): String = when (codec) {
    tech.idct.clipra.core.model.export.VideoCodec.H264 -> "H.264"
    tech.idct.clipra.core.model.export.VideoCodec.HEVC -> "HEVC"
    tech.idct.clipra.core.model.export.VideoCodec.AV1 -> "AV1"
}
