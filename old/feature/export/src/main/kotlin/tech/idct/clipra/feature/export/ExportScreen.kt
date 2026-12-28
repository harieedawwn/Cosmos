package tech.idct.clipra.feature.export

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.adaptive.LocalWindowLayout
import tech.idct.clipra.core.designsystem.adaptive.WindowLayout
import tech.idct.clipra.core.designsystem.component.ChoiceCard
import tech.idct.clipra.core.designsystem.component.ClipraChip
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.PrimaryButton
import tech.idct.clipra.core.designsystem.component.ScreenHeader
import tech.idct.clipra.core.designsystem.component.Segment
import tech.idct.clipra.core.designsystem.component.SegmentedControl
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.theme.ClipraDimens
import tech.idct.clipra.core.model.FrameRate
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Resolution
import tech.idct.clipra.core.model.Srt
import tech.idct.clipra.core.model.export.CaptionMode
import tech.idct.clipra.core.model.export.ExportExtra
import tech.idct.clipra.core.model.export.ExportQuality
import tech.idct.clipra.core.model.export.ExportSettings
import tech.idct.clipra.core.model.export.VideoCodec
import tech.idct.clipra.core.model.export.formatEstimate

/** What the phone's encoders can do, for the options of the current project. */
data class EncoderSupport(
    /** Codecs with an encoder for the chosen output size. */
    val codecs: Set<VideoCodec> = VideoCodec.entries.toSet(),
    /** Resolutions some encoder of the chosen codec takes, in the project's ratio. */
    val resolutions: Set<Resolution> = Resolution.entries.toSet(),
)

/**
 * Export (docs/ref/ui-2): the picture, two honest choices with their size and time, and every
 * setting behind "own settings". Options the phone can't encode stay visible there, disabled, with
 * the reason.
 */
@Composable
fun ExportScreen(
    project: Project,
    settings: ExportSettings,
    support: EncoderSupport,
    onChange: (ExportSettings) -> Unit,
    onExport: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** The cover frame and the filmstrip the tablet shows (#70, TabletExport). */
    preview: ExportPreview = ExportPreview(),
    /** About how long an export takes; null while this phone has not shown it yet. */
    seconds: (ExportSettings) -> Int? = { null },
) = ClipraTheme(porcelain = true) {
    val pick = rememberExportPick(project, settings, support)
    val options: @Composable ColumnScope.(Boolean) -> Unit = { beside ->
        ExportChoices(project, settings, support, pick, seconds, onChange, beside)
        if (pick.own) ExportOptions(project, settings, support, onChange)
    }
    if (LocalWindowLayout.current == WindowLayout.Tablet) {
        TabletExport(
            project,
            settings,
            pick,
            { options(false) },
            onChange,
            onExport,
            onBack,
            preview,
            modifier,
        )
        return@ClipraTheme
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ClipraTheme.colors.background)
            .safeDrawingPadding()
            .testTag("screen:Export"),
    ) {
        ScreenHeader(title = stringResource(R.string.export_title_export), onNavigate = onBack)
        BoxWithConstraints(Modifier.weight(1f)) {
            // On its side the phone has no height for the picture over the choices.
            val beside = maxWidth >= 600.dp && maxHeight < 420.dp
            val room = maxHeight
            // The choices and the button come first; the picture takes what they leave.
            val left = room - 200.dp - 150.dp * LocalDensity.current.fontScale
            val cover = minOf(left, room * if (pick.own) 0.22f else 0.45f)
            Row {
                if (beside) {
                    Box(
                        modifier = Modifier.weight(0.6f).fillMaxHeight().padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Cover(project, preview.cover, room) }
                }
                Column(Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!beside && cover >= 72.dp) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Cover(project, preview.cover, cover)
                            }
                        }
                        options(beside)
                        if (pick.own) AlsoSave(project, settings, onChange)
                    }
                    Estimate(project, settings, onExport, detail = pick.own)
                }
            }
        }
    }
}

