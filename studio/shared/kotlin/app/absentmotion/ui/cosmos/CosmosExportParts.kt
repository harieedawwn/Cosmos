package app.absentmotion.ui.cosmos

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import app.absentmotion.R
import app.absentmotion.export.ExportKind
import app.absentmotion.export.ExportSettings
import app.absentmotion.export.ExportSizes
import app.absentmotion.export.ExportTimes
import app.absentmotion.export.estimateBytes
import app.absentmotion.export.exportMs
import app.absentmotion.export.exportSize
import app.absentmotion.export.formatBytes
import app.absentmotion.export.timeLabel
import app.absentmotion.i18n.text
import app.absentmotion.model.Scene
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosType

internal val CosmosExportSizes = listOf(720 to "720p", 1080 to "1080p", 1440 to "1440p", 2160 to "4K")
internal val CosmosExportFps = listOf(24, 30, 50, 60)
internal val CosmosExportQualities = listOf(
    0.3f to R.string.cosmos_quality_low,
    0.5f to R.string.cosmos_quality_medium,
    0.85f to R.string.cosmos_quality_high,
)

internal sealed interface CosmosExportUiState {
    data class Idle(
        val selectedShortSide: Int,
        val fps: Int,
        val quality: Float,
        val customOpen: Boolean,
        val row1080Subtitle: String,
        val row4kSubtitle: String,
        val customSubtitle: String,
    ) : CosmosExportUiState

    data class Running(
        val progress: Float,
        val secondsLeft: Int?,
    ) : CosmosExportUiState

    data class Done(
        val where: String,
        val canView: Boolean,
        val canSend: Boolean,
    ) : CosmosExportUiState
}

/** Calculates estimated video bytes from SizeEstimate/estimateBytes, optionally scaled by learned ExportSizes ratio. */
internal fun cosmosEstimateBytes(
    scene: Scene,
    settings: ExportSettings,
    hasAudio: Boolean,
    bitrates: IntRange? = null,
    sizeRatio: Double = 1.0,
): Long {
    val raw = estimateBytes(ExportKind.Video, scene, settings, hasAudio, bitrates)
    return (raw * sizeRatio).toLong().coerceAtLeast(0L)
}

internal fun cosmosFormatBytes(bytes: Long): String = formatBytes(bytes)

internal fun cosmosEstimatePreset(
    scene: Scene,
    base: ExportSettings,
    shortSide: Int,
    hasAudio: Boolean,
    sizes: ExportSizes?,
    times: ExportTimes?,
    bitratesFor: ((Int, Int) -> IntRange?)? = null,
): Pair<Long, Long> {
    val preset = base.copy(shortSide = shortSide)
    val (w, h) = exportSize(scene, shortSide, even = true)
    val key = ExportSizes.key(ExportKind.Video, preset, sampled = false)
    val ratio = if (sizes != null && key != null) sizes.ratio(key) else 1.0
    val bytes = cosmosEstimateBytes(scene, preset, hasAudio, bitratesFor?.invoke(w, h), ratio)
    val timeMs = times?.let { it.estimateMs(preset, scene) ?: it.roughMs(preset, scene) }
        ?: ((scene.exportMs.toLong() * w * h / (1080L * 1920L)).coerceAtLeast(3_000L))
    return bytes to timeMs
}

@Composable
internal fun cosmosSizeTimeLine(bytes: Long, timeMs: Long): String =
    stringResource(R.string.cosmos_size_time, cosmosFormatBytes(bytes), timeLabel(timeMs).text())

@Composable
internal fun cosmosRemainingText(secondsLeft: Int?): String {
    if (secondsLeft == null || secondsLeft < 0) return stringResource(R.string.cosmos_saving)
    val span = if (secondsLeft < 60) {
        stringResource(R.string.cosmos_seconds_left, secondsLeft.coerceAtLeast(1))
    } else {
        stringResource(R.string.cosmos_minutes_left, secondsLeft / 60, secondsLeft % 60)
    }
    return stringResource(R.string.cosmos_saving_left, span)
}

@Composable
internal fun ExportPresetRow(
    label: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val light = Am.CosmosLight
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(remember { MutableInteractionSource() }, null, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = if (selected) light.ink else light.soft, style = CosmosType.Row)
            Text(subtitle, color = light.soft, style = CosmosType.DetailNum)
        }
        if (selected) CosmosCheckIcon(light.link)
    }
}

@Composable
internal fun ExportCustomControls(
    shortSide: Int,
    fps: Int,
    quality: Float,
    onShortSide: (Int) -> Unit,
    onFps: (Int) -> Unit,
    onQuality: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OptionLine(
            label = stringResource(R.string.cosmos_resolution),
            choices = CosmosExportSizes.map { (side, text) -> text to (side == shortSide) },
            onPick = { idx -> onShortSide(CosmosExportSizes[idx].first) },
        )
        OptionLine(
            label = stringResource(R.string.cosmos_frame_rate),
            choices = CosmosExportFps.map { rate -> "$rate" to (rate == fps) },
            onPick = { idx -> onFps(CosmosExportFps[idx]) },
        )
        val qIdx = CosmosExportQualities.minByOrNull { kotlin.math.abs(it.first - quality) }
            ?.let { CosmosExportQualities.indexOf(it) } ?: 1
        OptionLine(
            label = stringResource(R.string.cosmos_quality),
            choices = CosmosExportQualities.mapIndexed { idx, (_, res) -> stringResource(res) to (idx == qIdx) },
            onPick = { idx -> onQuality(CosmosExportQualities[idx].first) },
        )
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun OptionLine(
    label: String,
    choices: List<Pair<String, Boolean>>,
    onPick: (Int) -> Unit,
) {
    val light = Am.CosmosLight
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(104.dp), color = light.soft, style = CosmosType.DetailMedium)
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            choices.forEachIndexed { idx, (text, active) ->
                Box(
                    Modifier
                        .heightIn(min = 44.dp)
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.RadioButton) { onPick(idx) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text,
                        color = if (active) light.ink else light.soft,
                        style = CosmosType.Tab.copy(
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }
    }
}

/** Thin progress bar: 3dp high, flat line track, single link accent fill. */
@Composable
internal fun CosmosProgressLine(progress: Float, modifier: Modifier = Modifier) {
    val light = Am.CosmosLight
    val clamped = progress.coerceIn(0f, 1f)
    Canvas(modifier.fillMaxWidth().height(3.dp)) {
        val r = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(light.line, Offset.Zero, Size(size.width, size.height), r)
        if (clamped > 0f) {
            drawRoundRect(light.link, Offset.Zero, Size(size.width * clamped, size.height), r)
        }
    }
}

internal fun previewFrameSizeDp(width: Int, height: Int): Pair<Float, Float> {
    if (width <= 0 || height <= 0) return 152f to 270f
    val maxW = 220f
    val maxH = 270f
    val ratio = width.toFloat() / height.toFloat()
    return if (maxH * ratio <= maxW) {
        (maxH * ratio).coerceAtLeast(100f) to maxH
    } else {
        maxW to (maxW / ratio).coerceAtLeast(100f)
    }
}

internal fun openExportedMedia(context: Context, uri: android.net.Uri, mime: String) {
    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
        .setDataAndType(uri, mime)
        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { context.startActivity(android.content.Intent.createChooser(intent, null)) }
}

internal class ExportPreviewHolder(val bitmap: ImageBitmap?)
