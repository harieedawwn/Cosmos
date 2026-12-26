package tech.idct.clipra.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.first
import tech.idct.clipra.BuildConfig
import tech.idct.clipra.core.designsystem.adaptive.WindowGround
import tech.idct.clipra.core.designsystem.gallery.DesignSystemGallery
import tech.idct.clipra.core.designsystem.motion.rememberScreenMotion
import tech.idct.clipra.core.designsystem.placeholder.Board
import tech.idct.clipra.core.designsystem.placeholder.BoardPlaceholder
import tech.idct.clipra.core.engine.export.ExportState
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Layout
import tech.idct.clipra.core.model.edit.takesFilters
import tech.idct.clipra.feature.audio.AudioActionsNavigation
import tech.idct.clipra.feature.audio.AudioInspectorPanel
import tech.idct.clipra.feature.audio.AudioRoute
import tech.idct.clipra.feature.audio.audioScreens
import tech.idct.clipra.feature.captions.CaptionsEditRoute
import tech.idct.clipra.feature.captions.CaptionsInspectorPanel
import tech.idct.clipra.feature.captions.CaptionsNavigationActions
import tech.idct.clipra.feature.captions.CaptionsSetupRoute
import tech.idct.clipra.feature.captions.CaptionsTranscriptPanel
import tech.idct.clipra.feature.captions.EditByTextPanel
import tech.idct.clipra.feature.captions.TranscriptRoute
import tech.idct.clipra.feature.captions.captionsScreens
import tech.idct.clipra.feature.editor.EditorActions
import tech.idct.clipra.feature.editor.EditorRoute
import tech.idct.clipra.feature.editor.EditorTool
import tech.idct.clipra.feature.editor.LayersRoute
import tech.idct.clipra.feature.editor.ToolTarget
import tech.idct.clipra.feature.editor.editorScreens
import tech.idct.clipra.feature.editor.findMissingMediaInEditor
import tech.idct.clipra.feature.editor.tablet.TabletPanel
import tech.idct.clipra.feature.editor.tablet.TabletPanels
import tech.idct.clipra.feature.effects.ColorRoute
import tech.idct.clipra.feature.effects.CutoutRoute
import tech.idct.clipra.feature.effects.EffectStackPanel
import tech.idct.clipra.feature.effects.EffectStackRoute
import tech.idct.clipra.feature.effects.EffectsActions
import tech.idct.clipra.feature.effects.FiltersLibraryPanel
import tech.idct.clipra.feature.effects.FiltersRoute
import tech.idct.clipra.feature.effects.MasksRoute
import tech.idct.clipra.feature.effects.ReframeRoute
import tech.idct.clipra.feature.effects.TransitionsRoute
import tech.idct.clipra.feature.effects.effectsScreens
import tech.idct.clipra.feature.effects.filters.filterName
import tech.idct.clipra.feature.effects.transitions.transitionName
import tech.idct.clipra.feature.export.ExportActions
import tech.idct.clipra.feature.export.ExportDoneRoute
import tech.idct.clipra.feature.export.ExportProgressRoute
import tech.idct.clipra.feature.export.ExportRoute
import tech.idct.clipra.feature.export.exportScreens
import tech.idct.clipra.feature.home.HomeActions
import tech.idct.clipra.feature.home.MainRoute
import tech.idct.clipra.feature.home.NewProjectActions
import tech.idct.clipra.feature.home.NewProjectRoute
import tech.idct.clipra.feature.home.homeScreens
import tech.idct.clipra.feature.models.ModelsNavigationActions
import tech.idct.clipra.feature.models.ModelsRoute
import tech.idct.clipra.feature.models.modelsScreens
import tech.idct.clipra.feature.settings.LicenseRoute
import tech.idct.clipra.feature.settings.LicensesRoute
import tech.idct.clipra.feature.settings.MyCosmosRoute
import tech.idct.clipra.feature.settings.SettingsNavigationActions
import tech.idct.clipra.feature.settings.SettingsRoute
import tech.idct.clipra.feature.settings.settingsScreens
import tech.idct.clipra.feature.text.TextInspectorPanel
import tech.idct.clipra.feature.text.TextLibraryPanel
import tech.idct.clipra.feature.text.TextNavigationActions
import tech.idct.clipra.feature.text.TextRoute
import tech.idct.clipra.feature.text.textScreens

/**
 * A share from another app (#338): its [links], in their order. [serial] counts the shares, so
 * the same items shared again open again.
 */
data class Share(val links: List<String>, val serial: Int)

/**
 * Connects the destinations of every feature module; feature modules don't know each other.
 * Every start opens the projects, the first one too: there is no welcome screen.
 */
