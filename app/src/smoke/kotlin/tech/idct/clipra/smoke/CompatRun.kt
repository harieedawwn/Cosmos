package tech.idct.clipra.smoke

import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.navigation.NavHostController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import tech.idct.clipra.core.engine.export.ExportState
import tech.idct.clipra.core.engine.media.UndecodableVideoException
import tech.idct.clipra.core.engine.preview.PreviewProbe
import tech.idct.clipra.core.model.export.ExportSettings
import tech.idct.clipra.feature.editor.EditorRoute

/**
 * Every file of the Compatibility test set (docs/spec/smoothness.md), one after the other: it is
 * imported, opened, played, dragged through and exported. A file that fails doesn't stop the rest.
 */
class CompatRun(
    private val nav: NavHostController,
    private val projects: SmokeProjects,
    private val report: SmokeReport,
    private val screen: Screen,
    private val fingers: Fingers,
) {
    suspend fun run() {
        PreviewProbe.start()
        val files = projects.compatFiles()
        check(files.isNotEmpty()) { "No files in compat/: run scripts/phone/compat.sh" }
        for (file in files) {
            val name = file.lastPathSegment.orEmpty()
            val result = try {
                one(file)
            } catch (late: TimeoutCancellationException) {
                "failed\t$late"
            } catch (stopped: CancellationException) {
                throw stopped
            } catch (refused: UndecodableVideoException) {
                "refused at import\t${refused.message}"
            } catch (failed: Exception) {
                "failed\t$failed"
            }
            report.put("compat:$name", result)
            // Back at Home whatever happened, and nothing of the file left at work.
            while (nav.previousBackStackEntry != null && nav.popBackStack()) delay(PAUSE_MS)
            runCatching { projects.forget(listOf(file)) }
        }
    }

    /** `ok` and the numbers, tab separated: pictures played, moments dragged, seconds exported. */
    private suspend fun one(file: Uri): String {
        val project = projects.alone(projects.import(listOf(file)).single())
        val opened = System.nanoTime()
        nav.navigate(EditorRoute(project.id))
        screen.pictureAfter(opened)
        delay(PAUSE_MS)

        val from = fingers.tap(screen.await("play").center)
        delay(PLAY_MS)
        val fps = screen.picturesIn(from, System.nanoTime()).size * 1e3 / PLAY_MS
        fingers.tap(screen.await("play").center)
        delay(PAUSE_MS)

        val timeline = screen.await("timeline")
        val y = timeline.top + RULER_PX
        val left = Offset(timeline.left + timeline.width * 0.25f, y)
        val right = Offset(timeline.left + timeline.width * 0.85f, y)
        fingers.down(left)
        val start = System.nanoTime()
        fingers.move(DRAG_MS) { at -> listOf(left + (right - left) * at) }
        delay(HOLD_MS)
        fingers.up(right)
        val moments = PreviewProbe.since(start).distinctBy { it.timeUs }.size
        nav.popBackStack()

        projects.exports.start(project, ExportSettings.forProject(project.format))
        val done = withTimeout(EXPORT_MS) {
            projects.exports.state.first { it is ExportState.Done || it is ExportState.Failed }
        }
        check(done is ExportState.Done) { "The export failed: $done" }
        val uri = Uri.parse(done.uri)
        val lastS = projects.readToEnd(uri)
        projects.takeOut(uri)
        projects.exports.dismiss()

        val problems = buildList {
            if (fps < MIN_FPS) add("play")
            if (moments == 0) add("scrub")
            if (lastS < project.durationUs / 1e6 - 0.2) add("export")
        }
        val verdict = if (problems.isEmpty()) "ok" else "failed: ${problems.joinToString(" ")}"
        return "$verdict\t%.1f\t%d\t%.1f".format(java.util.Locale.ROOT, fps, moments, lastS)
    }

    private companion object {
        const val PAUSE_MS = 500L
        const val PLAY_MS = 2_000L
        const val DRAG_MS = 1_000L
        const val HOLD_MS = 1_500L
        const val EXPORT_MS = 180_000L
        const val MIN_FPS = 10.0
        const val RULER_PX = 24f
    }
}
