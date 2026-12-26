package tech.idct.clipra.benchmark

import android.util.Log
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

/** The app under test. */
const val PACKAGE = "app.cosmos.editor.test"

/** The name of the project the editor is measured on. */
const val BUDGET_PROJECT = "Budget"

/**
 * The instrumentation argument that makes the Budget project required (#241): with
 * `budgetProject=required`, EditorBenchmark fails on a phone without one instead of measuring a
 * new text card project. scripts/perf/budgets.py passes it on phones.
 */
const val BUDGET_PROJECT_ARGUMENT = "budgetProject"

/** The logcat tag that says which project the editor was measured on (#241). */
const val BUDGET_PROJECT_TAG = "BudgetProject"

private const val WAIT_MS = 10_000L

private const val PLAY_MS = 2_000L

// The app's labels in English and Vietnamese, so the journeys work on phones set to either
// (#197). Each one is the string resource named next to it.
private val SKIP = label("Skip downloads for now", "Chưa tải, để sau") // models_onboarding_skip
private val NEW_VIDEO = label("Cosmos Video", "Cosmos Video") // home_new_video
private val MORE = label("More", "Thêm") // home_more
private val TEXT_CARD = label("Text card", "Thẻ chữ") // home_quick_text
private val CREATE_PROJECT = label("Create project", "Tạo dự án") // home_new_create
private val DONE = label("Done", "Xong") // text_done
private val EXPORT = label("Export", "Xuất") // editor_export
private val PLAY = label("Play", "Phát") // editor_play
private val PAUSE = label("Pause", "Dừng") // editor_pause
private val ADD_MEDIA = label("Add media", "Thêm video, ảnh") // editor_add_media
private val FIRST_SCREEN = Pattern.compile("${SKIP.pattern()}|${NEW_VIDEO.pattern()}")

private fun label(english: String, vietnamese: String): Pattern =
    Pattern.compile("${Pattern.quote(english)}|${Pattern.quote(vietnamese)}")

/**
 * Past the first start's welcome (#73), if it shows: the downloads are skipped, so nothing goes
 * over the network while measuring.
 */
fun MacrobenchmarkScope.passWelcome() {
    device.wait(Until.hasObject(By.text(FIRST_SCREEN)), WAIT_MS)
    val skip = device.findObject(By.text(SKIP)) ?: return
    skip.click()
    device.wait(Until.hasObject(By.text(NEW_VIDEO)), WAIT_MS)
}

/**
 * From the projects, the project named [BUDGET_PROJECT] in the editor: on a phone, six layers of
 * its own footage, made by hand once (docs/release/performance.md). Without one, a new text card
 * project, so the journey works on any device, or a failure with [BUDGET_PROJECT_ARGUMENT] set to
 * `required`. Either way the [BUDGET_PROJECT_TAG] log says which project it was.
 */
fun MacrobenchmarkScope.openBudgetProject() {
    device.wait(Until.hasObject(By.text(NEW_VIDEO)), WAIT_MS)
    // The projects can show up after the screen's title.
    val budget = device.wait(Until.findObject(By.text(BUDGET_PROJECT)), WAIT_MS)
    if (budget == null) {
        if (budgetProjectRequired()) {
            val message = "No project named $BUDGET_PROJECT on Home " +
                "($BUDGET_PROJECT_ARGUMENT=required): make it as docs/release/performance.md, " +
                "section 3, says"
            Log.e(BUDGET_PROJECT_TAG, message)
            error(message)
        }
        Log.w(
            BUDGET_PROJECT_TAG,
            "No project named $BUDGET_PROJECT on Home: measuring a new text card project",
        )
        openTextCardProject()
        return
    }
    Log.i(BUDGET_PROJECT_TAG, "Measuring the project named $BUDGET_PROJECT")
    budget.click()
    device.wait(Until.hasObject(By.text(EXPORT)), WAIT_MS)
    device.waitForIdle()
}

/** From the projects, a new text card project, open in the editor. */
fun MacrobenchmarkScope.openTextCardProject() {
    device.wait(Until.findObject(By.desc(MORE)), WAIT_MS)?.click()
    device.wait(Until.findObject(By.text(TEXT_CARD)), WAIT_MS)?.click()
    // The format comes first, then the card's text; Done leads to the editor.
    device.wait(Until.findObject(By.text(CREATE_PROJECT)), WAIT_MS)?.click()
    device.wait(Until.findObject(By.text(DONE)), WAIT_MS)?.click()
    device.wait(Until.hasObject(By.text(EXPORT)), WAIT_MS)
    device.waitForIdle()
}

private fun budgetProjectRequired(): Boolean =
    InstrumentationRegistry.getArguments().getString(BUDGET_PROJECT_ARGUMENT) == "required"

/**
 * Scrubs the timeline back and forth, as when looking for a cut: along the main track, which the
 * button that adds media lies on. The finger stays clear of that button.
 */
fun MacrobenchmarkScope.scrubTimeline() {
    val width = device.displayWidth
    val add = device.findObject(By.desc(ADD_MEDIA))
    val y = checkNotNull(add) { "The editor's timeline is not on screen" }.visibleBounds.centerY()
    repeat(3) {
        device.swipe((width * 0.75).toInt(), y, (width * 0.25).toInt(), y, 40)
        device.waitForIdle()
        device.swipe((width * 0.25).toInt(), y, (width * 0.75).toInt(), y, 40)
        device.waitForIdle()
    }
}

/** Plays the project for a moment and stops it. */
fun MacrobenchmarkScope.playBriefly() {
    val play = device.findObject(By.desc(PLAY)) ?: return
    play.click()
    Thread.sleep(PLAY_MS)
    device.findObject(By.desc(PAUSE))?.click()
}

/** Scrolls whatever scrolls on screen down and up again. */
fun MacrobenchmarkScope.scrollDownAndUp() {
    val list = device.findObject(By.scrollable(true)) ?: return
    list.fling(Direction.DOWN)
    device.waitForIdle()
    list.fling(Direction.UP)
    device.waitForIdle()
}
