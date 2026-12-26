package tech.idct.clipra.feature.home

import android.database.sqlite.SQLiteFullException
import android.system.ErrnoException
import android.system.OsConstants
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import tech.idct.clipra.core.designsystem.component.CalmDialog
import tech.idct.clipra.core.designsystem.component.openStorageSettings
import tech.idct.clipra.core.model.ProjectJson

/** What Home and New project could not do; each has one way on ([HomeProblemDialog]). */
sealed interface HomeProblem {
    data object SaveFailed : HomeProblem

    /** The picked file isn't a project Cosmos can read. */
    data object ImportFailed : HomeProblem

    /** The project is from a newer Cosmos. */
    data object Newer : HomeProblem

    /** The project's own document is gone or damaged. */
    data object OpenFailed : HomeProblem

    /** The phone has no room left. */
    data object NoSpace : HomeProblem

    /** A change to the projects couldn't be written, for another reason. */
    data object NotDone : HomeProblem
}

/** [error] as the user can act on it, or [otherwise] when it is neither age nor space. */
internal fun problemOf(error: Throwable, otherwise: HomeProblem): HomeProblem {
    val causes = generateSequence(error) { it.cause }.take(MAX_CAUSES).toList()
    return when {
        causes.any { it is ProjectJson.NewerVersionException } -> HomeProblem.Newer
        causes.any(::isNoSpace) -> HomeProblem.NoSpace
        else -> otherwise
    }
}

private fun isNoSpace(error: Throwable): Boolean = error is SQLiteFullException ||
    (error as? ErrnoException)?.errno == OsConstants.ENOSPC ||
    error.message.orEmpty().let { "ENOSPC" in it || "No space left" in it }

private const val MAX_CAUSES = 8

/** [problem] in plain words. [onRetry] does again what failed, or picks another file. */
@Composable
internal fun HomeProblemDialog(problem: HomeProblem, onRetry: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val (title, body) = when (problem) {
        HomeProblem.SaveFailed -> R.string.home_file_save_failed to R.string.home_still_safe
        HomeProblem.ImportFailed -> R.string.home_import_failed to R.string.home_import_failed_body
        HomeProblem.Newer -> R.string.home_import_newer to R.string.home_import_newer_body
        HomeProblem.OpenFailed -> R.string.home_open_failed to R.string.home_open_failed_body
        HomeProblem.NoSpace -> R.string.home_no_space to R.string.home_no_space_body
        HomeProblem.NotDone -> R.string.home_not_done to R.string.home_still_safe
    }
    val action = when (problem) {
        HomeProblem.SaveFailed, HomeProblem.NotDone -> R.string.home_try_again
        HomeProblem.ImportFailed -> R.string.home_import_other
        HomeProblem.NoSpace -> R.string.home_open_storage
        HomeProblem.Newer, HomeProblem.OpenFailed -> null
    }
    CalmDialog(
        title = stringResource(title),
        body = stringResource(body),
        onDismiss = onDismiss,
        action = action?.let { stringResource(it) },
        onAction = if (problem == HomeProblem.NoSpace) context::openStorageSettings else onRetry,
    )
}
