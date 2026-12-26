package tech.idct.clipra.feature.editor.panel

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.IconAction
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.pad.PadAxis
import tech.idct.clipra.core.designsystem.pad.PrecisionPad
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ShapeKind
import tech.idct.clipra.core.model.ShapeSpec
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.tools.fadeEnd

private val ShapeKind.look: Pair<Int, Int>
    get() = when (this) {
        ShapeKind.Rectangle -> R.string.editor_shape_rectangle to ClipraIcons.ShapeRectangle
        ShapeKind.Rounded -> R.string.editor_shape_rounded to ClipraIcons.ShapeRounded
        ShapeKind.Oval -> R.string.editor_shape_oval to ClipraIcons.ShapeOval
        ShapeKind.Line -> R.string.editor_shape_line to ClipraIcons.ShapeLine
    }

/** One thing a shape can be given: a length on the pad, in percent, or a colour. */
private sealed class ShapeValue(
    val id: String,
    @param:StringRes val label: Int,
    val shown: (ShapeSpec) -> Boolean,
) {
    class Amount(
        id: String,
        label: Int,
        val axis: PadAxis,
        shown: (ShapeSpec) -> Boolean = { true },
        val get: (ShapeSpec) -> Float,
        val set: ShapeSpec.(Float) -> ShapeSpec,
    ) : ShapeValue(id, label, shown)

    class Paint(
        id: String,
        label: Int,
        shown: (ShapeSpec) -> Boolean = { true },
        val get: (ShapeSpec) -> Long?,
        val set: ShapeSpec.(Long?) -> ShapeSpec,
    ) : ShapeValue(id, label, shown)
}

private val solid = { spec: ShapeSpec -> spec.kind != ShapeKind.Line }
private val LENGTH = PadAxis(1f..200f, 50f, unit = 0.5f, snaps = listOf(50f, 100f), step = 0.1f)
private val ShapeValues: List<ShapeValue> = listOf(
    ShapeValue.Paint("fill", R.string.editor_shape_fill, solid, { it.fill }) { copy(fill = it) },
    ShapeValue.Amount("width", R.string.editor_shape_width, LENGTH, solid, { it.width }) {
        copy(width = it)
    },
    ShapeValue.Amount(
        "length",
        R.string.editor_shape_length,
        LENGTH,
        { !solid(it) },
        { it.width },
    ) { copy(width = it) },
    ShapeValue.Amount("height", R.string.editor_shape_height, LENGTH, solid, { it.height }) {
        copy(height = it)
    },
    ShapeValue.Amount(
        "corner",
        R.string.editor_shape_corner,
        PadAxis(0f..100f, 30f, unit = 0.5f),
        { it.kind == ShapeKind.Rounded },
        { it.corner },
    ) { copy(corner = it) },
    ShapeValue.Paint("stroke", R.string.editor_shape_stroke, get = { it.stroke }) {
        copy(stroke = it)
    },
    ShapeValue.Amount(
        "stroke-width",
        R.string.editor_shape_stroke_width,
        PadAxis(0.2f..20f, 2f, unit = 0.05f, step = 0.1f),
        { it.stroke != null },
        { it.strokeWidth },
    ) { copy(strokeWidth = it) },
)

/** The shape's kind, its size, and its fill and outline. */
@Composable
internal fun ShapePanel(clip: Clip, actions: PanelActions, modifier: Modifier) {
    val spec = clip.shape ?: return
    val set = { next: ShapeSpec -> if (next != spec) actions.onShape(clip.id, next) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShapeKind.entries.forEach { kind ->
            val (label, icon) = kind.look
            PanelButton(
                icon,
                stringResource(label),
                { set(spec.turnedInto(kind)) },
                Modifier.testTag("shape:${kind.name}"),
                on = kind == spec.kind,
            )
        }
        Spacer(Modifier.weight(1f))
        IconAction(
            icon = ClipraIcons.Check,
            contentDescription = stringResource(R.string.editor_layers_done),
            onClick = actions.onClose,
            modifier = Modifier.testTag("panel-done"),
        )
    }
    var open by rememberSaveable { mutableStateOf("fill") }
    val values = ShapeValues.filter { it.shown(spec) }
    val value = values.firstOrNull { it.id == open } ?: values.first()
    PanelTabs(
        values.map { PanelTab(it.id, stringResource(it.label), it === value) { open = it.id } },
        onClose = null,
        Modifier.padding(top = 4.dp),
    )
    val body = modifier
        .fillMaxWidth()
        .padding(top = 8.dp)
    when (value) {
        is ShapeValue.Amount -> PrecisionPad(
            label = stringResource(value.label),
            value = value.get(spec) * 100,
            axis = value.axis,
            text = { if (value.axis.step < 1) "${tenths(it)} %" else "${it.roundToInt()} %" },
            onCommit = { set(value.set(spec, it / 100)) },
            modifier = body,
        )

        is ShapeValue.Paint -> {
            // A shape has to show something: the last of its two colours can't be taken away.
            val other = if (value.id == "fill") spec.stroke else spec.fill
            Swatches(value.get(spec), none = other != null, body) { set(value.set(spec, it)) }
        }
    }
}

/** [this] as another kind; a line needs an outline, everything else gets its fill back. */
internal fun ShapeSpec.turnedInto(next: ShapeKind): ShapeSpec = when {
    next == kind -> this

    next == ShapeKind.Line ->
        copy(kind = next, stroke = stroke ?: fill ?: ShapeSpec.new(next).stroke)

    kind == ShapeKind.Line -> ShapeSpec.new(next).copy(fill = stroke, width = width)

    else -> copy(kind = next)
}

/** The colours to choose from, and none. */
@Composable
private fun Swatches(chosen: Long?, none: Boolean, modifier: Modifier, onPick: (Long?) -> Unit) {
    val scroll = rememberScrollState()
    Box(modifier) {
        Row(
            modifier = Modifier
                .fadeEnd(scroll)
                .horizontalScroll(scroll)
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (none) {
                Swatch(null, chosen == null, ClipraIcons.MaskNone) { onPick(null) }
            }
            ShapeColors.forEach { color -> Swatch(color, chosen == color) { onPick(color) } }
        }
    }
}

@Composable
private fun Swatch(
    color: Long?,
    chosen: Boolean,
    @DrawableRes icon: Int? = null,
    onClick: () -> Unit,
) {
    val colors = ClipraTheme.colors
    val name = if (color == null) {
        stringResource(R.string.editor_shape_none)
    } else {
        stringResource(R.string.editor_shape_color, "#%06X".format(color and 0xFFFFFF))
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .selectable(chosen, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .testTag("color:${color ?: "none"}")
            .border(2.dp, if (chosen) colors.accent else Color.Transparent, CircleShape)
            .padding(5.dp)
            .clip(CircleShape)
            .background(color?.let { Color(it) } ?: colors.trayControl)
            .border(1.dp, colors.textPrimary.copy(alpha = 0.18f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        icon?.let { ClipraIcon(it, contentDescription = null, tint = colors.textPrimary) }
    }
}

/** What a shape can be painted with: paper and ink, then round the colour wheel. */
private val ShapeColors = listOf(
    0xFFF4F3EF, 0xFF131214, 0xFF8A8588, 0xFFE5482E, 0xFFFF8A2B, 0xFFFFD23F, 0xFF7BC74D,
    0xFF17795A, 0xFF5FD0C2, 0xFF4AA8FF, 0xFF2F4FE0, 0xFF7F8BFF, 0xFFA45CE8, 0xFFF06BB2,
)
