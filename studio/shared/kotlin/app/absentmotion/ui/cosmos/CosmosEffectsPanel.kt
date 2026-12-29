package app.absentmotion.ui.cosmos

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.editor.EditorState
import app.absentmotion.editor.FullColor
import app.absentmotion.editor.KeyTarget
import app.absentmotion.editor.StabState
import app.absentmotion.editor.analyzeShake
import app.absentmotion.editor.stabState
import app.absentmotion.editor.withStabSource
import app.absentmotion.effects.EffectCatalog
import app.absentmotion.effects.EffectDefinition
import app.absentmotion.effects.EffectParam
import app.absentmotion.model.Easing
import app.absentmotion.model.Layer
import app.absentmotion.model.PropRef
import app.absentmotion.model.XmlNode
import app.absentmotion.model.addEffect
import app.absentmotion.model.bookPages
import app.absentmotion.model.effectProperty
import app.absentmotion.model.effects
import app.absentmotion.model.finiteFloat
import app.absentmotion.model.formatColor
import app.absentmotion.model.formatFloats
import app.absentmotion.model.parseColor
import app.absentmotion.model.valueAt
import app.absentmotion.model.withEffect
import app.absentmotion.model.withEffectProperty
import app.absentmotion.model.withoutEffect
import app.absentmotion.ui.editor.panels.HANDLE_KEY
import app.absentmotion.ui.editor.panels.formatFixed
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val ThumbShape = RoundedCornerShape(10.dp)
private val SearchShape = RoundedCornerShape(14.dp)

/**
 * Cosmos Effects panel inside [ValuePanel] (P24):
 * - Browser mode: 6 groups (`Làm mờ`, `Ánh sáng`, `Màu`, `Méo`, `Lặp`, `Rung`) with still pictures only,
 *   plus search across the full engine catalog.
 * - Edit mode (an added effect is open): shows the 2 or 3 most telling values as tabs; the rest behind `"Thêm"`.
 *   Stabilizer exposes a single button with inline progress and `Hủy`.
 */
internal val LocalCosmosEffectCatalog = androidx.compose.runtime.staticCompositionLocalOf<EffectCatalog?> { null }

@Composable
internal fun CosmosEffectsPanel(
    state: EditorState,
    side: CosmosSide = CosmosSide.Effect,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layer = state.selected ?: return
    val overrideCatalog = LocalCosmosEffectCatalog.current
    val engineCatalog by state.engine.effects.collectAsState()
    val catalog = overrideCatalog ?: engineCatalog
    val index = state.effectIndex
    val instance = layer.effects.getOrNull(index)
    val definition = instance?.let { catalog.find(it["id"] ?: "") }

    if (instance != null && definition != null) {
        CosmosEffectEditor(state, layer, index, instance, definition, side, onBack = { state.effectIndex = -1 }, onDone = onDone, modifier = modifier)
    } else {
        CosmosEffectBrowser(state, layer, catalog, side, onDone = onDone, modifier = modifier)
    }
}