@Composable
fun ClipraNavHost(
    navController: NavHostController = rememberNavController(),
    /** Changes each time the export notification is tapped. */
    openExport: Int = 0,
    /** The export as it stands, read when the notification is tapped. */
    exportState: () -> ExportState,
    /** The last share from another app, which opens New project with its items (#338). */
    share: Share? = null,
    /** Back from a share's New project: the share is not taken. */
    onLeaveShare: () -> Unit = { navController.popBackStack() },
    /** Holding the logo on Home; null in a build without notes. */
    onFeedback: (() -> Unit)? = null,
    /** A light sheet lies over the screens. */
    covered: Boolean = false,
) {
    LaunchedEffect(openExport) {
        if (openExport > 0) navController.openExport(exportState())
    }
    LaunchedEffect(share) {
        if (share == null) return@LaunchedEffect
        navController.currentBackStackEntryFlow.first { it.destination.hasRoute<MainRoute>() }
        navController.navigate(NewProjectRoute(shared = share.links))
    }
    val screen: @Composable (Board) -> Unit = { board ->
        BoardPlaceholder(
            board = board,
            links = placeholderLinks(board, debug = BuildConfig.DEBUG),
            onOpen = { target -> navController.navigate(target.route) },
            onBack = if (navController.previousBackStackEntry != null) {
                { navController.popBackStack() }
            } else {
                null
            },
        )
    }
    val current by navController.currentBackStackEntryAsState()
    val destination = current?.destination
    WindowGround(
        porcelain = covered || destination == null ||
            onPorcelain.any { destination.hasRoute(it) },
    )
    val motion = rememberScreenMotion()
    NavHost(
        navController = navController,
        startDestination = MainRoute,
        // Every way from screen to screen, set here and nowhere else: what is left out falls back
        // to the library's own, which shrinks a screen left by the back gesture.
        enterTransition = { motion.enter() },
        exitTransition = { motion.exit() },
        popEnterTransition = { motion.popEnter() },
        popExitTransition = { motion.popExit() },
        predictivePopEnterTransition = { motion.popEnter() },
        predictivePopExitTransition = { motion.gestureExit() },
        sizeTransform = { null },
    ) {
        homeScreens(
            homeActions(navController, onFeedback),
            NewProjectActions(
                onBack = { navController.popBackStack() },
                // Back from the editor returns to Home, not to New project.
                onCreated = { id, textClipId ->
                    navController.navigate(EditorRoute(id, mode = EditorRoute.EDIT)) {
                        popUpTo<NewProjectRoute> { inclusive = true }
                    }
                    if (textClipId != null) navController.navigate(TextRoute(id, textClipId))
                },
                onCreatedToImport = { id ->
                    navController.navigate(
                        EditorRoute(id, pickMedia = true, mode = EditorRoute.EDIT),
                    )
                },
                onCreatedToCaptions = { id ->
                    val editor = EditorRoute(
                        id,
                        pickMedia = true,
                        autoCaptions = true,
                        mode = EditorRoute.EDIT,
                    )
                    navController.navigate(editor) {
                        popUpTo<NewProjectRoute> { inclusive = true }
                    }
                },
                onCreatedInEffect = { id ->
                    navController.navigate(EditorRoute(id, mode = EditorRoute.EFFECT)) {
                        popUpTo<NewProjectRoute> { inclusive = true }
                    }
                },
                // The shared items go into the new project (#338); Back from the editor
                // returns to Home, as for any new project.
                onCreatedWithShared = { id, shared ->
                    val editor = EditorRoute(id, shared = shared, mode = EditorRoute.EDIT)
                    navController.navigate(editor) {
                        popUpTo<NewProjectRoute> { inclusive = true }
                    }
                },
                onLeaveShare = onLeaveShare,
            ),
        )
        editorScreens(
            screen,
            EditorActions(
                onClose = { navController.popBackStack() },
                onExport = { id, playheadUs ->
                    navController.navigate(ExportRoute(id, playheadUs))
                },
                onTool = { tool, target -> navController.navigate(toolRoute(tool, target)) },
                effectName = { filterName(it) },
                transitionName = { transitionName(it) },
                tabletPanels = tabletPanels,
            ),
        )
        effectsScreens(
            screen,
            EffectsActions(
                onDone = { navController.popBackStack() },
                // The copy opens in place of the project it came from; Back goes Home.
                onReframed = { id ->
                    navController.navigate(EditorRoute(id)) {
                        popUpTo<EditorRoute> { inclusive = true }
                    }
                },
            ),
        )
        textScreens(screen, TextNavigationActions(onDone = { navController.popBackStack() }))
        captionsScreens(
            screen,
            CaptionsNavigationActions(
                onBack = { navController.popBackStack() },
                // Back from the captions returns to the editor, not to the setup. Made again
                // from the Captions screen (#181), they go back to it.
                onTranscribed = { id ->
                    if (!navController.popBackStack<CaptionsEditRoute>(inclusive = false)) {
                        navController.navigate(CaptionsEditRoute(id)) {
                            popUpTo<CaptionsSetupRoute> { inclusive = true }
                        }
                    }
                },
                onEditByText = { id -> navController.navigate(TranscriptRoute(id)) },
                onAutoCaptions = { id ->
                    navController.navigate(CaptionsSetupRoute(id)) {
                        popUpTo<TranscriptRoute> { inclusive = true }
                    }
                },
            ),
        )
        audioScreens(screen, AudioActionsNavigation(onDone = { navController.popBackStack() }))
        exportScreens(
            screen,
            ExportActions(
                onBack = { navController.popBackStack() },
                onStarted = { id ->
                    navController.navigate(ExportProgressRoute(id)) {
                        popUpTo<ExportRoute> { inclusive = true }
                    }
                },
                onKeepEditing = {
                    if (!navController.popBackStack<EditorRoute>(
                            inclusive = false,
                        )
                    ) {
                        navController.popBackStack()
                    }
                },
                onDone = {
                    navController.navigate(ExportDoneRoute) {
                        popUpTo<ExportProgressRoute> { inclusive = true }
                    }
                },
                // Find files for the clips an export would leave out (#212), in the editor.
                onFindMissing = {
                    if (!navController.findMissingMediaInEditor()) navController.popBackStack()
                },
            ),
        )
        modelsScreens(
            screen,
            ModelsNavigationActions(onBack = { navController.popBackStack() }),
        )
        settingsScreens(
            SettingsNavigationActions(
                onBack = { navController.popBackStack() },
                onMine = { navController.navigate(MyCosmosRoute) },
                transitionName = { transitionName(it) },
                onModels = { navController.navigate(ModelsRoute) },
                onLicenses = { navController.navigate(LicensesRoute) },
                onLicense = { component ->
                    component.file?.let { navController.navigate(LicenseRoute(component.name, it)) }
                },
            ),
        )
        composable<BoardIndexRoute> {
            BoardIndex(
                boards = AllBoards.phone + AppBoards.designSystem,
                onOpen = { navController.navigate(it.route) },
                onBack = { navController.popBackStack() },
            )
        }
        composable<DesignSystemRoute> {
            DesignSystemGallery(onBack = { navController.popBackStack() })
        }
    }
}