/** The project's picture at the playhead, whole, no higher than [height]. */
@Composable
private fun Cover(project: Project, cover: Bitmap?, height: Dp) {
    val size = project.format.outputSize
    Box(
        modifier = Modifier
            .heightIn(max = height)
            .aspectRatio(size.width.toFloat() / size.height)
            .clip(ClipraTheme.shapes.card)
            .background(ClipraTheme.colors.surfaceRaised)
            .testTag("export-cover"),
    ) {
        cover?.let {
            Image(
                bitmap = remember(it) { it.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Resolution, frame rate, codec, quality (or a custom bitrate) and captions; phone and tablet
 * show them alike.
 */
@Composable
internal fun ExportOptions(
    project: Project,
    settings: ExportSettings,
    support: EncoderSupport,
    onChange: (ExportSettings) -> Unit,
) {
    Section(stringResource(R.string.export_resolution)) {
        SegmentedControl(
            segments = Resolution.entries.map { resolution ->
                val size = settings.copy(resolution = resolution).outputSize(project)
                Segment(
                    label = resolution.exportLabel(),
                    detail = "${size.width}×${size.height}",
                    enabled = resolution in support.resolutions,
                )
            },
            selectedIndex = settings.resolution.ordinal,
            onSelect = { onChange(settings.copy(resolution = Resolution.entries[it])) },
            modifier = Modifier.fillMaxWidth().testTag("resolution"),
        )
    }
    Section(stringResource(R.string.export_frame_rate)) {
        SegmentedControl(
            segments = FrameRate.entries.map { Segment(it.fps.toString()) },
            selectedIndex = settings.frameRate.ordinal,
            onSelect = { onChange(settings.copy(frameRate = FrameRate.entries[it])) },
            monospace = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Section(stringResource(R.string.export_codec)) {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VideoCodec.entries.forEach { codec ->
                val available = codec in support.codecs
                val note = codec.noteRes(available)
                ChoiceCard(
                    title = codec.label(),
                    subtitle = stringResource(note),
                    selected = codec == settings.codec,
                    enabled = available,
                    onClick = { onChange(settings.copy(codec = codec)) },
                    compact = true,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("codec:${codec.name}"),
                )
            }
        }
    }
    Section(stringResource(R.string.export_quality)) {
        // A custom bitrate (#333) selects no preset; the one under it comes back with it off.
        SegmentedControl(
            segments = ExportQuality.entries.map { Segment(stringResource(it.labelRes())) },
            selectedIndex = if (settings.customMbps != null) -1 else settings.quality.ordinal,
            onSelect = {
                onChange(settings.copy(quality = ExportQuality.entries[it], customMbps = null))
            },
            modifier = Modifier.fillMaxWidth(),
        )
        CustomBitrate(settings, onChange)
    }
    Section(stringResource(R.string.export_captions)) {
        SegmentedControl(
            segments = CaptionMode.entries.map { Segment(stringResource(it.labelRes())) },
            selectedIndex = settings.captions.ordinal,
            onSelect = { onChange(settings.copy(captions = CaptionMode.entries[it])) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Also save (#59): the files that go next to the video, as check chips. Captions are offered when
 * the project has some, and are on and fixed while they are a separate file anyway; the sound
 * when something plays some.
 */
@Composable
internal fun AlsoSave(
    project: Project,
    settings: ExportSettings,
    onChange: (ExportSettings) -> Unit,
) {
    val hasCaptions = remember(project) { Srt.cues(project).isNotEmpty() }
    Section(stringResource(R.string.export_also_save)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ALSO_SAVE.forEach { extra ->
                if (extra == ExportExtra.Captions && !hasCaptions) return@forEach
                if (extra == ExportExtra.Audio && !project.hasSound) return@forEach
                val fixed = extra == ExportExtra.Captions && settings.captions == CaptionMode.Srt
                val checked = fixed || extra in settings.extras
                ClipraChip(
                    label = stringResource(extra.labelRes()),
                    selected = checked,
                    onClick = {
                        val extras = if (checked) {
                            settings.extras - extra
                        } else {
                            settings.extras +
                                extra
                        }
                        onChange(settings.copy(extras = extras))
                    },
                    enabled = !fixed,
                    role = Role.Checkbox,
                    leading = { CheckMark(checked, enabled = !fixed) },
                    modifier = Modifier.testTag("extra:${extra.name}"),
                )
            }
        }
    }
}

/** The square check box of an Also save chip. */
@Composable
private fun CheckMark(checked: Boolean, enabled: Boolean) {
    val colors = ClipraTheme.colors
    val shape = RoundedCornerShape(5.dp)
    val on = if (enabled) colors.chosen else colors.textDisabled
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(shape)
            .background(if (checked) on else Color.Transparent)
            .border(ClipraDimens.BorderWidth, if (checked) on else colors.textDisabled, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            ClipraIcon(
                icon = ClipraIcons.Check,
                contentDescription = null,
                tint = colors.onAccent,
                size = 14.dp,
            )
        }
    }
}

/** The phone board's two first (Cover, Project), then the tablet board's others. */
private val ALSO_SAVE =
    listOf(ExportExtra.Cover, ExportExtra.Project, ExportExtra.Captions, ExportExtra.Audio)

private fun ExportExtra.labelRes(): Int = when (this) {
    ExportExtra.Captions -> R.string.export_extra_captions
    ExportExtra.Audio -> R.string.export_extra_audio
    ExportExtra.Cover -> R.string.export_extra_cover
    ExportExtra.Project -> R.string.export_extra_project
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = ClipraTheme.typography.sectionLabel,
            color = ClipraTheme.colors.textSecondary,
        )
        content()
    }
}

/** The way out: save, and with [detail] the size and data rate of the settings above it. */
@Composable
internal fun Estimate(
    project: Project,
    settings: ExportSettings,
    onExport: () -> Unit,
    detail: Boolean,
) {
    val colors = ClipraTheme.colors
    val type = ClipraTheme.typography
    Column {
        if (detail) HorizontalDivider(thickness = 1.dp, color = colors.borderSubtle)
        Column(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // One line; with large fonts (#75) the rate moves under the size instead of
            // squeezing it.
            if (detail) {
                FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.export_estimate),
                        style = type.body,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    Text(
                        text = stringResource(
                            R.string.export_megabytes,
                            formatEstimate(settings.estimatedMegabytes(project.durationUs)),
                        ),
                        style = type.metaStrong.copy(fontSize = type.screenTitle.fontSize),
                        color = colors.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(end = 8.dp).testTag("estimate"),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = stringResource(
                            R.string.export_rate,
                            "%.1f".format(settings.videoMbps),
                            settings.codec.label(),
                        ),
                        style = type.meta.copy(fontSize = type.chip.fontSize),
                        color = colors.textSecondary,
                    )
                }
            }
            PrimaryButton(
                text = stringResource(R.string.export_to_gallery),
                onClick = onExport,
                enabled = project.durationUs > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("export-to-gallery"),
            )
        }
    }
}

internal fun Resolution.exportLabel(): String = when (this) {
    Resolution.HD -> "720p"
    Resolution.FHD -> "1080p"
    Resolution.QHD -> "2K"
    Resolution.UHD -> "4K"
}

private fun VideoCodec.label(): String = when (this) {
    VideoCodec.H264 -> "H.264"
    VideoCodec.HEVC -> "HEVC"
    VideoCodec.AV1 -> "AV1"
}

/** What the codec is good for, or that the phone has no encoder for it. */
private fun VideoCodec.noteRes(available: Boolean): Int = when {
    !available -> R.string.export_codec_unavailable
    this == VideoCodec.H264 -> R.string.export_codec_h264
    this == VideoCodec.HEVC -> R.string.export_codec_hevc
    else -> R.string.export_codec_av1
}

private fun ExportQuality.labelRes(): Int = when (this) {
    ExportQuality.Smaller -> R.string.export_quality_smaller
    ExportQuality.Recommended -> R.string.export_quality_recommended
    ExportQuality.High -> R.string.export_quality_high
}

private fun CaptionMode.labelRes(): Int = when (this) {
    CaptionMode.BurnIn -> R.string.export_captions_burn
    CaptionMode.Srt -> R.string.export_captions_srt
    CaptionMode.Off -> R.string.export_captions_off
}

/** "0:42". */
internal fun formatDuration(us: Long): String {
    val seconds = us / 1_000_000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
