package tech.idct.clipra.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.engine.preview.PreviewMeter
import tech.idct.clipra.core.engine.preview.PreviewPlayer
import tech.idct.clipra.core.engine.preview.PreviewWatch

/** What the two lines over the preview say. */
internal data class Measures(
    val reading: PreviewWatch.Reading,
    val openedLate: Int,
    val proxiesReady: Int,
    val proxiesNeeded: Int,
)

/** [player]'s numbers, read again now and then: a screenshot of them is a measurement. */
@Composable
internal fun PreviewMeasures(player: PreviewPlayer, modifier: Modifier = Modifier) {
    val measures by produceState<Measures?>(null, player) {
        // Only what this preview opened late, not one before it.
        val before = PreviewMeter.counts().late
        while (true) {
            val (ready, needed) = withContext(Dispatchers.IO) { player.proxies() }
            val late = PreviewMeter.counts().late - before
            value = Measures(player.watch.reading(), late, ready, needed)
            delay(READ_MS)
        }
    }
    measures?.let { MeasureLines(it, modifier) }
}

@Composable
internal fun MeasureLines(measures: Measures, modifier: Modifier = Modifier) {
    val colors = ClipraTheme.colors
    val style = ClipraTheme.typography.caption
    val reading = measures.reading
    Column(
        modifier
            .background(colors.background.copy(alpha = 0.7f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag("preview-measures"),
    ) {
        Text(
            stringResource(
                R.string.editor_measures_speed,
                reading.fps.orDash(),
                reading.editMs.orDash(),
                reading.cutMs.orDash(),
            ),
            style = style,
            color = colors.textPrimary,
        )
        Text(
            stringResource(
                R.string.editor_measures_decoders,
                measures.openedLate,
                measures.proxiesReady,
                measures.proxiesNeeded,
            ),
            style = style,
            color = colors.textPrimary,
        )
    }
}

private fun Number?.orDash() = this?.toString() ?: "–"

private const val READ_MS = 500L
