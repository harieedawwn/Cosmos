package app.absentmotion.ui.cosmos

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.absentmotion.R
import app.absentmotion.platform.BackHandler
import app.absentmotion.ui.theme.Am
import app.absentmotion.ui.theme.CosmosMotion
import app.absentmotion.ui.theme.CosmosType

internal data class EffectAspect(val label: String, val width: Int, val height: Int, val boxW: Dp, val boxH: Dp)

internal val EffectAspects = listOf(
    EffectAspect("9:16", 1080, 1920, 26.dp, 46.dp),
    EffectAspect("16:9", 1920, 1080, 46.dp, 26.dp),
    EffectAspect("1:1", 1080, 1080, 34.dp, 34.dp),
    EffectAspect("4:5", 1080, 1350, 32.dp, 40.dp),
)

/**
 * Small sheet for creating a new Effect project: four shapes and Tạo.
 */
@Composable
internal fun NewEffectSheet(
    onDismiss: () -> Unit,
    onCreate: (width: Int, height: Int) -> Unit,
    animate: Boolean = true,
) {
    BackHandler(onBack = onDismiss)
    val light = Am.CosmosLight
    var chosen by remember { mutableStateOf(EffectAspects.first()) }
    val progress = remember { Animatable(if (animate) 0f else 1f) }
    val slidePx = with(LocalDensity.current) { 32.dp.toPx() }
    LaunchedEffect(animate) {
        if (animate) progress.animateTo(1f, CosmosMotion.silk(CosmosMotion.TrayOpenMs))
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value * 0.42f }
                .background(Color.Black)
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = CosmosMaxColumnWidth)
                .fillMaxWidth()
                .graphicsLayer {
                    val t = progress.value
                    alpha = t
                    translationY = (1f - t) * slidePx
                }
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(light.ground)
                .clickable(remember { MutableInteractionSource() }, null) {}
                .navigationBarsPadding()
                .padding(horizontal = CosmosSideMargin, vertical = 22.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.cosmos_new_effect),
                    color = light.ink,
                    style = CosmosType.Title,
                )
                Spacer(Modifier.height(22.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    EffectAspects.forEach { aspect ->
                        val active = aspect == chosen
                        val strokeColor = if (active) light.ink else light.soft.copy(alpha = 0.40f)
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.RadioButton) { chosen = aspect }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.height(50.dp), contentAlignment = Alignment.Center) {
                                Box(
                                    Modifier
                                        .size(aspect.boxW, aspect.boxH)
                                        .clip(RoundedCornerShape(5.dp))
                                        .border(if (active) 2.dp else 1.5.dp, strokeColor, RoundedCornerShape(5.dp)),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                aspect.label,
                                color = if (active) light.ink else light.soft,
                                style = CosmosType.DetailNum.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(34.dp))
                CosmosPrimaryButton(
                    label = stringResource(R.string.cosmos_create),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onCreate(chosen.width, chosen.height) },
                )
            }
        }
    }
}
