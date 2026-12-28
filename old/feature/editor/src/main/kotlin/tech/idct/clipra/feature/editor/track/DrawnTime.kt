package tech.idct.clipra.feature.editor.track

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.feature.editor.TimeAndTotal
import kotlin.math.ceil

/**
 * The playhead's time and the project's length, as `TimeAndTotal` lays them out. The time is drawn
 * from digits measured beforehand: it reads the playhead only while drawing, so it composes nothing
 * and lays nothing out, however fast that moves. A screen reader hears it once it stands still.
 */
@Composable
internal fun DrawnTimeAndTotal(playheadUs: () -> Long, durationUs: Long, modifier: Modifier) {
    val strong = ClipraTheme.typography.button.fontWeight
    val total = "/ " + clockTime(durationUs)
    // The playhead never passes the end, so the longest time is the room it needs.
    TimeAndTotal(clockTenths(durationUs), total, modifier, strong) { style ->
        DrawnTime(playheadUs, clockTenths(durationUs).length, style)
    }
}

@Composable
private fun DrawnTime(playheadUs: () -> Long, length: Int, style: TextStyle) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val point = remember { clockTenths(0).let { it[it.length - 2] } }
    val digits = remember(measurer, style, point) { Digits(measurer, style, point) }
    // Read without being watched, or the first move would compose this once more.
    var stillUs by remember(playheadUs) {
        mutableLongStateOf(Snapshot.withoutReadObservation { playheadUs() })
    }
    LaunchedEffect(playheadUs) {
        snapshotFlow(playheadUs).collectLatest {
            delay(STILL_MS)
            stillUs = it
        }
    }
    val density = LocalDensity.current
    val size = with(density) { digits.width(length).toDp() to digits.height.toDp() }
    Spacer(
        Modifier
            .size(size.first, size.second)
            .drawBehind { with(digits) { draw(playheadUs()) } }
            .semantics { text = AnnotatedString(clockTenths(stillUs)) }
            .testTag("timecode"),
    )
}

/** The signs of a time, measured once. The digits are all as wide as each other. */
private class Digits(measurer: TextMeasurer, style: TextStyle, point: Char) {
    private val signs = Array(12) {
        val sign = when (it) {
            COLON -> ":"
            POINT -> point.toString()
            else -> it.toString()
        }
        measurer.measure(sign, style, softWrap = false, maxLines = 1)
    }
    private val widths = FloatArray(signs.size) { signs[it].getLineRight(0) }
    val height: Int = signs.maxOf { it.size.height }

    /** The room for a time of [length] signs, two of which are not digits. */
    fun width(length: Int): Int =
        ceil((length - 2) * widths.take(10).max() + widths[COLON] + widths[POINT]).toInt()

    /** As [clockTenths] writes it, without making a text. */
    fun DrawScope.draw(us: Long) {
        val tenths = us / 100_000
        val seconds = tenths / 10
        val minutes = seconds / 60
        var x = 0f
        var unit = 1L
        while (unit * 10 <= minutes) unit *= 10
        while (unit > 0) {
            x = sign((minutes / unit % 10).toInt(), x)
            unit /= 10
        }
        x = sign(COLON, x)
        x = sign((seconds % 60 / 10).toInt(), x)
        x = sign((seconds % 10).toInt(), x)
        x = sign(POINT, x)
        sign((tenths % 10).toInt(), x)
    }

    private fun DrawScope.sign(index: Int, x: Float): Float {
        val sign: TextLayoutResult = signs[index]
        drawText(sign, topLeft = Offset(x, 0f))
        return x + widths[index]
    }

    private companion object {
        const val COLON = 10
        const val POINT = 11
    }
}

/** A playhead still for this long is told to a screen reader. */
private const val STILL_MS = 300L
