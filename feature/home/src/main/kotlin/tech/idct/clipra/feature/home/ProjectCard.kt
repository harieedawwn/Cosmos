package tech.idct.clipra.feature.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.data.project.ProjectSummary
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.icon.ClipraIcons

/** A project: its picture edge to edge, then only the name, the length and the day. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ProjectCard(
    project: ProjectSummary,
    nowMillis: Long,
    onOpen: () -> Unit,
    actions: ProjectActions,
) {
    val colors = ClipraTheme.colors
    val type = ClipraTheme.typography
    var menu by remember { mutableStateOf(false) }
    val rename = stringResource(R.string.home_menu_rename)
    val duplicate = stringResource(R.string.home_menu_duplicate)
    val saveFile = stringResource(R.string.home_menu_save_file)
    val delete = stringResource(R.string.home_menu_delete)
    Box {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onOpen, onLongClick = { menu = true })
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(rename) {
                            actions.onRename(project)
                            true
                        },
                        CustomAccessibilityAction(duplicate) {
                            actions.onDuplicate(project)
                            true
                        },
                        CustomAccessibilityAction(saveFile) {
                            actions.onSaveFile(project)
                            true
                        },
                        CustomAccessibilityAction(delete) {
                            actions.onDelete(project)
                            true
                        },
                    )
                }
                .testTag("project:${project.id}"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Cover(project)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = project.name,
                    style = type.body.copy(fontWeight = type.chip.fontWeight),
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.home_length_and_day,
                        formatDuration(project.durationUs),
                        dayText(nowMillis, project.updatedAtMillis),
                    ),
                    style = type.caption,
                    color = colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(rename) }, onClick = {
                menu = false
                actions.onRename(project)
            })
            DropdownMenuItem(text = { Text(duplicate) }, onClick = {
                menu = false
                actions.onDuplicate(project)
            })
            DropdownMenuItem(
                text = { Text(saveFile) },
                onClick = {
                    menu = false
                    actions.onSaveFile(project)
                },
                modifier = Modifier.testTag("save-project-file"),
            )
            DropdownMenuItem(text = { Text(delete, color = colors.danger) }, onClick = {
                menu = false
                actions.onDelete(project)
            })
        }
    }
}

/** The project's first picture, edge to edge. */
@Composable
private fun Cover(project: ProjectSummary) {
    val colors = ClipraTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(108.dp)
            .clip(ClipraTheme.shapes.card)
            .background(colors.surfaceRaised),
        contentAlignment = Alignment.Center,
    ) {
        val picture = project.pictures.firstNotNullOfOrNull { it }
        if (picture == null) {
            ClipraIcon(ClipraIcons.Video, contentDescription = null, tint = colors.textTertiary)
        } else {
            CellPicture(project.id, picture)
        }
    }
}

/**
 * A cell's photo or video, cropped to the cell; nothing until its thumbnail has loaded, or been
 * made again after a cache clear (#217).
 */
@Composable
private fun CellPicture(projectId: String, mediaId: String) {
    val pictures = LocalProjectPictures.current
    val picture by produceState<ImageBitmap?>(null, pictures, projectId, mediaId) {
        value = pictures.picture(projectId, mediaId)
    }
    picture?.let {
        Image(
            bitmap = it,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** "today", "yesterday", the weekday within a week, or the date. */
@Composable
private fun dayText(nowMillis: Long, thenMillis: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return when (val day = EditedDay.of(nowMillis, thenMillis)) {
        EditedDay.Today -> stringResource(R.string.home_day_today)
        EditedDay.Yesterday -> stringResource(R.string.home_day_yesterday)
        is EditedDay.On -> day.text(locale)
    }
}
