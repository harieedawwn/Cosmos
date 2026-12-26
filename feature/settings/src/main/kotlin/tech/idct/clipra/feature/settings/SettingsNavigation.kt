package tech.idct.clipra.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ReadableWidth

@Serializable
data object SettingsRoute

/** Cosmos của tôi: how the user has the app. */
@Serializable
data object MyCosmosRoute

@Serializable
data object LicensesRoute

/** One license text: [file] in the app's assets, under [title]. */
@Serializable
data class LicenseRoute(val title: String, val file: String)

/** Where the settings screens lead; the app connects them. */
class SettingsNavigationActions(
    val onBack: () -> Unit,
    val onModels: () -> Unit,
    val onLicenses: () -> Unit,
    val onLicense: (OpenSourceComponent) -> Unit,
    val onMine: () -> Unit = {},
    /** A transition's name, as its own screen calls it. */
    val transitionName: @Composable (type: String) -> String = { it },
)

/** Registers Settings and the open-source licenses. */
fun NavGraphBuilder.settingsScreens(actions: SettingsNavigationActions) {
    composable<SettingsRoute> { SettingsDestination(actions) }
    composable<MyCosmosRoute> { MyCosmosDestination(actions) }
    composable<LicensesRoute> {
        SettingsGround {
            LicensesScreen(onBack = actions.onBack, onLicense = actions.onLicense)
        }
    }
    composable<LicenseRoute> { entry ->
        val route = entry.toRoute<LicenseRoute>()
        SettingsGround {
            LicenseTextScreen(title = route.title, file = route.file, onBack = actions.onBack)
        }
    }
}

/** Porcelain, as home, and on a tablet no wider than reads well. */
@Composable
internal fun SettingsGround(content: @Composable () -> Unit) =
    ClipraTheme(porcelain = true) { ReadableWidth(content = content) }

@Composable
internal fun SettingsDestination(
    actions: SettingsNavigationActions,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // A new composition after the activity was recreated, maybe by the system's per-app
    // language page (#337).
    LaunchedEffect(viewModel) { viewModel.readLanguage() }
    SettingsGround {
        SettingsScreen(
            state = state,
            actions = SettingsActions(
                onBack = actions.onBack,
                onExportDefaults = viewModel::setExportDefaults,
                onClearCache = viewModel::clearCache,
                onModels = actions.onModels,
                onLicenses = actions.onLicenses,
                onMine = actions.onMine,
                onLanguage = viewModel::setLanguage,
            ),
        )
    }
}
