package tech.idct.clipra.feature.home

import tech.idct.clipra.core.data.project.ProjectSummary

/** Where Home's buttons lead; the app connects them to the other features. */
class HomeActions(
    val onNewProject: () -> Unit,
    val onOpenProject: (String) -> Unit,
    val onAutoCaptions: () -> Unit,
    val onTextCard: () -> Unit,
    val onMosaic: () -> Unit,
    val onModels: () -> Unit,
    val onSettings: () -> Unit,
    /** Debug builds only: the screen index. */
    val onScreenIndex: (() -> Unit)? = null,
    /** A project just imported from a file (#339): the editor, on finding its media. */
    val onOpenImportedProject: (String) -> Unit = onOpenProject,
    /** The violet panel: a new project that opens in the Effect mode. */
    val onNewEffect: () -> Unit = onNewProject,
)

/** What the on-device AI card says; the AI models issue (#43) supplies the real status. */
data class AiStatus(val ready: Boolean, val summary: String)

/** The project menu's actions on Home, and Import project beside the projects. */
class ProjectActions(
    val onRename: (ProjectSummary) -> Unit,
    val onDuplicate: (ProjectSummary) -> Unit,
    val onDelete: (ProjectSummary) -> Unit,
    /** Saves the project's file to Download/Cosmos (#339). */
    val onSaveFile: (ProjectSummary) -> Unit = {},
    /** Picks a project file to import (#339). */
    val onImport: () -> Unit = {},
)