@Composable
private fun CosmosEffectBrowser(
    state: EditorState,
    layer: Layer,
    catalog: EffectCatalog,
    side: CosmosSide,
    onDone: () -> Unit,
    modifier: Modifier,
) {
    var group by remember { mutableStateOf(CosmosEffectGroup.Blur) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showAdded by remember { mutableStateOf(false) }

    val items = remember(catalog, group, searching, query) {
        if (searching && query.isNotBlank()) searchCosmosEffects(catalog, query)
        else group.definitions(catalog)
    }
    val palette = Am.side(side)
    SideEffect { state.keyTarget = null }

    ValuePanel(
        tabs = CosmosEffectGroup.entries.map { stringResource(it.labelRes) },
        selectedIndex = if (showAdded || searching) -1 else group.ordinal,
        side = side,
        onSelectTab = { idx ->
            searching = false
            showAdded = false
            group = CosmosEffectGroup.entries[idx]
        },
        trailingLabel = if (layer.effects.isNotEmpty() && !showAdded) "${stringResource(R.string.cosmos_fx_added)} (${layer.effects.size})" else stringResource(R.string.cosmos_fx_find),
        trailingActive = showAdded || searching,
        onTrailingClick = {
            if (layer.effects.isNotEmpty() && !showAdded && !searching) showAdded = true
            else {
                showAdded = false
                searching = !searching
            }
        },
        onDone = onDone,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.Center) {
            if (searching) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(SearchShape)
                        .background(palette.padBg)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) Text(stringResource(R.string.cosmos_fx_search), color = palette.second, style = CosmosType.Detail)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = CosmosType.Detail.copy(color = palette.text),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
            if (showAdded) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    layer.effects.forEachIndexed { idx, fx ->
                        val name = catalog.find(fx["id"] ?: "")?.name ?: fx["id"]?.substringAfterLast('.') ?: ""
                        Text(
                            name,
                            color = palette.text,
                            style = CosmosType.Tab,
                            maxLines = 1,
                            modifier = Modifier
                                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                                    state.effectIndex = idx
                                }
                                .padding(vertical = 10.dp),
                        )
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    items.forEach { def ->
                        StillEffectTile(catalog, def, side) {
                            state.editSelected { l -> l.addEffect(def.instance(null, l.endTime - l.startTime, l.bookPages)) }
                            state.effectIndex = (state.selected?.effects?.size ?: 1) - 1
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StillEffectTile(
    catalog: EffectCatalog,
    definition: EffectDefinition,
    side: CosmosSide,
    onClick: () -> Unit,
) {
    val palette = Am.side(side)
    val thumb by produceState<Bitmap?>(null, definition.id) {
        value = withContext(Dispatchers.IO) { decodeStillEffectThumb(catalog, definition) }
    }
    Column(
        Modifier
            .width(92.dp)
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(68.dp).clip(ThumbShape).background(palette.padBg),
            contentAlignment = Alignment.Center,
        ) {
            thumb?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = definition.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            definition.name,
            color = palette.text,
            style = CosmosType.Tool,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CosmosEffectEditor(
    state: EditorState,
    layer: Layer,
    effectIndex: Int,
    instance: XmlNode,
    definition: EffectDefinition,
    side: CosmosSide,
    onBack: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier,
) {
    val (primary, rest) = remember(definition.id, instance) { splitEffectParams(definition, instance, layer.t, maxPrimary = 3) }
    var showMore by remember(layer.id, effectIndex) { mutableStateOf(false) }
    val params = if (showMore) primary + rest else primary
    var selectedIdx by remember(layer.id, effectIndex) { mutableIntStateOf(0) }
    val safeIdx = selectedIdx.coerceIn(0, (params.size - 1).coerceAtLeast(0))
    val active = params.getOrNull(safeIdx)
    var curveHandlesOpen by remember(layer.id, effectIndex, safeIdx) { mutableStateOf(false) }

    val target = active?.let { KeyTarget(PropRef.effect(effectIndex, it.id), it.missingDefault, it.type) }
    SideEffect { state.keyTarget = target }
    val kf = target?.let { cosmosKeyframesOf(state, layer, it) }
    val curvesEnabled = kf != null && kf.count >= 2

    val tabLabels = params.map { it.label } +
        (if (rest.isNotEmpty()) listOf(stringResource(if (showMore) R.string.cosmos_fx_less else R.string.cosmos_fx_more)) else emptyList()) +
        listOf(stringResource(R.string.cosmos_fx_remove))

    val palette = Am.side(side)

    ValuePanel(
        tabs = tabLabels,
        selectedIndex = safeIdx,
        side = side,
        onSelectTab = { idx ->
            val moreIdx = params.size
            val removeIdx = moreIdx + if (rest.isNotEmpty()) 1 else 0
            when {
                rest.isNotEmpty() && idx == moreIdx -> {
                    showMore = !showMore
                    if (!showMore && selectedIdx >= primary.size) selectedIdx = 0
                }
                idx == removeIdx -> {
                    state.edit { it.withoutEffect(layer.id, instance, effectIndex) }
                    onBack()
                }
                else -> {
                    curveHandlesOpen = false
                    selectedIdx = idx
                }
            }
        },
        onDone = onDone,
        keyframes = kf,
        bottomStrip = if (curvesEnabled) {
            {
                CosmosCurveStrip(
                    current = layer.easing(target.ref),
                    enabled = true,
                    handlesOpen = curveHandlesOpen,
                    side = side,
                    onPick = { _, preset -> applyCurveSelection(state, layer, target, preset) },
                    onToggleHandles = { curveHandlesOpen = !curveHandlesOpen },
                )
            }
        } else null,
        modifier = modifier,
    ) {
        when {
            definition.key == "stabilizer" && active == null -> StabilizerInlineControl(state, layer, effectIndex, instance, side)
            curveHandlesOpen && curvesEnabled -> CosmosCurveHandlesEditor(
                easing = layer.easing(target.ref) ?: Easing.Linear,
                side = side,
                onChange = { next -> state.editSelected(HANDLE_KEY) { it.withEasing(target.ref, next) } },
                onCommit = { state.endGesture() },
                height = 148.dp,
            )
            active != null -> {
                val raw = instance.effectProperty(active.id)?.valueAt(layer.t) ?: active.missingDefault
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (definition.key == "stabilizer") {
                        StabilizerInlineControl(state, layer, effectIndex, instance, side)
                    } else {
                        EffectParamControl(state, layer, effectIndex, active, raw, side, curvesEnabled)
                    }
                }
            }
            else -> Text(definition.name, color = palette.second, style = CosmosType.Tab)
        }
    }
}

@Composable
private fun StabilizerInlineControl(state: EditorState, layer: Layer, index: Int, instance: XmlNode, side: CosmosSide) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    val status = remember(layer.node, instance) { state.scene.stabState(layer, instance) }
    val palette = Am.side(side)

    if (job != null) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.cosmos_ai_running, (progress * 100).roundToInt()), color = palette.text, style = CosmosType.Tab)
            Spacer(Modifier.height(14.dp))
            CosmosProgressLine(progress)
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.cosmos_ai_cancel),
                color = palette.accentSoft,
                style = CosmosType.Tab,
                modifier = Modifier
                    .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                        job?.cancel()
                        job = null
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    } else {
        val labelRes = when (status) {
            StabState.NotVideo -> R.string.stabilizer_video_only
            StabState.Ready -> R.string.stabilizer_ready
            StabState.Partial -> R.string.stabilizer_partial
            StabState.None -> R.string.cosmos_cut_stabilize
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(labelRes), color = palette.text, style = CosmosType.Section)
            if (status != StabState.NotVideo) {
                Spacer(Modifier.height(18.dp))
                Text(
                    stringResource(R.string.stabilizer_analyze),
                    color = palette.accentSoft,
                    style = CosmosType.Tab,
                    modifier = Modifier
                        .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) {
                            val doc = state.scene
                            job = scope.launch {
                                try {
                                    val source = doc.analyzeShake(context, layer.id) { p ->
                                        withContext(Dispatchers.Main) { progress = p }
                                    }
                                    if (source != null) {
                                        state.edit { it.withStabSource(layer.id, index, source) }
                                    }
                                } finally {
                                    job = null
                                }
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun EffectParamControl(
    state: EditorState,
    layer: Layer,
    effectIndex: Int,
    param: EffectParam,
    raw: String,
    side: CosmosSide,
    curvesEnabled: Boolean,
) {
    fun write(text: String, commit: Boolean) {
        state.editSelected("cosmos-fx-$effectIndex-${param.id}") { l ->
            l.withEffect(effectIndex) { fx ->
                fx.withValueAtOrProp(param, text, l.t, l.snap)
            }
        }
        if (commit) state.endGesture()
    }
    when (param.kind) {
        "color" -> {
            val argb = parseColor(raw) ?: 0xFFFFFFFF.toInt()
            CosmosColorSwatchRow(
                selectedArgb = argb,
                side = side,
                onPick = { c -> write(formatColor(c), commit = true) },
                onMore = {
                    state.fullColor = FullColor(argb) { c, drag ->
                        write(formatColor(c), commit = !drag)
                    }
                },
            )
        }
        "switch" -> {
            val on = raw == "true"
            CosmosWordSelector(
                items = listOf(stringResource(R.string.cosmos_shape_off), stringResource(R.string.cosmos_shape_on)),
                selectedIndex = if (on) 1 else 0,
                side = side,
                onSelect = { idx -> write((idx == 1).toString(), commit = true) },
            )
        }
        "choice" -> {
            val options = param.options
            val idx = (raw.finiteFloat()?.roundToInt() ?: 0).coerceIn(0, (options.size - 1).coerceAtLeast(0))
            CosmosWordSelector(
                items = options,
                selectedIndex = idx,
                side = side,
                onSelect = { i -> write("$i", commit = true) },
            )
        }
        "point" -> {
            val parts = raw.split(',').map { it.trim().finiteFloat() ?: 0f }
            val step = param.step.coerceAtLeast(0.01f)
            val axis = CosmosPadAxis(range = param.min..param.max, default = 0f, unit = step, snaps = listOf(0f), step = step)
            CosmosDotPad(
                xLabel = "X",
                yLabel = "Y",
                xValue = parts.getOrElse(0) { 0f },
                yValue = parts.getOrElse(1) { 0f },
                xAxis = axis,
                yAxis = axis,
                side = side,
                hapticsEnabled = state.settings.vibration,
                height = if (curvesEnabled) 148.dp else 158.dp,
                formatX = { formatFixed(it, 2) },
                formatY = { formatFixed(it, 2) },
                onChange = { x, y -> write(formatFloats(floatArrayOf(x, y)), commit = false) },
                onCommit = { x, y -> write(formatFloats(floatArrayOf(x, y)), commit = true) },
            )
        }
        else -> {
            val value = raw.finiteFloat() ?: (param.missingDefault.finiteFloat() ?: 0f)
            val step = param.step.coerceAtLeast(0.01f)
            val def = param.missingDefault.finiteFloat() ?: 0f
            val axis = CosmosPadAxis(
                range = param.min..maxOf(param.min + step, param.max),
                default = def.coerceIn(param.min, maxOf(param.min + step, param.max)),
                unit = step,
                snaps = listOf(def.coerceIn(param.min, maxOf(param.min + step, param.max))),
                step = step,
                unitsPerTick = maxOf(step * 2f, (param.max - param.min) / 60f),
            )
            CosmosRulerControl(
                label = param.label,
                value = value,
                axis = axis,
                format = { v ->
                    when {
                        param.percent -> "${(v * 100f).roundToInt()}%"
                        param.kind == "angle" -> "${formatTrimmed(v)}°"
                        else -> formatFixed(v, if (step >= 1f) 0 else if (step >= 0.1f) 1 else 2)
                    }
                },
                side = side,
                hapticsEnabled = state.settings.vibration,
                onChange = { v -> write(formatFloats(floatArrayOf(v)), commit = false) },
                onCommit = { v -> write(formatFloats(floatArrayOf(v)), commit = true) },
            )
        }
    }
}

private fun XmlNode.withValueAtOrProp(param: EffectParam, text: String, t: Float, snap: ClosedFloatingPointRange<Float>): XmlNode =
    withEffectProperty(param.id, param.type, text, t, snap)
