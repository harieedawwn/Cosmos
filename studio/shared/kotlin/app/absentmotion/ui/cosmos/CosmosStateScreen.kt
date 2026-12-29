package app.absentmotion.ui.cosmos

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.platform.BackHandler
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosSide
import app.absentmotion.ui.theme.CosmosType
import app.absentmotion.ui.theme.cosmosAnimationsEnabled
import app.absentmotion.ui.theme.cosmosScreenEnter

/**
 * The seven unified Cosmos empty / permission / error states (P25):
 * every state is defined once with one sentence of what happened and one button that helps.
 */
internal enum class CosmosNoticeState(
    @StringRes val messageRes: Int,
    @StringRes val actionRes: Int,
) {
    NoVideosAllowed(R.string.cosmos_state_no_permission, R.string.cosmos_state_no_permission_action),
    VideoMissing(R.string.cosmos_state_missing_video, R.string.cosmos_state_missing_video_action),
    UnreadableFile(R.string.cosmos_state_unreadable, R.string.cosmos_state_unreadable_action),
    StorageFull(R.string.cosmos_state_storage_full, R.string.cosmos_state_storage_full_action),
    SaveFailed(R.string.cosmos_state_save_failed, R.string.cosmos_state_save_failed_action),
    NoSound(R.string.cosmos_state_no_sound, R.string.cosmos_state_no_sound_action),
    ProjectDamaged(R.string.cosmos_state_damaged, R.string.cosmos_state_damaged_action),
}

/**
 * Full-screen quiet state view matching docs/DESIGN.md (used for captures and standalone notices).
 */
@Composable
internal fun CosmosStateScreen(
    state: CosmosNoticeState,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    dark: Boolean = false,
    side: CosmosSide = CosmosSide.Edit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    animate: Boolean = cosmosAnimationsEnabled(),
) {
    val bg = if (dark) Am.side(side).ground else Am.CosmosLight.ground
    Box(
        modifier
            .fillMaxSize()
            .background(bg)
            .navigationBarsPadding()
            .then(Modifier.cosmosScreenEnter(animate)),
        contentAlignment = Alignment.Center,
    ) {
        CosmosStateContent(
            state = state,
            onAction = onAction,
            dark = dark,
            side = side,
            secondaryLabel = secondaryLabel,
            onSecondary = onSecondary,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(start = 28.dp, end = 28.dp, bottom = 34.dp),
        )
    }
}

/**
 * Bottom-sheet / modal dialog presentation for the 7 unified states.
 */
