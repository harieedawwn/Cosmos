package tech.idct.clipra.feature.text

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ChipStyle
import tech.idct.clipra.core.designsystem.component.ClipraChip
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.HeaderNavigation
import tech.idct.clipra.core.designsystem.component.LabelledSlider
import tech.idct.clipra.core.designsystem.component.PrimaryButton
import tech.idct.clipra.core.designsystem.component.ScreenHeader
import tech.idct.clipra.core.designsystem.component.Segment
import tech.idct.clipra.core.designsystem.component.SegmentedControl
import tech.idct.clipra.core.designsystem.component.SegmentedStyle
import tech.idct.clipra.core.designsystem.component.ToolScaffold
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.engine.render.TextRenderer
import tech.idct.clipra.core.model.Animation
import tech.idct.clipra.core.model.Animations
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.TextAlign
import tech.idct.clipra.core.model.TextSpec
import java.util.Locale
import tech.idct.clipra.core.fonts.R as FontsR

/** What the Text screen can do. */
class TextActions(
    val onBack: () -> Unit,
    val onDraft: (String) -> Unit,
    val onSpec: (TextSpec) -> Unit,
    /** The text's animation in and out (#33). */
    val onAnimation: (Animation) -> Unit = {},
)

/**
 * The Text board (#31): the clip in the preview with the title-safe guide, its words edited
 * inline, the font and alignment, the card colour (none for text over video), the text colour,
 * the size and the weight. [draft] is the text being typed, committed a moment after typing
 * stops.
 */
@Composable
fun TextScreen(
    state: TextUiState,
    draft: String,
    actions: TextActions,
    preview: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClipraTheme.colors
    val project = state.project ?: return
    val clip = state.clip ?: return
    val spec = clip.text ?: return
    val (layer, _) = project.findClip(clip.id) ?: return
    val output = project.format.outputSize
    val card = clip.type == ClipType.TextCard
    val title = stringResource(if (card) R.string.text_card else R.string.text_overlay)
    ToolScaffold(
        header = {
            ScreenHeader(
                title = title,
                subtitle = stringResource(
                    R.string.text_subtitle,
                    project.layers.indexOf(layer) + 1,
                    timecode(clip.startUs),
                    timecode(clip.endUs),
                ),
                navigation = HeaderNavigation.Back,
                onNavigate = actions.onBack,
                actions = {
                    PrimaryButton(
                        text = stringResource(R.string.text_done),
                        onClick = actions.onBack,
                        compact = true,
                        modifier = Modifier.testTag("text-done"),
                    )
                },
            )
        },
        preview = {
            val ratio = project.format.ratio
            Box(
                modifier = Modifier
                    .aspectRatio(
                        ratio.width.toFloat() / ratio.height,
                        matchHeightConstraintsFirst = true,
                    )
                    .border(1.dp, colors.border)
                    .testTag("preview"),
            ) {
                preview()
                SafeArea()
            }
        },
        controls = { fill ->
            Column(
                modifier = fill
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TextWords(spec, draft, actions)
                TextColorPickers(spec, actions)
                EffectGrid(spec, onEffect = { actions.onSpec(spec.copy(effect = it)) })
                TextAnimations(clip.animation ?: Animation(), clip.durationUs, actions)
                TextSizeAndWeight(spec, output.height, actions)
            }
        },
        previewHeight = 280.dp,
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .testTag("screen:Text"),
    )
}

/** The title-safe area: text stays inside this guide. */
@Composable
private fun SafeArea() {
    val color = ClipraTheme.colors.textTertiary
    Canvas(modifier = Modifier.fillMaxSize().testTag("safe-area")) {
        val inset = (1 - TextRenderer.SAFE_WIDTH) / 2
        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
        drawRect(
            color = color,
            topLeft = Offset(size.width * inset, size.height * inset),
            size = androidx.compose.ui.geometry.Size(
                size.width * (1 - 2 * inset),
                size.height * (1 - 2 * inset),
            ),
            style = Stroke(width = 1.dp.toPx(), pathEffect = dash),
        )
    }
}

