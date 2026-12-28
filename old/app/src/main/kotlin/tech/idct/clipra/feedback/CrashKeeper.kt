package tech.idct.clipra.feedback

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import java.io.File

/**
 * Keeps what a crash leaves in [pending], in as few steps as it can, and lets [next] end the app
 * as it always does. The next start makes the note.
 */
internal class CrashKeeper(
    private val pending: File,
    private val next: Thread.UncaughtExceptionHandler?,
    private val now: () -> NoteText,
) : Thread.UncaughtExceptionHandler {
    override fun uncaughtException(thread: Thread, error: Throwable) {
        try {
            pending.mkdirs()
            File(pending, FeedbackStore.TRACE)
                .writeText("Thread ${thread.name}\n${error.stackTraceToString()}")
            val text = now().copy(kind = NoteKind.Crash, words = error.toString())
            File(pending, FeedbackStore.TEXT).writeText(NoteJson.encodeToString(text))
            writeLog(File(pending, FeedbackStore.LOG))
        } catch (_: Throwable) {
            // The app is ending; the crash itself is what Android must hear of.
        } finally {
            next?.uncaughtException(thread, error)
        }
    }
}

/** The crash kept in [pending], moved out of the way of the next one; null when there is none. */
internal fun takePending(pending: File): File? {
    val taken = File(pending.path + "-taken")
    // One already taken is still waiting to be saved: the app closed again before it was.
    if (!File(taken, FeedbackStore.TRACE).exists()) {
        taken.deleteRecursively()
        if (!pending.renameTo(taken)) return null
    }
    return taken
}

/** Makes the note of a [crash] that [takePending] gave, with its project as it is on the phone. */
internal fun FeedbackStore.saveCrash(crash: File, context: Context) {
    val trace = File(crash, FeedbackStore.TRACE).takeIf { it.isFile }?.readText()
    val text = runCatching {
        NoteJson.decodeFromString<NoteText>(File(crash, FeedbackStore.TEXT).readText())
    }.getOrElse { NoteText(NoteKind.Crash, words = trace.orEmpty().lines().getOrElse(1) { "" }) }
    val log = File(crash, FeedbackStore.LOG)
    save(text, NoteFiles(log = log, project = text.place.project(context), trace = trace))
    crash.deleteRecursively()
}

/** Makes notes of the freezes and native crashes Android ended the app for since the last look. */
internal fun saveFreezes(context: Context, store: FeedbackStore) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    val seenFile = File(context.filesDir, "feedback-seen")
    val seen = runCatching { seenFile.readText().toLong() }.getOrDefault(0)
    val exits = context.getSystemService(ActivityManager::class.java)
        .getHistoricalProcessExitReasons(null, 0, MAX_EXITS)
        .filter { it.timestamp > seen }
        .sortedBy { it.timestamp }
    for (exit in exits) {
        kindOf(exit)?.let { saveExit(context, store, exit, it) }
        seenFile.writeText(exit.timestamp.toString())
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun kindOf(exit: ApplicationExitInfo): NoteKind? = when (exit.reason) {
    ApplicationExitInfo.REASON_ANR -> NoteKind.Freeze

    // CrashKeeper sees only the crashes of our own language.
    ApplicationExitInfo.REASON_CRASH_NATIVE -> NoteKind.Crash

    else -> null
}

@RequiresApi(Build.VERSION_CODES.R)
private fun saveExit(
    context: Context,
    store: FeedbackStore,
    exit: ApplicationExitInfo,
    kind: NoteKind,
) {
    val place = placeFrom(exit.processStateSummary)
    // Android's trace of a native crash is not text.
    val trace = if (kind != NoteKind.Freeze) {
        null
    } else {
        runCatching {
            exit.traceInputStream?.bufferedReader()?.use { it.readText().take(MAX_TRACE) }
        }.getOrNull()
    }
    val log = File(context.cacheDir, "feedback-log.txt")
    writeLog(log, exit.pid)
    store.save(
        NoteText(kind, exit.timestamp, exit.description.orEmpty(), place, phoneState(context)),
        NoteFiles(log = log, project = place.project(context), trace = trace),
    )
    log.delete()
}

private const val MAX_EXITS = 16
private const val MAX_TRACE = 200_000
