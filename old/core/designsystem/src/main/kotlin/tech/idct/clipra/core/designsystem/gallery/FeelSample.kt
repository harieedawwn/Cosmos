package tech.idct.clipra.core.designsystem.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.TextAction
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.feel.PadFeel
import tech.idct.clipra.core.designsystem.pad.PadAxis
import tech.idct.clipra.core.designsystem.pad.PrecisionPad
import tech.idct.clipra.core.designsystem.pad.PrecisionPad2
import tech.idct.clipra.core.designsystem.theme.ClipraDimens
import kotlin.math.roundToInt

/** Tuning the precision pad by hand: its numbers on sliders, over the two pads that use them. */
@Composable
internal fun FeelSample() {
    var volume by remember { mutableFloatStateOf(100f) }
    var place by remember { mutableStateOf(Offset(50f, 50f)) }
    Column(
        modifier = Modifier.padding(ClipraDimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PrecisionPad(
            label = "Volume",
            value = volume,
            axis = PadAxis(0f..200f, 100f, snaps = listOf(0f, 100f, 200f)),
            text = { "${it.roundToInt()} %" },
            onCommit = { volume = it },
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
        )
        PrecisionPad2(
            label = "Position",
            value = place,
            x = PadAxis(0f..100f, 50f, snaps = listOf(50f)),
            y = PadAxis(0f..100f, 50f, snaps = listOf(50f)),
            text = { "${it.x.roundToInt()}, ${it.y.roundToInt()}" },
            onCommit = { place = it },
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
        )
        val feel = Feel.pad
        Tuning("slowGain", feel.slowGain, 0.02f..1f) { copy(slowGain = it) }
        Tuning("midGain", feel.midGain, 0.2f..3f) { copy(midGain = it) }
        Tuning("fastGain", feel.fastGain, 0.5f..8f) { copy(fastGain = it) }
        Tuning("slowSpeed", feel.slowSpeed, 5f..200f) { copy(slowSpeed = it) }
        Tuning("midSpeed", feel.midSpeed, 200f..900f) { copy(midSpeed = it) }
        Tuning("fastSpeed", feel.fastSpeed, 900f..3000f) { copy(fastSpeed = it) }
        Tuning("smoothingMs", feel.smoothingMs, 1f..200f) { copy(smoothingMs = it) }
        Tuning("snapReleaseDp", feel.snapReleaseDp, 0f..24f) { copy(snapReleaseDp = it) }
        TextAction(text = "Reset", onClick = { Feel.pad = PadFeel() })
    }
}

@Composable
private fun Tuning(
    name: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    set: PadFeel.(Float) -> PadFeel,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, style = ClipraTheme.typography.label)
            Text("%.2f".format(value), style = ClipraTheme.typography.meta)
        }
        Slider(value = value, onValueChange = { Feel.pad = Feel.pad.set(it) }, valueRange = range)
    }
}
