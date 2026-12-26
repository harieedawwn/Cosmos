package tech.idct.clipra.feature.editor

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.core.model.opacityAt
import tech.idct.clipra.core.model.transformAt
import tech.idct.clipra.feature.editor.animate.AnimateActions
import tech.idct.clipra.feature.editor.animate.AnimateScreen
import tech.idct.clipra.feature.editor.layers.LayerTab
import tech.idct.clipra.feature.editor.layers.LayersActions
import tech.idct.clipra.feature.editor.layers.LayersScreen
import tech.idct.clipra.feature.editor.layers.LayersUiState
import tech.idct.clipra.feature.editor.speed.SpeedActions
import tech.idct.clipra.feature.editor.speed.SpeedScreen
import tech.idct.clipra.feature.editor.stabilize.StabilizeActions
import tech.idct.clipra.feature.editor.stabilize.StabilizeScreen

/**
 * The board open over the editor (speed, stabilize, animate, layers), on [clip]. Back closes it.
 */
@Composable
internal fun EditorBoardScreen(
    host: EditorHost,
    board: EditorBoard,
    project: Project,
    clip: Clip,
    playheadUs: Long,
) {
    val viewModel = host.viewModel
    val preview: @Composable () -> Unit = { PreviewSurface(player = host.player) }
    BackHandler { host.board = null }
    when (board) {
        EditorBoard.Speed -> SpeedScreen(
            project = project,
            clip = clip,
            actions = SpeedActions(
                onDone = host::closeBoard,
                onSpeed = { viewModel.setSpeed(clip.id, it) },
            ),
            preview = preview,
        )

        EditorBoard.Stabilize -> {
            val analysis by remember(clip.id, clip.stabilize != null, clip.source) {
                viewModel.stabilizeAnalysis(clip)
            }.collectAsStateWithLifecycle(null)
            StabilizeScreen(
                project = project,
                clip = clip,
                analysis = analysis,
                actions = StabilizeActions(
                    onDone = host::closeBoard,
                    onStabilize = { viewModel.setStabilize(clip.id, it) },
                    onCancel = { viewModel.cancelStabilize(clip.id) },
                    onRetry = { viewModel.retryStabilize(clip.id) },
                ),
                preview = preview,
            )
        }

        EditorBoard.Animate -> AnimateScreen(
            project = project,
            clip = clip,
            actions = AnimateActions(
                onDone = host::closeBoard,
                onAnimation = { viewModel.setAnimation(clip.id, it) },
            ),
            preview = preview,
        )

        is EditorBoard.Layers -> ModeTheme(board.effect) {
            LayersScreen(
                state = LayersUiState(
                    project = project,
                    clip = clip,
                    playheadUs = playheadUs,
                    tab = board.tab,
                    cropping = host.cropping,
                    transform = host.liveTransform ?: clip.transformAt(playheadUs - clip.startUs),
                    opacity = host.liveOpacity ?: clip.opacityAt(playheadUs - clip.startUs),
                ),
                actions = layersActions(host, clip, playheadUs),
                preview = preview,
                header = if (board.effect) ({ EffectHeader(host) }) else null,
            )
        }
    }
}

/** The violet bench while the board is the Effect mode, the orange one as a tool of Edit. */
@Composable
private fun ModeTheme(effect: Boolean, content: @Composable () -> Unit) =
    ClipraTheme(if (effect) CosmosMode.Effect else CosmosMode.Edit, content = content)

@Composable
private fun EffectHeader(host: EditorHost) {
    ModeHeader(
        mode = CosmosMode.Effect,
        onMode = { host.closeBoard() },
        onBack = host::closeBoard,
        backLabel = stringResource(R.string.editor_mode_back),
        backTag = "effect-back",
    ) {
        PillButton(
            text = stringResource(R.string.editor_export),
            onClick = host::export,
            modifier = Modifier.testTag("export"),
        )
    }
}

private fun layersActions(host: EditorHost, clip: Clip, playheadUs: Long): LayersActions {
    val viewModel = host.viewModel
    return LayersActions(
        onDone = host::closeBoard,
        onTab = {
            val effect = (host.board as? EditorBoard.Layers)?.effect == true
            host.board = EditorBoard.Layers(it, effect)
            if (it != LayerTab.Transform) host.cropping = false
        },
        onCrop = { host.cropping = it },
        onTransformLive = { host.transformLive(clip.id, it) },
        onTransform = { viewModel.setTransform(clip.id, it) },
        onCell = { viewModel.setCell(clip.id, it) },
        onBlend = {
            viewModel.setBlend(clip.id, it, clip.opacityAt(playheadUs - clip.startUs))
        },
        onKeyframe = { viewModel.toggleKeyframe(clip.id) },
        onEasing = { viewModel.setKeyframeEasing(clip.id, playheadUs - clip.startUs, it) },
        onOpacityLive = { host.opacityLive(clip.id, it) },
        onOpacityDone = { host.liveOpacity?.let { viewModel.setBlend(clip.id, clip.blend, it) } },
        onSelectLayer = viewModel::selectOnLayer,
        layers = layerActions(viewModel),
    )
}

internal fun layerActions(viewModel: EditorViewModel) = LayerActions(
    onHidden = viewModel::setHidden,
    onMuted = viewModel::setMuted,
    onLocked = viewModel::setLocked,
    onMove = viewModel::moveLayer,
    onAdd = viewModel::addLayer,
)
