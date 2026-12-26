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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tech.idct.clipra.core.data.project.ProjectSummary
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.ClipraIcon
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.model.AspectRatio
import tech.idct.clipra.core.model.Layout
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ProjectCard(
    project: ProjectSummary,
    nowMillis: Long,
    onOpen: () -> Unit,
    actions: ProjectActions,
    /** The phone's card: the picture fills it, with only the name, length and day under it. */
    plain: Boolean = false,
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
            if (plain) Cover(project) else Thumbnail(project)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = project.name,
                    style = type.body.copy(fontWeight = type.chip.fontWeight),
                    color = colors.textPrimary,
                    maxLines = if (plain) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (plain) {
                        stringResource(
                            R.string.home_length_and_day,
                            formatDuration(project.durationUs),
                            dayText(nowMillis, project.updatedAtMillis),
                        )
                    } else {
                        editedAgoText(EditedAgo.of(nowMillis, project.updatedAtMillis))
                    },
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

/** The format frame, sized to the project's ratio, with its pictures and the badges over it. */
@Composable
private fun Thumbnail(project: ProjectSummary) {
    val colors = ClipraTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface),
        contentAlignment = Alignment.Center,
    ) {
        val (width, height) = frameSize(project.ratio)
        LayoutFrame(project.id, project.layout, width, height, project.pictures)
        Badge(
            text = formatBadge(project.ratio, project.layout, project.resolution.label),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        )
        Badge(
            text = formatDuration(project.durationUs),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
        )
    }
}

/** Fits the ratio into the 136 × 100 dp area the design uses. */
private fun frameSize(ratio: AspectRatio): Pair<Dp, Dp> {
    val scale = minOf(136f / ratio.width, 100f / ratio.height)
    return (ratio.width * scale).dp to (ratio.height * scale).dp
}

@Composable
private fun LayoutFrame(
    projectId: String,
    layout: Layout,
    width: Dp,
    height: Dp,
    pictures: List<String?>,
) {
    val colors = ClipraTheme.colors
    LayoutCells(
        layout = layout,
        portrait = height > width,
        width = width,
        height = height,
        cell = colors.surfaceRaised,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(colors.background),
    ) { index ->
        pictures.getOrNull(index)?.let { CellPicture(projectId, it) }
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

@Composable
private fun Badge(text: String, modifier: Modifier = Modifier) {
    val colors = ClipraTheme.colors
    Text(
        text = text,
        style = ClipraTheme.typography.meta,
        color = colors.textPrimary,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.background.copy(alpha = 0.82f))
            .padding(horizontal = 6.dp, vertical = 3.dp),
    )
}

@Composable
private fun formatBadge(ratio: AspectRatio, layout: Layout, resolution: String): String =
    if (layout == Layout.Single) {
        stringResource(R.string.home_badge, ratio.label, resolution)
    } else {
        stringResource(R.string.home_badge_mosaic, stringResource(layout.labelRes()), resolution)
    }

@Composable
private fun editedAgoText(ago: EditedAgo): String = when (ago) {
    EditedAgo.JustNow -> stringResource(R.string.home_edited_just_now)

    is EditedAgo.Minutes -> stringResource(R.string.home_edited_minutes, ago.count)

    is EditedAgo.Hours -> stringResource(R.string.home_edited_hours, ago.count)

    EditedAgo.Yesterday -> stringResource(R.string.home_edited_yesterday)

    is EditedAgo.Days -> pluralStringResource(R.plurals.home_edited_days, ago.count, ago.count)

    EditedAgo.LastWeek -> stringResource(R.string.home_edited_last_week)

    is EditedAgo.On -> stringResource(
        R.string.home_edited_on,
        ago.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
    )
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
