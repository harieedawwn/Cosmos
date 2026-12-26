package tech.idct.clipra.core.designsystem.component

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.R

/** A place with nothing in it yet: what is so, and the one thing to do about it. */
@Composable
fun EmptyState(text: String, action: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = text,
            style = ClipraTheme.typography.body,
            color = ClipraTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        TextAction(text = action, onClick = onAction, modifier = Modifier.testTag("empty-action"))
    }
}

/**
 * Something that could not be done: what happened and what is still safe, in plain words, and
 * the one way on. With no [action] of its own the only button closes it.
 */
@Composable
fun CalmDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    val close = stringResource(R.string.designsystem_close)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    if (action != null) onAction()
                },
                modifier = Modifier.testTag("calm-action"),
            ) { Text(action ?: close) }
        },
        dismissButton = if (action == null) {
            null
        } else {
            { TextButton(onClick = onDismiss) { Text(close) } }
        },
    )
}

/** The system's own page for making room on the phone. */
fun Context.openStorageSettings() {
    val storage = Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
    runCatching { startActivity(storage.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
