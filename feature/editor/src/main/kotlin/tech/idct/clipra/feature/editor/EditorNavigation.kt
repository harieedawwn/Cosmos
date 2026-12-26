package tech.idct.clipra.feature.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import tech.idct.clipra.core.designsystem.placeholder.Board
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.feature.editor.tablet.TabletPanels

/**
 * The editor for [projectId]; null opens the placeholder board (debug screen index). With
 * [pickMedia] it opens on the photo picker, and with [autoCaptions] too, Auto captions follows
 * once the media picked there brings sound (Home's "Auto captions", #231). With [findMissing]
 * the Missing media sheet opens once, when media is missing: a project imported from a file
 * (#339), whose media is on another device until it is found here. [shared] are the links
 * another app shared to Clipra (#338), imported once as the editor opens. [mode] is the mode it
 * opens in: "edit", "effect" or as the user set it ([modeOf]); the switch at the top changes it from there.
 */
@Serializable
data class EditorRoute(
    val projectId: String? = null,
    val pickMedia: Boolean = false,
    val autoCaptions: Boolean = false,
    val findMissing: Boolean = false,
    val shared: List<String> = emptyList(),
    val mode: String = MINE,
) {
    companion object {
        const val EDIT = "edit"
        const val EFFECT = "effect"

        /** As the user likes to open projects. */
        const val MINE = "mine"

        /** Null leaves it to the user's settings. */
        internal fun modeOf(mode: String): CosmosMode? = when (mode) {
            EFFECT -> CosmosMode.Effect
            EDIT -> CosmosMode.Edit
            else -> null
        }
    }
}

@Serializable
data object LayersRoute

/**
 * The boards this module builds, from design/README.md ("Start and edit").
 */
object EditorBoards {
    val editor = Board(id = "Editor", title = R.string.editor_title_editor, route = EditorRoute())
    val layers = Board(id = "Layers", title = R.string.editor_title_layers, route = LayersRoute)

    val all = listOf(editor, layers)
}

/**
 * What a tool screen opens on: the project (shared through `OpenProjects`), the clip it works
 * on, if any, and the playhead.
 */
data class ToolTarget(val projectId: String, val clipId: String?, val playheadUs: Long)

/** Where the editor leads; the app connects it to the other features. */
class EditorActions(
    val onClose: () -> Unit,
    /** Export, with where the playhead is: the cover's frame (#59). */
    val onExport: (projectId: String, playheadUs: Long) -> Unit,
    val onTool: (EditorTool, ToolTarget) -> Unit,
    /** An effect's name for the tablet inspector (#69), as the Effects screens call it. */
    val effectName: @Composable (type: String) -> String = { it },
    val transitionName: @Composable (type: String) -> String = { it },
    /** The feature panels the tablet editor hosts (#70). */
    val tabletPanels: TabletPanels = TabletPanels(),
)

/** Registers this module's destinations. [screen] draws a board until its real screen is built. */
fun NavGraphBuilder.editorScreens(screen: @Composable (Board) -> Unit, actions: EditorActions) {
    composable<EditorRoute> { entry ->
        val route = entry.toRoute<EditorRoute>()
        if (route.projectId == null) {
            screen(EditorBoards.editor)
        } else {
            val saved = entry.savedStateHandle
            // The route asks once: the sheet shown, the saved state says no more.
            val findMissing by saved.getStateFlow(FIND_MISSING, route.findMissing)
                .collectAsStateWithLifecycle()
            EditorRoute(
                actions,
                pickMedia = route.pickMedia,
                autoCaptions = route.autoCaptions,
                findMissing = findMissing,
                onFindMissingShown = { saved[FIND_MISSING] = false },
                shared = route.shared,
                startMode = EditorRoute.modeOf(route.mode),
            )
        }
    }
    composable<LayersRoute> { screen(EditorBoards.layers) }
}

/**
 * Goes back to the editor below and opens its Missing media sheet there (#212, #216): Export's
 * Find files, for the clips an export would leave out. False when there is no editor below.
 */
fun NavController.findMissingMediaInEditor(): Boolean {
    val editor = runCatching { getBackStackEntry<EditorRoute>() }.getOrNull() ?: return false
    editor.savedStateHandle[FIND_MISSING] = true
    return popBackStack<EditorRoute>(inclusive = false)
}

/** The editor's saved state key for [findMissingMediaInEditor]. */
private const val FIND_MISSING = "findMissingMedia"