@Composable
private fun TextField(text: String, onText: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = ClipraTheme.colors
    val type = ClipraTheme.typography
    val label = stringResource(R.string.text_label)
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(ClipraTheme.shapes.button)
            .background(colors.surface)
            .border(1.5.dp, colors.border, ClipraTheme.shapes.button)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text = label, style = type.caption, color = colors.textSecondary)
        BasicTextField(
            value = text,
            onValueChange = onText,
            singleLine = false,
            maxLines = 3,
            textStyle = type.body.copy(color = colors.textPrimary),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = label }
                .testTag("text-input"),
        )
    }
}

/** "Aa" in the clip's font; opens the fonts. */
@Composable
private fun FontButton(spec: TextSpec, onFont: (String) -> Unit) {
    val colors = ClipraTheme.colors
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { open = true },
            modifier = Modifier
                .size(48.dp)
                .border(1.5.dp, colors.border, ClipraTheme.shapes.button)
                .semantics { contentDescription = spec.font }
                .testTag("text-font"),
            shape = ClipraTheme.shapes.button,
            color = colors.surface,
            contentColor = colors.textPrimary,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "Aa",
                    style = ClipraTheme.typography.sectionTitle.copy(
                        fontFamily = family(spec.font, 800),
                    ),
                )
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            TextRenderer.families.forEach { name ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = name,
                            style = ClipraTheme.typography.body.copy(
                                fontFamily = family(name, 600),
                            ),
                        )
                    },
                    onClick = {
                        open = false
                        onFont(name)
                    },
                )
            }
        }
    }
}

/** The bundled font [name] at [weight], for showing it in the menu. */
@Composable
private fun family(name: String, weight: Int): FontFamily {
    val resource = when (name) {
        TextRenderer.BRICOLAGE -> FontsR.font.bricolage_grotesque
        TextRenderer.GEIST_MONO -> FontsR.font.geist_mono
        else -> FontsR.font.geist
    }
    return FontFamily(
        Font(
            resource,
            FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
        ),
    )
}

/** Cycles start, centre and end. */
@Composable
private fun AlignButton(align: TextAlign, onAlign: (TextAlign) -> Unit) {
    val colors = ClipraTheme.colors
    val (icon, label) = when (align) {
        TextAlign.Start -> ClipraIcons.AlignLeft to R.string.text_align_start
        TextAlign.Center -> ClipraIcons.AlignCenter to R.string.text_align_center
        TextAlign.End -> ClipraIcons.AlignRight to R.string.text_align_end
    }
    Surface(
        onClick = { onAlign(TextAlign.entries[(align.ordinal + 1) % TextAlign.entries.size]) },
        modifier = Modifier
            .size(48.dp)
            .border(1.5.dp, colors.border, ClipraTheme.shapes.button)
            .testTag("text-align"),
        shape = ClipraTheme.shapes.button,
        color = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Box(contentAlignment = Alignment.Center) {
            ClipraIcon(icon = icon, contentDescription = stringResource(label))
        }
    }
}

/** The words, with the font and the alignment beside them. */
@Composable
internal fun TextWords(spec: TextSpec, draft: String, actions: TextActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextField(draft, actions.onDraft, Modifier.weight(1f))
        FontButton(spec, onFont = { actions.onSpec(spec.copy(font = it)) })
        AlignButton(spec.align, onAlign = { actions.onSpec(spec.copy(align = it)) })
    }
}

/** Animation in and out (#33), each with its Length while picked (#332). */
@Composable
internal fun TextAnimations(animation: Animation, durationUs: Long, actions: TextActions) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimationRow(
            title = stringResource(R.string.text_animation_in),
            choices = Animations.textIn,
            selected = animation.enter,
            onPick = { actions.onAnimation(animation.copy(enter = it)) },
            tag = "text-in",
        )
        if (animation.enter != null) {
            AnimationLength(animation, out = false, durationUs, actions, tag = "text-in-length")
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimationRow(
            title = stringResource(R.string.text_animation_out),
            choices = Animations.textOut,
            selected = animation.exit,
            onPick = { actions.onAnimation(animation.copy(exit = it)) },
            tag = "text-out",
        )
        if (animation.exit != null) {
            AnimationLength(animation, out = true, durationUs, actions, tag = "text-out-length")
        }
    }
}