@Composable
internal fun CosmosStateDialog(
    state: CosmosNoticeState,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    dark: Boolean = false,
    side: CosmosSide = CosmosSide.Edit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    animate: Boolean = cosmosAnimationsEnabled(),
) {
    BackHandler(onBack = onDismiss)
    val sheetBg = if (dark) Am.side(side).trayTint else Am.CosmosLight.ground
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = CosmosMaxColumnWidth)
                .fillMaxWidth()
                .then(Modifier.cosmosScreenEnter(animate))
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(sheetBg)
                .clickable(remember { MutableInteractionSource() }, null) {}
                .navigationBarsPadding()
                .padding(horizontal = CosmosSideMargin, vertical = 26.dp),
            contentAlignment = Alignment.Center,
        ) {
            CosmosStateContent(
                state = state,
                onAction = onAction,
                dark = dark,
                side = side,
                secondaryLabel = secondaryLabel,
                onSecondary = onSecondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Compact inline state used inside a tray panel (e.g., NoSound inside BeatCut).
 */
@Composable
internal fun CosmosStateInline(
    state: CosmosNoticeState,
    side: CosmosSide,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = Am.side(side)
    Column(
        modifier.fillMaxWidth().padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CosmosStateIcon(state, palette.second)
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(state.messageRes),
            color = palette.text,
            style = CosmosType.Tab,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .heightIn(min = 44.dp)
                .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onAction)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(state.actionRes),
                color = palette.accentSoft,
                style = CosmosType.Section,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CosmosStateContent(
    state: CosmosNoticeState,
    onAction: () -> Unit,
    dark: Boolean,
    side: CosmosSide,
    secondaryLabel: String?,
    onSecondary: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val ink = if (dark) Am.side(side).text else Am.CosmosLight.ink
    val soft = if (dark) Am.side(side).second else Am.CosmosLight.soft
    val buttonBg = if (dark) Am.side(side).text else Am.CosmosLight.ink
    val buttonFg = if (dark) Am.side(side).ground else Am.CosmosLight.onInk

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        CosmosStateIcon(state, soft)
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(state.messageRes),
            color = ink,
            style = CosmosType.Row,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .clip(RoundedCornerShape(25.dp))
                .background(buttonBg)
                .clickable(role = Role.Button, onClick = onAction)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(state.actionRes),
                color = buttonFg,
                style = CosmosType.Button,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (secondaryLabel != null && onSecondary != null) {
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .heightIn(min = 44.dp)
                    .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onSecondary)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = secondaryLabel,
                    color = soft,
                    style = CosmosType.Tab,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** One-family 22dp, 1.6dp stroke, round-end icons for the 7 unified states (docs/DESIGN.md). */
@Composable
internal fun CosmosStateIcon(state: CosmosNoticeState, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val u = size.minDimension / 24f
        val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (state) {
            CosmosNoticeState.NoVideosAllowed -> drawSlashFrame(u, color, stroke)
            CosmosNoticeState.VideoMissing -> drawMissingVideo(u, color, stroke)
            CosmosNoticeState.UnreadableFile -> drawUnreadableFile(u, color, stroke)
            CosmosNoticeState.StorageFull -> drawStorageFull(u, color, stroke)
            CosmosNoticeState.SaveFailed -> drawSaveFailed(u, color, stroke)
            CosmosNoticeState.NoSound -> drawNoSound(u, color, stroke)
            CosmosNoticeState.ProjectDamaged -> drawDamagedFile(u, color, stroke)
        }
    }
}

private fun DrawScope.drawSlashFrame(u: Float, c: Color, s: Stroke) {
    drawRoundRect(c, Offset(3.5f * u, 6f * u), Size(12.5f * u, 12f * u), CornerRadius(2.5f * u), style = s)
    val lens = Path().apply {
        moveTo(16f * u, 10f * u)
        lineTo(20.5f * u, 7.5f * u)
        lineTo(20.5f * u, 16.5f * u)
        lineTo(16f * u, 14f * u)
    }
    drawPath(lens, c, style = s)
    drawLine(c, Offset(3f * u, 3f * u), Offset(21f * u, 21f * u), s.width, StrokeCap.Round)
}

private fun DrawScope.drawMissingVideo(u: Float, c: Color, s: Stroke) {
    val corners = Path().apply {
        moveTo(4f * u, 9f * u); lineTo(4f * u, 6f * u); lineTo(8f * u, 6f * u)
        moveTo(16f * u, 6f * u); lineTo(20f * u, 6f * u); lineTo(20f * u, 9f * u)
        moveTo(20f * u, 15f * u); lineTo(20f * u, 18f * u); lineTo(16f * u, 18f * u)
        moveTo(8f * u, 18f * u); lineTo(4f * u, 18f * u); lineTo(4f * u, 15f * u)
    }
    drawPath(corners, c, style = s)
    drawLine(c, Offset(12f * u, 8.5f * u), Offset(12f * u, 13f * u), s.width, StrokeCap.Round)
    drawLine(c, Offset(12f * u, 15.8f * u), Offset(12f * u, 16f * u), s.width, StrokeCap.Round)
}

private fun DrawScope.drawUnreadableFile(u: Float, c: Color, s: Stroke) {
    val page = Path().apply {
        moveTo(6f * u, 3.5f * u); lineTo(14f * u, 3.5f * u); lineTo(18.5f * u, 8f * u)
        lineTo(18.5f * u, 20.5f * u); lineTo(6f * u, 20.5f * u); close()
    }
    drawPath(page, c, style = s)
    drawLine(c, Offset(9.5f * u, 11.5f * u), Offset(14.5f * u, 16.5f * u), s.width, StrokeCap.Round)
    drawLine(c, Offset(14.5f * u, 11.5f * u), Offset(9.5f * u, 16.5f * u), s.width, StrokeCap.Round)
}

private fun DrawScope.drawStorageFull(u: Float, c: Color, s: Stroke) {
    drawRoundRect(c, Offset(4f * u, 5f * u), Size(16f * u, 14f * u), CornerRadius(3f * u), style = s)
    drawLine(c, Offset(4f * u, 13f * u), Offset(20f * u, 13f * u), s.width, StrokeCap.Round)
    drawLine(c, Offset(8f * u, 9f * u), Offset(16f * u, 9f * u), s.width, StrokeCap.Round)
    drawLine(c, Offset(8f * u, 16f * u), Offset(8.2f * u, 16f * u), s.width, StrokeCap.Round)
}

private fun DrawScope.drawSaveFailed(u: Float, c: Color, s: Stroke) {
    drawCircle(c, 9f * u, Offset(12f * u, 12f * u), style = s)
    drawLine(c, Offset(12f * u, 7.5f * u), Offset(12f * u, 13f * u), s.width, StrokeCap.Round)
    drawLine(c, Offset(12f * u, 16.2f * u), Offset(12f * u, 16.4f * u), s.width, StrokeCap.Round)
}

private fun DrawScope.drawNoSound(u: Float, c: Color, s: Stroke) {
    val note = Path().apply {
        moveTo(9f * u, 17.5f * u); lineTo(9f * u, 6.5f * u); lineTo(18.5f * u, 4.5f * u); lineTo(18.5f * u, 15.5f * u)
    }
    drawPath(note, c, style = s)
    drawCircle(c, 2.3f * u, Offset(6.7f * u, 17.5f * u), style = s)
    drawCircle(c, 2.3f * u, Offset(16.2f * u, 15.5f * u), style = s)
    drawLine(c, Offset(3.5f * u, 3.5f * u), Offset(20.5f * u, 20.5f * u), s.width, StrokeCap.Round)
}

private fun DrawScope.drawDamagedFile(u: Float, c: Color, s: Stroke) {
    val page = Path().apply {
        moveTo(6f * u, 3.5f * u); lineTo(14f * u, 3.5f * u); lineTo(18.5f * u, 8f * u)
        lineTo(18.5f * u, 20.5f * u); lineTo(6f * u, 20.5f * u); close()
    }
    drawPath(page, c, style = s)
    val crack = Path().apply {
        moveTo(12f * u, 8.5f * u)
        lineTo(10f * u, 12.2f * u)
        lineTo(13.8f * u, 14f * u)
        lineTo(11.6f * u, 17.8f * u)
    }
    drawPath(crack, c, style = s)
}
