package tech.idct.clipra.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.data.project.ProjectSummary
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.component.IconAction
import tech.idct.clipra.core.designsystem.component.TextAction
import tech.idct.clipra.core.designsystem.feel.pressScale
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.designsystem.theme.cosmosColors
import tech.idct.clipra.core.designsystem.R as DesignR

/**
 * The phone's home (docs/ref/ui-1): porcelain, two folds of silk that start a video or a motion
 * piece, and the projects. Everything rarer is behind the sliders at the top.
 */
@Composable
fun HomeScreen(
    recent: List<ProjectSummary>?,
    nowMillis: Long,
    actions: HomeActions,
    projectActions: ProjectActions,
    modifier: Modifier = Modifier,
) = ClipraTheme(porcelain = true) {
    var all by rememberSaveable { mutableStateOf(false) }
    val projects = recent.orEmpty()
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ClipraTheme.colors.background)
            .testTag("screen:Main"),
    ) {
        // On its side, the two panels lie next to each other and more projects fit in a row.
        val wide = maxWidth >= WIDE.dp
        val half: LazyGridItemSpanScope.() -> GridItemSpan =
            { GridItemSpan(if (wide) maxLineSpan / 2 else maxLineSpan) }
        val videoHeight = if (wide) EFFECT_HEIGHT else VIDEO_HEIGHT
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (wide) 4 else 2),
            modifier = Modifier
                .fillMaxSize()
                .testTag("home"),
            contentPadding = PaddingValues(
                start = 20.dp + insets.calculateStartPadding(direction),
                end = 20.dp + insets.calculateEndPadding(direction),
                top = 4.dp + insets.calculateTopPadding(),
                bottom = 24.dp + insets.calculateBottomPadding(),
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            fullWidth { Brand(actions, projectActions.onImport) }
            item(span = half) {
                SilkPanel(
                    CosmosMode.Edit,
                    videoHeight.dp,
                    actions.onNewProject,
                    Modifier.testTag("new-project"),
                ) {
                    NewVideo(plus = !wide)
                }
            }
            item(span = half) {
                SilkPanel(
                    CosmosMode.Effect,
                    EFFECT_HEIGHT.dp,
                    actions.onNewEffect,
                    Modifier.testTag("new-effect"),
                ) {
                    NewEffect()
                }
            }
            if (recent != null) {
                fullWidth { ProjectsHeader(projects.size > FEW && !all) { all = true } }
            }
            if (recent != null && projects.isEmpty()) {
                fullWidth {
                    Text(
                        text = stringResource(R.string.home_recent_empty),
                        style = ClipraTheme.typography.body,
                        color = ClipraTheme.colors.textSecondary,
                    )
                }
            }
            items(if (all) projects else projects.take(FEW), key = { it.id }) { project ->
                ProjectCard(
                    project = project,
                    nowMillis = nowMillis,
                    onOpen = { actions.onOpenProject(project.id) },
                    actions = projectActions,
                )
            }
        }
    }
}

/** How many projects show before "All" is tapped. */
private const val FEW = 6

/** The panels' heights, and the width from which they share a row, in dp (docs/DESIGN.md). */
private const val VIDEO_HEIGHT = 148
internal const val EFFECT_HEIGHT = 84
private const val WIDE = 600

private fun LazyGridScope.fullWidth(content: @Composable () -> Unit) =
    item(span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
private fun Brand(actions: HomeActions, onImport: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(
            painter = painterResource(DesignR.drawable.cosmos_logo),
            contentDescription = null,
            modifier = Modifier.size(32.dp),
        )
        Text(
            text = stringResource(R.string.home_brand),
            style = ClipraTheme.typography.brand,
            color = ClipraTheme.colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        MoreMenu(actions, onImport)
    }
}

/** One line of the menu; a line in [MoreMenu]'s list is all a new one takes. */
private class MenuLine(val id: String, val label: Int, val icon: Int, val run: () -> Unit)

/** What is not needed to start: other ways to begin, the models and the settings. */
@Composable
private fun MoreMenu(actions: HomeActions, onImport: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val lines = listOfNotNull(
        MenuLine(
            "captions",
            R.string.home_quick_captions,
            ClipraIcons.Captions,
            actions.onAutoCaptions,
        ),
        MenuLine("text", R.string.home_quick_text, ClipraIcons.Text, actions.onTextCard),
        MenuLine("mosaic", R.string.home_quick_mosaic, ClipraIcons.Mosaic, actions.onMosaic),
        MenuLine("import", R.string.home_import, ClipraIcons.Projects, onImport),
        MenuLine("models", R.string.home_nav_models, ClipraIcons.OnDevice, actions.onModels),
        MenuLine("settings", R.string.home_nav_settings, ClipraIcons.Settings, actions.onSettings),
        actions.onScreenIndex?.let {
            MenuLine("screens", R.string.home_screen_index, ClipraIcons.Layers, it)
        },
    )
    Box {
        IconAction(
            icon = ClipraIcons.Settings,
            contentDescription = stringResource(R.string.home_more),
            onClick = { open = true },
            modifier = Modifier.testTag("home-more"),
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = ClipraTheme.shapes.card,
            containerColor = ClipraTheme.colors.surface,
        ) {
            lines.forEach { line ->
                DropdownMenuItem(
                    text = {
                        Text(stringResource(line.label), style = ClipraTheme.typography.body)
                    },
                    leadingIcon = { ClipraIcon(line.icon, contentDescription = null) },
                    onClick = {
                        open = false
                        line.run()
                    },
                    modifier = Modifier.testTag("menu:${line.id}"),
                )
            }
        }
    }
}

/** A fold of silk that is a button. */
@Composable
internal fun SilkPanel(
    mode: CosmosMode,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = source,
        shape = ClipraTheme.shapes.silk,
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(source)
            .semantics { role = Role.Button },
    ) {
        Box(modifier = Modifier.heightIn(min = height)) {
            Image(
                painter = painterResource(mode.silk),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            content()
        }
    }
}

@Composable
internal fun BoxScope.NewVideo(plus: Boolean) {
    val colors = ClipraTheme.colors
    val ink = cosmosColors(CosmosMode.Edit, porcelain = false).onAccent
    Column(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        if (plus) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.background),
                contentAlignment = Alignment.Center,
            ) {
                ClipraIcon(ClipraIcons.Add, contentDescription = null, tint = colors.textPrimary)
            }
            Spacer(Modifier.size(24.dp))
        }
        Text(
            text = stringResource(R.string.home_new_video),
            style = ClipraTheme.typography.screenTitle,
            color = ink,
        )
        Text(
            text = stringResource(R.string.home_new_video_detail),
            style = ClipraTheme.typography.chip,
            color = ink,
        )
    }
}

@Composable
internal fun BoxScope.NewEffect() {
    Column(
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Text(
            text = stringResource(R.string.home_new_effect),
            style = ClipraTheme.typography.sectionTitle,
            color = Color.White,
            textAlign = TextAlign.End,
        )
        Text(
            text = stringResource(R.string.home_new_effect_detail),
            style = ClipraTheme.typography.chip,
            color = Color.White,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun ProjectsHeader(more: Boolean, onAll: () -> Unit) {
    Row(
        modifier = Modifier
            .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.home_title_main),
            style = ClipraTheme.typography.sectionTitle,
            color = ClipraTheme.colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        if (more) {
            TextAction(
                text = stringResource(R.string.home_all),
                onClick = onAll,
                modifier = Modifier.testTag("all-projects"),
            )
        }
    }
}
