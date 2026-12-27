package tech.idct.clipra.feature.editor.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.pad.PadAxis
import tech.idct.clipra.core.designsystem.pad.PrecisionPad
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ColorGrade
import tech.idct.clipra.core.model.HslShift
import tech.idct.clipra.core.model.HueRange
import tech.idct.clipra.core.model.colorAt
import tech.idct.clipra.feature.editor.R
import tech.idct.clipra.feature.editor.tools.fadeEnd
import kotlin.math.roundToInt

class ColorActions(
    val onGrade: (clipId: String, ColorGrade) -> Unit = { _, _ -> },
    val onLive: (clipId: String, ColorGrade) -> Unit = { _, _ -> },
    /** Balances the picture at the playhead by itself. */
    val onAuto: (clipId: String) -> Unit = {},
)

private enum class ColorTab { Adjust, Hsl, Curves }

/** The clip's colours: by itself, by hand, by hue and by brightness. */
@Composable
internal fun ColorPanel(scene: PanelScene, actions: PanelActions) {
    val clip = scene.clip
    var tab by rememberSaveable { mutableStateOf(ColorTab.Adjust) }
    val auto = PanelTab(
        "auto",
        stringResource(R.string.editor_color_auto),
        icon = ClipraIcons.Sparkle,
    ) {
        actions.color.onAuto(clip.id)
        tab = ColorTab.Adjust
    }
    PanelTabs(
        listOf(auto) + ColorTab.entries.map { entry ->
            val label = when (entry) {
                ColorTab.Adjust -> R.string.editor_color_adjust
                ColorTab.Hsl -> R.string.editor_color_hsl
                ColorTab.Curves -> R.string.editor_color_curves
            }
            PanelTab(entry.name, stringResource(label), entry == tab) { tab = entry }
        },
        onClose = actions.onClose,
    )
    val grade by remember(clip) { derivedStateOf { clip.colorAt(scene.clipTimeUs()) } }
    val live = { next: ColorGrade -> actions.color.onLive(clip.id, next) }
    val commit = { next: ColorGrade -> actions.color.onGrade(clip.id, next) }
    // As high in every tab, so the timeline above stays where it is.
    Column(Modifier.height(BODY)) {
        val modifier = Modifier.weight(1f)
        when (tab) {
            ColorTab.Adjust -> AdjustPart(grade, live, commit, modifier)

            ColorTab.Hsl -> HslPart(grade, live, commit, modifier)

            ColorTab.Curves -> ToneEditor(
                grade.tone,
                onLive = { live(grade.copy(tone = it)) },
                onCommit = { commit(grade.copy(tone = it)) },
                modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        }
    }
}

/** Two rows of buttons and a pad. */
private val BODY = 228.dp

@Composable
private fun AdjustPart(
    grade: ColorGrade,
    onLive: (ColorGrade) -> Unit,
    onCommit: (ColorGrade) -> Unit,
    modifier: Modifier,
) {
    var open by rememberSaveable { mutableStateOf(ColorKinds.first().id) }
    val kind = ColorKinds.first { it.id == open }
    BoxWithConstraints(Modifier.padding(top = 6.dp)) {
        val scroll = rememberScrollState()
        // Some and the start of one more, which says that there are more.
        val width = maxWidth / (if (maxWidth < 340.dp) 4.6f else 5.3f)
        Row(
            Modifier
                .fadeEnd(scroll)
                .horizontalScroll(scroll),
        ) {
            ColorKinds.forEach { entry ->
                KindButton(entry, entry === kind, Modifier.width(width)) { open = entry.id }
            }
        }
    }
    AmountPad(stringResource(kind.label), kind.get(grade), modifier, {
        onLive(kind.set(grade, it))
    }) {
        onCommit(kind.set(grade, it))
    }
}

/** -100 to 100 with a sign, as every colour value is. */
@Composable
private fun AmountPad(
    label: String,
    value: Float,
    modifier: Modifier,
    onLive: (Float) -> Unit,
    onCommit: (Float) -> Unit,
) {
    PrecisionPad(
        label = label,
        value = value,
        axis = AMOUNT,
        text = ::signed,
        onCommit = onCommit,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        onChange = onLive,
    )
}

private val AMOUNT = PadAxis(-100f..100f, 0f, unit = 0.5f, snaps = listOf(0f), step = 1f)

@Composable
private fun KindButton(kind: ColorKind, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = ClipraTheme.colors
    Column(
        modifier = modifier
            .selectable(on, role = Role.Tab, onClick = onClick)
            .testTag("adjust:${kind.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (on) colors.accent else colors.trayControl),
            contentAlignment = Alignment.Center,
        ) {
            ClipraIcon(
                kind.icon,
                contentDescription = null,
                tint = if (on) colors.onAccent else colors.textPrimary,
                size = 21.dp,
            )
        }
        Text(
            text = stringResource(kind.label),
            style = ClipraTheme.typography.toolLabel,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun HslPart(
    grade: ColorGrade,
    onLive: (ColorGrade) -> Unit,
    onCommit: (ColorGrade) -> Unit,
    modifier: Modifier,
) {
    var range by rememberSaveable { mutableStateOf(HueRange.Reds) }
    var open by rememberSaveable { mutableStateOf(HslKinds.first().id) }
    val kind = HslKinds.first { it.id == open }
    val shift = grade.hsl[range] ?: HslShift()
    val with = { value: Float -> grade.copy(hsl = grade.hsl + (range to kind.set(shift, value))) }
    Row(Modifier.padding(top = 4.dp)) {
        HueRange.entries.forEach { hue ->
            HueButton(hue, hue == range, Modifier.weight(1f)) { range = hue }
        }
    }
    PanelTabs(
        HslKinds.map { PanelTab(it.id, stringResource(it.label), it === kind) { open = it.id } },
        onClose = null,
    )
    AmountPad(
        stringResource(kind.label),
        kind.get(shift),
        modifier,
        onLive = { onLive(with(it)) },
    ) { onCommit(with(it)) }
}

@Composable
private fun HueButton(hue: HueRange, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val name = stringResource(hue.label)
    val colors = ClipraTheme.colors
    Box(
        modifier = modifier
            .height(44.dp)
            .selectable(on, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .testTag("hue:${hue.name}"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .border(2.dp, if (on) colors.textPrimary else Color.Transparent, CircleShape)
                .padding(4.dp)
                .background(Color.hsl(hue.degrees, 0.75f, 0.58f), CircleShape),
        )
    }
}
