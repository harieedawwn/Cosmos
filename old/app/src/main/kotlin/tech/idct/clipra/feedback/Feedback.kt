package tech.idct.clipra.feedback

import android.app.Application
import android.content.Context
import tech.idct.clipra.BuildConfig
import java.io.File
import kotlin.concurrent.thread

/**
 * Góp ý, the notes a tester makes inside the app: only in builds for trying Cosmos out. A
 * constant, so the store release holds none of it. This is the one switch.
 */
const val FEEDBACK: Boolean = BuildConfig.BUILD_TYPE != "release"

/** Where the notes are kept, for `scripts/feedback/pull.sh`. Nothing is sent anywhere. */
internal fun feedbackFolder(context: Context) = File(context.getExternalFilesDir(null), "feedback")

/** Where a crash waits for the next start. */
internal fun pendingFolder(context: Context) = File(context.filesDir, "feedback-pending")

/** Notes for a crash, a freeze or both of the last run, and a watch over this one. */
fun installFeedback(app: Application, on: Boolean = FEEDBACK): Thread? {
    if (!on) return null
    val pending = pendingFolder(app)
    val keeper = CrashKeeper(pending, Thread.getDefaultUncaughtExceptionHandler()) {
        NoteText(place = lastPlace, phone = phoneState(app))
    }
    // Before the new watch, so a crash of this run never mixes with the last one's.
    val crash = takePending(pending)
    Thread.setDefaultUncaughtExceptionHandler(keeper)
    return thread(name = "feedback", priority = Thread.MIN_PRIORITY) {
        runCatching {
            val store = FeedbackStore(feedbackFolder(app))
            store.dropPulled()
            crash?.let { store.saveCrash(it, app) }
            saveFreezes(app, store)
        }
    }
}
