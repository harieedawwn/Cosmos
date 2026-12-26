package tech.idct.clipra.feature.editor.panel

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.IconAction
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.pad.PrecisionPad
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Effect
import tech.idct.clipra.core.model.EffectValues
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.at
import tech.idct.clipra.core.model.keyed
import tech.idct.clipra.core.model.keyframeAt
import tech.idct.clipra.feature.editor.R
import kotlin.math.roundToInt

class EffectActions(
    /** An effect's name, as the filters call it. */
    val name: @Composable (type: String) -> String = { it },
    /** The clip through every effect, by type. */
    val pictures: @Composable (Project, Clip, () -> Long) -> Map<String, Bitmap> =
        { _, _, _ -> emptyMap() },
    val onAdd: (clipId: String, type: String) -> Unit = { _, _ -> },
    val onRemove: (clipId: String, index: Int) -> Unit = { _, _ -> },
    val onEnabled: (clipId: String, index: Int, Boolean) -> Unit = { _, _, _ -> },
    /** The effect's values at the playhead: a keyframe there once it has any. */
    val onValues: (clipId: String, index: Int, EffectValues) -> Unit = { _, _, _ -> },
    val onKeyframe: (clipId: String, index: Int) -> Unit = { _, _ -> },
    val onLive: (clipId: String, List<Effect>) -> Unit = { _, _ -> },
)

/** The effects to choose from; a chosen one opens with its values on the pad. */
@Composable
internal fun EffectsPanel(scene: PanelScene, actions: PanelActions, modifier: Modifier) {
    val clip = scene.clip
    var open by rememberSaveable(clip.id) { mutableStateOf<String?>(null) }
    // Read here, so going back to the list finds them made.
    val pictures = actions.effects.pictures(scene.project, clip, scene::clipTimeUs)
    val index = clip.effects.indexOfFirst { it.type == open }
    val kind = EffectKinds.firstOrNull { it.type == open }
    if (index >= 0 && kind != null) {
        EffectValuesPart(scene, index, kind, actions, modifier) { open = null }
    } else {
        EffectList(clip, pictures, actions, modifier) { type ->
            if (clip.effects.none { it.type == type }) actions.effects.onAdd(clip.id, type)
            open = type
        }
    }
}

@Composable
private fun EffectList(
    clip: Clip,
    pictures: Map<String, Bitmap>,
    actions: PanelActions,
    modifier: Modifier,
    onPick: (String) -> Unit,
) {
    val colors = ClipraTheme.colors
    var typed by rememberSaveable { mutableStateOf("") }
    val names = EffectKinds.associate { it.type to actions.effects.name(it.type) }
    val used = clip.effects.map { it.type }
    // The clip's own come first.
    val shown = EffectKinds.map { it.type }
        .filter { nameMatches(names.getValue(it), typed) }
        .sortedBy { if (it in used) used.indexOf(it) else used.size }
    Row(verticalAlignment = Alignment.CenterVertically) {
        SearchField(typed, Modifier.weight(1f)) { typed = it }
        IconAction(
            icon = ClipraIcons.Check,
            contentDescription = stringResource(R.string.editor_layers_done),
            onClick = actions.onClose,
            modifier = Modifier.testTag("panel-done"),
        )
    }
    if (shown.isEmpty()) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                stringResource(R.string.editor_effect_none),
                style = ClipraTheme.typography.body,
                color = colors.textSecondary,
            )
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(72.dp),
        modifier = modifier
            .padding(top = 8.dp)
            .testTag("effects"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(shown, key = { it }) { type ->
            EffectTile(names.getValue(type), pictures[type], type in used, type) { onPick(type) }
        }
    }
}

@Composable
private fun SearchField(typed: String, modifier: Modifier, onTyped: (String) -> Unit) {
    val colors = ClipraTheme.colors
    val label = stringResource(R.string.editor_effect_search)
    val style = ClipraTheme.typography.chip.copy(color = colors.textPrimary)
    BasicTextField(
        value = typed,
        onValueChange = onTyped,
        textStyle = style,
        singleLine = true,
        cursorBrush = SolidColor(colors.accent),
        modifier = modifier
            .semantics { contentDescription = label }
            .testTag("effect-search"),
        decorationBox = { field ->
            Row(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(ClipraTheme.shapes.chip)
                    .background(Color.Black.copy(alpha = 0.34f))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ClipraIcon(
                    ClipraIcons.Search,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    size = 18.dp,
                )
                Box(Modifier.weight(1f)) {
                    if (typed.isEmpty()) Text(label, style = style, color = colors.textSecondary)
                    field()
                }
            }
        },
    )
}

