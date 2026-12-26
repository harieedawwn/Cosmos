package tech.idct.clipra.feedback

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import tech.idct.clipra.R
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.designsystem.component.IconAction
import tech.idct.clipra.core.designsystem.component.PrimaryButton
import tech.idct.clipra.core.designsystem.icon.ClipraIcons

/** The sheet over the app while a note is being made with [tool]. */
@Composable
internal fun FeedbackOver(tool: FeedbackTool) {
    val draft = tool.draft ?: return
    val context = LocalContext.current
    BackHandler { tool.close() }
    ClipraTheme(porcelain = true) {
        FeedbackSheet(
            picture = remember(draft) { draft.picture?.asImageBitmap() },
            saving = tool.saving,
            failed = tool.failed,
            onSave = { words, strokes ->
                tool.save(words, strokes) {
                    Toast.makeText(context, R.string.feedback_saved, Toast.LENGTH_SHORT).show()
                }
            },
            onClose = tool::close,
        )
    }
}

/**
 * The screen as it was, to draw on, and one line to write; the keyboard's own microphone takes
 * the words down when spoken.
 */
@Composable
internal fun FeedbackSheet(
    picture: ImageBitmap?,
    saving: Boolean,
    failed: Boolean,
    onSave: (String, List<List<Offset>>) -> Unit,
    onClose: () -> Unit,
) {
    val strokes = remember(picture) { mutableStateListOf<List<Offset>>() }
    var words by rememberSaveable { mutableStateOf("") }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(ClipraTheme.colors.background)
            // Nothing below the sheet hears a touch.
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown() } }
            .safeDrawingPadding()
            .testTag("feedback"),
    ) {
        val beside = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconAction(ClipraIcons.Close, stringResource(R.string.feedback_close), onClose)
                Text(
                    text = stringResource(R.string.feedback_title),
                    style = ClipraTheme.typography.sectionTitle,
                    color = ClipraTheme.colors.textPrimary,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
                IconAction(
                    icon = ClipraIcons.Undo,
                    contentDescription = stringResource(R.string.feedback_undo),
                    onClick = { strokes.removeAt(strokes.lastIndex) },
                    enabled = strokes.isNotEmpty(),
                )
            }
            val say: @Composable (Modifier) -> Unit = { modifier ->
                Words(words, { words = it }, saving, failed, { onSave(words, strokes) }, modifier)
            }
            if (beside) {
                Row(Modifier.weight(1f)) {
                    Drawing(picture, strokes, Modifier.weight(1f).fillMaxHeight())
                    say(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Drawing(picture, strokes, Modifier.weight(1f).fillMaxWidth())
                say(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Words(
    words: String,
    onWords: (String) -> Unit,
    saving: Boolean,
    failed: Boolean,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = words,
            onValueChange = onWords,
            placeholder = { Text(stringResource(R.string.feedback_words)) },
            maxLines = 4,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("feedback-words"),
        )
        Text(
            text = stringResource(if (failed) R.string.feedback_failed else R.string.feedback_note),
            style = ClipraTheme.typography.caption,
            color = ClipraTheme.colors.textSecondary,
        )
        PrimaryButton(
            text = stringResource(R.string.feedback_save),
            onClick = onSave,
            enabled = !saving,
            modifier = Modifier.fillMaxWidth().testTag("feedback-save"),
        )
    }
}

@Composable
private fun Drawing(
    picture: ImageBitmap?,
    strokes: SnapshotStateList<List<Offset>>,
    modifier: Modifier = Modifier,
) {
    Box(modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        if (picture == null) return@Box
        // The stroke under the finger, not yet one of the strokes.
        var now by remember(picture) { mutableStateOf<List<Offset>>(emptyList()) }
        val says = stringResource(R.string.feedback_draw)
        Canvas(
            Modifier
                .aspectRatio(picture.width.toFloat() / picture.height)
                .clip(RoundedCornerShape(16.dp))
                .semantics { contentDescription = says }
                .testTag("feedback-picture")
                .pointerInput(picture) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        now = listOf(part(down.position, size))
                        drag(down.id) {
                            now = now + part(it.position, size)
                            it.consume()
                        }
                        strokes += now
                        now = emptyList()
                    }
                },
        ) {
            drawImage(picture, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
            (strokes + listOf(now)).forEach { stroke(it) }
        }
    }
}

private fun part(at: Offset, of: IntSize): Offset {
    val size = of.toSize()
    return Offset(
        (at.x / size.width).coerceIn(0f, 1f),
        (at.y / size.height).coerceIn(0f, 1f),
    )
}

private fun DrawScope.stroke(points: List<Offset>) {
    val first = points.firstOrNull() ?: return
    val path = Path().apply {
        moveTo(first.x * size.width, first.y * size.height)
        points.forEach { lineTo(it.x * size.width, it.y * size.height) }
    }
    fun line(part: Float) =
        Stroke(size.minDimension * part, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(path, StrokeEdge, style = line(STROKE_EDGE_WIDTH))
    drawPath(path, StrokeColor, style = line(STROKE_WIDTH))
}