/** Where Home's buttons lead (#339), through [navController]. */
internal fun homeActions(
    navController: NavController,
    onFeedback: (() -> Unit)? = null,
): HomeActions = HomeActions(
    onNewProject = { navController.navigate(NewProjectRoute()) },
    onNewEffect = { navController.navigate(NewProjectRoute(effect = true)) },
    onOpenProject = { navController.navigate(EditorRoute(it)) },
    // A new project, its media, then Auto captions (#231).
    onAutoCaptions = { navController.navigate(NewProjectRoute(captions = true)) },
    onTextCard = { navController.navigate(NewProjectRoute(textCard = true)) },
    onMosaic = {
        navController.navigate(NewProjectRoute(layout = Layout.Grid2x2.name))
    },
    onModels = { navController.navigate(ModelsRoute) },
    onSettings = { navController.navigate(SettingsRoute) },
    onScreenIndex = if (BuildConfig.DEBUG) {
        { navController.navigate(BoardIndexRoute) }
    } else {
        null
    },
    // An imported project's media is on another device until found here (#339).
    onOpenImportedProject = {
        navController.navigate(EditorRoute(it, findMissing = true))
    },
    onFeedback = onFeedback,
)

/**
 * A tap on the export notification (#431). The tap itself brings Clipra to the front; an export
 * screen opens only for an export there is to show, as [state] says.
 *
 * - With none ([ExportState.Idle]: the video was seen already, or Android ended Clipra since),
 *   an open Saved screen comes to the front. Without one the app stays where it is: the
 *   progress screen has nothing to show then.
 * - A new progress screen takes the place of an open one. A Saved screen stays below it with its
 *   own video, which the export's state no longer holds.
 */
internal fun NavController.openExport(state: ExportState) {
    if (state == ExportState.Idle) {
        popBackStack<ExportDoneRoute>(inclusive = false)
        return
    }
    navigate(ExportProgressRoute()) { popUpTo<ExportProgressRoute> { inclusive = true } }
}