/** An effect as the clip looks with it, and its name. */
@Composable
internal fun EffectTile(
    name: String,
    picture: Bitmap?,
    selected: Boolean,
    type: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = ClipraTheme.colors
    val shape = ClipraTheme.shapes.segment
    Column(
        modifier = modifier
            .selectable(selected, role = Role.Button, onClick = onClick)
            .testTag("effect:$type"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.25f)
                .border(2.dp, if (selected) colors.accent else Color.Transparent, shape)
                .padding(if (selected) 3.dp else 0.dp)
                .clip(shape)
                .background(colors.trayControl),
        ) {
            if (picture != null) {
                Image(
                    picture.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            text = name,
            style = ClipraTheme.typography.toolLabel,
            color = if (selected) colors.accent else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EffectValuesPart(
    scene: PanelScene,
    index: Int,
    kind: EffectKind,
    actions: PanelActions,
    modifier: Modifier,
    onBack: () -> Unit,
) {
    val clip = scene.clip
    val effect = clip.effects[index]
    val on = actions.effects
    var open by rememberSaveable(kind.type) { mutableStateOf(kind.values.first().id) }
    val value = kind.values.first { it.id == open }
    val now by remember(effect) { derivedStateOf { effect.at(scene.clipTimeUs()) } }
    val values = EffectValues(now.strength, now.params)
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconAction(
            icon = ClipraIcons.ChevronLeft,
            contentDescription = stringResource(R.string.editor_effect_list),
            onClick = onBack,
            modifier = Modifier.testTag("effect-back"),
        )
        Text(
            text = on.name(kind.type),
            style = ClipraTheme.typography.bodyStrong,
            color = ClipraTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconAction(
            icon = if (effect.enabled) ClipraIcons.Visible else ClipraIcons.Hidden,
            contentDescription = stringResource(
                if (effect.enabled) R.string.editor_effect_off else R.string.editor_effect_on,
            ),
            onClick = { on.onEnabled(clip.id, index, !effect.enabled) },
            modifier = Modifier.testTag("effect-enabled"),
        )
        IconAction(
            icon = ClipraIcons.Delete,
            contentDescription = stringResource(R.string.editor_effect_remove),
            onClick = {
                onBack()
                on.onRemove(clip.id, index)
            },
            modifier = Modifier.testTag("effect-remove"),
        )
        IconAction(
            icon = ClipraIcons.Check,
            contentDescription = stringResource(R.string.editor_layers_done),
            onClick = actions.onClose,
            modifier = Modifier.testTag("panel-done"),
        )
    }
    Row(
        modifier = Modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val here by remember(effect) {
            derivedStateOf { effect.keyed.keyframeAt(scene.clipTimeUs()) != null }
        }
        PanelButton(
            icon = ClipraIcons.Keyframe,
            label = stringResource(
                if (here) R.string.editor_keyframe_delete else R.string.editor_keyframe,
            ),
            onClick = { on.onKeyframe(clip.id, index) },
            modifier = Modifier.testTag("keyframe"),
            on = here,
        )
        PanelTabs(
            kind.values.map {
                PanelTab(it.id, stringResource(it.label), it === value) { open = it.id }
            },
            onClose = null,
        )
    }
    PrecisionPad(
        label = stringResource(value.label),
        value = value.get(values) * 100,
        axis = value.axis,
        text = { if (value.axis.step < 1) "${tenths(it)} %" else "${it.roundToInt()} %" },
        onCommit = { on.onValues(clip.id, index, value.set(values, it / 100)) },
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        onChange = { moved ->
            val next = value.set(values, moved / 100)
            val live = clip.effects.at(scene.clipTimeUs()).toMutableList()
            live[index] = now.copy(strength = next.strength, params = next.params)
            on.onLive(clip.id, live)
        },
    )
}
