package tech.idct.clipra.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import tech.idct.clipra.core.designsystem.feel.pressScale
import tech.idct.clipra.core.designsystem.theme.ClipraDimens

/**
 * A round button drawn [drawn] dp high that a finger can hit on 44: what is around it belongs to
 * it. [label] is for a screen reader; null when [content] says it in words.
 */
@Composable
fun SmallAction(
    onClick: () -> Unit,
    color: Color,
    drawn: Dp,
    modifier: Modifier = Modifier,
    label: String? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .defaultMinSize(ClipraDimens.CompactTouch, ClipraDimens.CompactTouch)
            .clickable(source, indication = null, enabled, role = Role.Button, onClick = onClick)
            .then(
                if (label == null) Modifier else Modifier.semantics { contentDescription = label },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .pressScale(source)
                .alpha(if (enabled) 1f else 0.4f)
                .defaultMinSize(drawn, drawn)
                .background(color, CircleShape),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}