/** The screens on home's light ground; the others lie on the dark bench. */
private val onPorcelain = listOf(
    MainRoute::class,
    NewProjectRoute::class,
    ModelsRoute::class,
    ExportRoute::class,
    ExportProgressRoute::class,
    ExportDoneRoute::class,
    SettingsRoute::class,
    MyCosmosRoute::class,
    LicensesRoute::class,
    LicenseRoute::class,
)

/**
 * The feature panels the tablet editor hosts (#70): Text's library on its rail place and its
 * inspector for text clips; the Filters library on Effects, with the effect stack for the clip;
 * on the editor's own Audio place, the Audio inspector for a clip with sound; and on Captions the
 * transcript, with the captions' look and Transcribe beside it.
 */
private val tabletPanels = TabletPanels(
    library = { tool ->
        when (tool) {
            EditorTool.Text -> textLibrary
            EditorTool.Filters -> filtersLibrary
            EditorTool.Captions -> captionsLibrary
            EditorTool.Transcript -> editByText
            else -> null
        }
    },
    wide = { tool -> tool == EditorTool.Transcript },
    inspector = { place, clip ->
        when {
            place == EditorTool.Captions -> captionsInspector

            clip == null -> null

            clip.type == ClipType.Text || clip.type == ClipType.TextCard -> textInspector

            place == EditorTool.Filters && clip.takesFilters() -> effectStack

            place == EditorTool.Audio &&
                (clip.type == ClipType.Audio || clip.type == ClipType.Video) -> audioInspector

            else -> null
        }
    },
)

private val textLibrary: TabletPanel = { scope, modifier ->
    TextLibraryPanel(scope.clipId, scope.playheadUs, scope.onSelect, modifier)
}

private val textInspector: TabletPanel = { scope, modifier ->
    scope.clipId?.let { TextInspectorPanel(it, modifier) }
}

private val filtersLibrary: TabletPanel = { scope, modifier ->
    FiltersLibraryPanel(scope.clipId, scope.playheadUs, modifier)
}

private val effectStack: TabletPanel = { scope, modifier ->
    scope.clipId?.let { EffectStackPanel(it, modifier) }
}

private val audioInspector: TabletPanel = { scope, modifier ->
    scope.clipId?.let { AudioInspectorPanel(it, modifier) }
}

private val captionsLibrary: TabletPanel = { scope, modifier ->
    CaptionsTranscriptPanel(
        playheadUs = scope.playheadUs,
        onSeek = scope.onSeek,
        onEditByText = { scope.onOpen(EditorTool.Transcript) },
        onAutoCaptions = { scope.onOpen(EditorTool.Captions) },
        modifier = modifier,
    )
}

private val captionsInspector: TabletPanel = { _, modifier -> CaptionsInspectorPanel(modifier) }

private val editByText: TabletPanel = { scope, modifier ->
    EditByTextPanel(
        onMarks = scope.onMarks,
        onDone = { scope.onOpen(EditorTool.Captions) },
        onAutoCaptions = { scope.onOpen(EditorTool.Captions) },
        modifier = modifier,
    )
}

/**
 * The screen each editor tool opens. Layer, Speed, Animate and Stabilize open as panels inside
 * the editor and never come here; they map to the layers screen only to keep the `when` whole.
 */
private fun toolRoute(tool: EditorTool, target: ToolTarget): Any = when (tool) {
    EditorTool.Audio -> AudioRoute(target.projectId, target.clipId, target.playheadUs)
    EditorTool.Text -> TextRoute(target.projectId, target.clipId, target.playheadUs)
    EditorTool.Filters -> FiltersRoute(target.projectId, target.clipId, target.playheadUs)
    EditorTool.Transitions -> TransitionsRoute(target.projectId, target.clipId, target.playheadUs)
    EditorTool.Captions -> CaptionsSetupRoute(target.projectId)
    EditorTool.CaptionsEdit -> CaptionsEditRoute(target.projectId)
    EditorTool.Transcript -> TranscriptRoute(target.projectId)
    EditorTool.Color -> ColorRoute(target.projectId, target.clipId, target.playheadUs)
    EditorTool.Cutout -> CutoutRoute(target.projectId, target.clipId, target.playheadUs)
    EditorTool.Reframe -> ReframeRoute(target.projectId, target.playheadUs)
    EditorTool.Masks -> MasksRoute(target.projectId, target.clipId, target.playheadUs)
    EditorTool.Effects -> EffectStackRoute(target.projectId, target.clipId!!, target.playheadUs)
    EditorTool.Layer, EditorTool.Speed, EditorTool.Animate, EditorTool.Stabilize -> LayersRoute
}
