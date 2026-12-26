package tech.idct.clipra.smoke

import android.app.Activity
import android.net.Uri
import android.os.Debug
import androidx.compose.ui.geometry.Offset
import androidx.navigation.NavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import tech.idct.clipra.core.engine.export.ExportState
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.export.ExportSettings
import tech.idct.clipra.feature.editor.EditorRoute

/**
 * One run of the smoke test: imports the script's three videos and measures the editor on them,
 * row by row of docs/spec/smoothness.md, Targets. Everything goes through the real screens; only
 * the export starts without its screen, which would ask for a permission.
 */
class SmokeRun(
    private val activity: Activity,
    private val nav: NavHostController,
    private val projects: SmokeProjects,
    private val report: SmokeReport,
) {
    private val screen = Screen(activity)
    private val fingers = Fingers(activity)
    private val density = activity.resources.displayMetrics.density

    suspend fun run() = try {
        val videos = projects.videos()
        check(videos.size == 3) { "clip1.mp4 to clip3.mp4 are not there" }
        val hz = activity.display.refreshRate.toDouble()
        report.put("display_hz", hz)
        projects.forget(videos)
        val started = System.nanoTime()
        val media = projects.import(videos)
        report.put("import_ms", since(started))
        val row = projects.inARow(media)
        firstSeconds(row)
        withTimeout(PROXIES_MS) {
            projects.proxies.making.first { making -> media.none { it.id in making } }
        }
        report.put("proxies_s", since(started) / 1_000)
        report.put("proxies_made", media.count { projects.hasProxy(it) }.toString())
        delay(SETTLE_MS)
        scrub("1layer")
        timelineFrames()
        tapPlay()
        edits(row)
        leave()

        val stack = projects.stacked(media)
        open(stack)
        delay(SETTLE_MS)
        scrub("3layers")
        playback()
        report.put("memory_mb", memoryMb())
        leave()
        export(stack)
        projects.forget(videos)
    } finally {
        screen.close()
    }

    /** The first 10 s of playing right after the import, while the proxies are being made. */
    private suspend fun firstSeconds(project: Project) {
        val opened = System.nanoTime()
        nav.navigate(EditorRoute(project.id))
        screen.pictureAfter(opened)
        report.put("open_after_import_ms", since(opened))
        val from = fingers.tap(play())
        delay(FIRST_MS)
        report.put("first10s_fps", rate(from, from + FIRST_MS * MS))
        report.put("first10s_longest_gap_ms", longestGap(from, from + FIRST_MS * MS))
        fingers.tap(play())
        report.put("first10s_memory_mb", memoryMb())
    }

    /** Opens [project] from Home: the time to its first picture, several times. */
    private suspend fun open(project: Project) {
        val times = (1..RUNS).map { run ->
            val from = System.nanoTime()
            nav.navigate(EditorRoute(project.id))
            val shown = (screen.pictureAfter(from) - from) / 1e6
            if (run < RUNS) leave()
            shown
        }
        report.put("open_ms", median(times))
    }

    /**
     * Drags the timeline and holds still: the preview's last picture after the last move is the
     * exact one. Also how often the preview changed while the finger moved.
     */
    private suspend fun scrub(name: String) {
        val stops = ArrayList<Double>()
        val rates = ArrayList<Double>()
        val gaps = ArrayList<Double>()
        repeat(RUNS) { run ->
            val (left, right) = drag()
            val from = if (run % 2 == 0) right else left
            val to = if (run % 2 == 0) left else right
            fingers.down(from)
            val start = System.nanoTime()
            val stopped = fingers.move(DRAG_MS) { at -> listOf(from + (to - from) * at) }
            delay(HOLD_MS)
            fingers.up(to)
            rates += rate(start, stopped)
            gaps += longestGap(start, stopped)
            screen.picturesIn(stopped, stopped + HOLD_MS * MS).lastOrNull()
                ?.let { stops += (it - stopped) / 1e6 }
            delay(PAUSE_MS)
        }
        report.put("stop_${name}_ms", median(stops))
        report.put("stop_${name}_worst_ms", stops.maxOrNull() ?: Double.NaN)
        report.put("scrub_${name}_pictures_per_s", median(rates))
        report.put("scrub_${name}_longest_gap_ms", median(gaps))
    }

    /** The app's own frames while the timeline is dragged, flung and pinched. */
    private suspend fun timelineFrames() {
        val frames = ArrayList<UiFrame>()
        val gaps = ArrayList<Double>()
        repeat(RUNS) { run ->
            val (left, right) = drag()
            val from = if (run % 2 == 0) right else left
            val to = if (run % 2 == 0) left else right
            fingers.down(from)
            val start = System.nanoTime()
            fingers.move(DRAG_MS) { at -> listOf(from + (to - from) * at) }
            fingers.move(FLING_MS) { at -> listOf(to + (from - to) * at) }
            fingers.up(from)
            delay(FLING_TAIL_MS)
            val flung = System.nanoTime()
            delay(PAUSE_MS)
            val middle = (left + right) / 2f
            val reach = Offset((right - left).x / 2, 0f)
            val pair = { at: Float -> listOf(middle - reach * at, middle + reach * at) }
            fingers.down(pair(PINCH_FROM))
            val pinch = System.nanoTime()
            fingers.move(DRAG_MS / 2) { at -> pair(PINCH_FROM + (1 - PINCH_FROM) * at) }
            val end = fingers.move(DRAG_MS / 2) { at -> pair(1 - (1 - PINCH_FROM) * at) }
            fingers.up(pair(PINCH_FROM))
            delay(PAUSE_MS)
            for (part in listOf(screen.framesIn(start, flung), screen.framesIn(pinch, end))) {
                frames += part
                gaps += part.zipWithNext { a, b -> (b.vsyncNs - a.vsyncNs) / 1e6 }.maxOrNull()
                    ?: Double.NaN
            }
        }
        val times = frames.map { it.totalNs / 1e6 }
        val interval = 1_000.0 / activity.display.refreshRate
        report.put("timeline_frames", frames.size.toString())
        report.put("timeline_p95_ms", p95(times))
        report.put("timeline_slow_percent", times.count { it > interval } * 100.0 / times.size)
        report.put("timeline_longest_gap_ms", gaps.max())
    }

    private suspend fun tapPlay() {
        val times = (1..RUNS).map {
            val from = fingers.tap(play())
            val shown = (screen.pictureAfter(from) - from) / 1e6
            delay(PLAY_MS)
            fingers.tap(play())
            delay(SETTLE_MS)
            shown
        }
        report.put("tap_play_ms", median(times))
    }

    /** Split, undo, delete and undo, each until the first frame drawn after the change. */
    private suspend fun edits(project: Project) {
        val session = projects.session(project.id)
        try {
            val timeline = screen.await("timeline")
            fingers.tap(Offset(timeline.center.x, timeline.top + LANE_DP * density))
            screen.await("tool:split")
            val times = ArrayList<Double>()
            repeat(RUNS) {
                for (tag in listOf("tool:split", "undo", "tool:delete", "undo")) {
                    delay(SETTLE_MS)
                    if (tag == "tool:delete") showLastTools()
                    val before = session.state.value
                    val from = fingers.tap(screen.await(tag).center)
                    withTimeout(EDIT_MS) { session.state.first { it !== before } }
                    val changed = System.nanoTime()
                    delay(PAUSE_MS)
                    val frame = screen.framesIn(changed, Long.MAX_VALUE).firstOrNull()
                    if (frame != null) times += (frame.endNs - from) / 1e6
                    // The deleted clip was selected: its undo doesn't select it again.
                    if (tag == "undo") {
                        fingers.tap(Offset(timeline.center.x, timeline.top + LANE_DP * density))
                    }
                }
            }
            report.put("edit_ms", median(times))
            report.put("edit_worst_ms", times.max())
        } finally {
            projects.release(project.id)
        }
    }

    /** Pulls the clip's tools to the left: Delete is past the edge of a narrow phone. */
    private suspend fun showLastTools() {
        val row = screen.await("tool-row")
        val from = Offset(row.left + row.width * DRAG_TO, row.center.y)
        val to = Offset(row.left, row.center.y)
        fingers.down(from)
        fingers.move(DRAG_MS / 2) { at -> listOf(from + (to - from) * at) }
        delay(PAUSE_MS)
        fingers.up(to)
        delay(SETTLE_MS)
    }

    /** The heavy project played from its start, its first second not counted. */
    private suspend fun playback() {
        val rates = ArrayList<Double>()
        val gaps = ArrayList<Double>()
        repeat(RUNS) {
            fingers.tap(play())
            delay(WARM_UP_MS)
            val from = System.nanoTime()
            delay(MEASURE_MS)
            rates += rate(from, from + MEASURE_MS * MS)
            gaps += longestGap(from, from + MEASURE_MS * MS)
            fingers.tap(play())
            delay(SETTLE_MS)
        }
        report.put("playback_3layers_fps", median(rates))
        report.put("playback_3layers_lowest_fps", rates.min())
        report.put("playback_3layers_longest_gap_ms", median(gaps))
    }

    private suspend fun export(project: Project) {
        val from = System.nanoTime()
        projects.exports.start(project, ExportSettings.forProject(project.format))
        val done = withTimeout(EXPORT_MS) {
            projects.exports.state.first { it is ExportState.Done || it is ExportState.Failed }
        }
        check(done is ExportState.Done) { "The export failed: $done" }
        report.put("export_s", since(from) / 1_000)
        report.put("export_size", "${done.width}x${done.height}")
        val uri = Uri.parse(done.uri)
        report.put("export_expected_s", done.durationUs / 1e6)
        report.put("export_last_picture_s", projects.readToEnd(uri))
        projects.takeOut(uri)
        projects.exports.dismiss()
    }

    private suspend fun leave() {
        nav.popBackStack()
        delay(SETTLE_MS)
    }

    private suspend fun play(): Offset = screen.await("play").center

    /** Where a finger drags along the timeline's ruler, clear of its clips. */
    private suspend fun drag(): Pair<Offset, Offset> {
        screen.watchPreview()
        val timeline = screen.await("timeline")
        val y = timeline.top + RULER_DP * density
        val at = { share: Float -> Offset(timeline.left + timeline.width * share, y) }
        return at(DRAG_FROM) to at(DRAG_TO)
    }

    /** New pictures a second in the preview. */
    private fun rate(fromNs: Long, toNs: Long): Double =
        screen.picturesIn(fromNs, toNs).size * 1e9 / (toNs - fromNs)

    private fun longestGap(fromNs: Long, toNs: Long): Double =
        (listOf(fromNs) + screen.picturesIn(fromNs, toNs) + toNs)
            .zipWithNext { a, b -> (b - a) / 1e6 }.max()

    private suspend fun memoryMb(): Double = withContext(Dispatchers.Default) {
        Debug.MemoryInfo().also(Debug::getMemoryInfo).totalPss / 1_024.0
    }

    private fun since(ns: Long): Double = (System.nanoTime() - ns) / 1e6

    private companion object {
        const val MS = 1_000_000L

        /** The specs count the median of five. */
        const val RUNS = 5
        const val FIRST_MS = 10_000L
        const val DRAG_MS = 1_000L
        const val HOLD_MS = 2_000L
        const val FLING_MS = 120L
        const val FLING_TAIL_MS = 400L
        const val PAUSE_MS = 300L
        const val SETTLE_MS = 1_000L
        const val PLAY_MS = 700L
        const val WARM_UP_MS = 1_000L
        const val MEASURE_MS = 5_000L
        const val EDIT_MS = 5_000L
        const val PROXIES_MS = 15 * 60_000L
        const val EXPORT_MS = 15 * 60_000L
        const val RULER_DP = 12f
        const val LANE_DP = 45f
        const val DRAG_FROM = 0.25f
        const val DRAG_TO = 0.85f
        const val PINCH_FROM = 0.4f
    }
}