/**
 * "Length   0.6 s" under a picked In or Out (#332): how long it plays, the length set or the
 * default. A tap opens the lengths that fit the clip ([Animations.lengthChoices]), none when
 * nothing does; a pick is one edit, kept to the room by [Animations.withLength].
 */
@Composable
private fun AnimationLength(
    animation: Animation,
    out: Boolean,
    durationUs: Long,
    actions: TextActions,
    tag: String,
) {
    val colors = ClipraTheme.colors
    val type = ClipraTheme.typography
    val lengthUs = if (out) {
        Animations.exitLengthUs(animation, durationUs)
    } else {
        Animations.enterLengthUs(animation, durationUs)
    }
    val choices = Animations.lengthChoices(animation, out, durationUs)
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { open = true },
            enabled = choices.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag(tag),
            shape = ClipraTheme.shapes.button,
            color = colors.surface,
            contentColor = colors.textPrimary,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.text_animation_length),
                    style = type.body,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.text_animation_seconds, seconds(lengthUs)),
                    style = type.metaStrong,
                )
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { us ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.text_animation_seconds, seconds(us))) },
                    onClick = {
                        open = false
                        actions.onAnimation(Animations.withLength(animation, out, us, durationUs))
                    },
                    modifier = Modifier.testTag("$tag:$us"),
                )
            }
        }
    }
}

/** "0.6", or "2.25" for a length set to the hundredth (on the desktop). */
private fun seconds(us: Long) = String.format(
    Locale.getDefault(),
    if (us % 100_000 == 0L) "%.1f" else "%.2f",
    us / 1_000_000.0,
)

/** The size, in pixels of an output [outputHeight] high, and the weight. */
@Composable
internal fun TextSizeAndWeight(spec: TextSpec, outputHeight: Int, actions: TextActions) {
    var size by remember(spec.size) { mutableFloatStateOf(spec.size) }
    LabelledSlider(
        label = stringResource(R.string.text_size),
        value = size,
        onValueChange = { size = it },
        onValueChangeFinished = { actions.onSpec(spec.copy(size = size)) },
        valueText = stringResource(R.string.text_pixels, (size * outputHeight).toInt()),
        valueRange = 0.02f..0.2f,
        labelWidth = 64.dp,
        modifier = Modifier
            .height(48.dp)
            .testTag("text-size"),
    )
    val weights = listOf(
        400 to R.string.text_weight_regular,
        500 to R.string.text_weight_medium,
        700 to R.string.text_weight_bold,
        800 to R.string.text_weight_heavy,
    )
    SegmentedControl(
        segments = weights.map { Segment(stringResource(it.second)) },
        selectedIndex = weights.indexOfFirst { it.first == spec.weight }.coerceAtLeast(0),
        onSelect = { actions.onSpec(spec.copy(weight = weights[it].first)) },
        style = SegmentedStyle.Tabs,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("text-weight"),
    )
}

/** "00:11.00". */
private fun timecode(us: Long): String {
    val hundredths = us / 10_000
    return "%02d:%02d.%02d".format(hundredths / 6_000, (hundredths / 100) % 60, hundredths % 100)
}

/** None plus the text animations (#33) as chips, the picked one filled, as in the design. */
@Composable
private fun AnimationRow(
    title: String,
    choices: List<String>,
    selected: String?,
    onPick: (String?) -> Unit,
    tag: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = ClipraTheme.typography.sectionLabel,
            color = ClipraTheme.colors.textSecondary,
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .testTag(tag),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (listOf<String?>(null) + choices).forEach { id ->
                ClipraChip(
                    label = stringResource(animationName(id)),
                    selected = id == selected,
                    onClick = { onPick(id) },
                    selectedStyle = ChipStyle.Accent,
                    modifier = Modifier.testTag("$tag:${id ?: "none"}"),
                )
            }
        }
    }
}

private fun animationName(id: String?): Int = when (id) {
    "fade" -> R.string.text_animation_fade
    else -> R.string.text_animation_none
}
