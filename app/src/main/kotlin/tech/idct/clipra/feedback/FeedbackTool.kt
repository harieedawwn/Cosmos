package tech.idct.clipra.feedback

import android.app.Activity
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.core.graphics.createBitmap
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import tech.idct.clipra.core.model.OnScreen
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume

/** A note being made: the app as it was the moment it was asked for. */
internal class FeedbackDraft(val picture: Bitmap?, val text: NoteText, val log: File)

/**
 * Góp ý in [activity]: a shake or a hold on the logo keeps the screen as it is and opens the
 * sheet over it. [draft] is what the sheet shows, null while it is closed.
 */
internal class FeedbackTool(private val activity: ComponentActivity) : DefaultLifecycleObserver {
    var draft by mutableStateOf<FeedbackDraft?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    /** Where the app is; set once there are screens. */
    var navigation: NavController? = null
        set(value) {
            if (field === value) return
            field = value
            value?.addOnDestinationChangedListener { controller, _, _ ->
                rememberPlace(activity, placeOf(controller.currentBackStackEntry))
            }
        }

    /** How the screen is kept; tests without a real screen give their own. */
    var takePicture: suspend () -> Bitmap? = { activity.picture() }

    private var opening = false
    private var touched = false
    private val shake = ShakeListener(activity) { activity.runOnUiThread(::shaken) }

    override fun onResume(owner: LifecycleOwner) = shake.start()

    override fun onPause(owner: LifecycleOwner) = shake.stop()

    /** Every touch on the window passes here first. */
    fun onTouch(event: MotionEvent) {
        touched = event.actionMasked != MotionEvent.ACTION_UP &&
            event.actionMasked != MotionEvent.ACTION_CANCEL
    }

    /** A phone moves while it is used: only a free hand and a still picture mean a note. */
    fun shaken() {
        if (touched || OnScreen.playing?.invoke() == true || !activity.hasWindowFocus()) return
        open()
    }

    fun open() {
        if (draft != null || opening || navigation == null) return
        opening = true
        val place = placeNow(navigation?.currentBackStackEntry)
        activity.lifecycleScope.launch {
            try {
                val picture = takePicture()
                val log = File(activity.cacheDir, "feedback-note-log.txt")
                val phone = withContext(Dispatchers.IO) {
                    writeLog(log)
                    phoneState(activity)
                }
                failed = false
                draft = FeedbackDraft(picture, NoteText(place = place, phone = phone), log)
            } finally {
                opening = false
            }
        }
    }

    fun close() {
        if (!saving) draft = null
    }

    fun save(words: String, strokes: List<List<Offset>>, onSaved: () -> Unit) {
        val note = draft ?: return
        if (saving) return
        saving = true
        activity.lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) { write(note, words, strokes) }
            saving = false
            failed = !saved
            if (saved) {
                draft = null
                onSaved()
            }
        }
    }

    private fun write(note: FeedbackDraft, words: String, strokes: List<List<Offset>>) = try {
        val files = NoteFiles(
            picture = note.picture?.withStrokes(strokes),
            log = note.log,
            project = note.text.place.project(activity),
        )
        FeedbackStore(feedbackFolder(activity)).save(note.text.copy(words = words.trim()), files)
        true
    } catch (_: IOException) {
        false
    }
}

/** The window as it is shown, video included; null when Android can't give it. */
private suspend fun Activity.picture(): Bitmap? {
    val view = window.decorView
    if (view.width == 0 || view.height == 0) return null
    val scale = (MAX_SHORT_SIDE / minOf(view.width, view.height)).coerceAtMost(1f)
    val picture = createBitmap((view.width * scale).toInt(), (view.height * scale).toInt())
    return suspendCancellableCoroutine { waiting ->
        try {
            PixelCopy.request(window, picture, { result ->
                waiting.resume(picture.takeIf { result == PixelCopy.SUCCESS })
            }, Handler(Looper.getMainLooper()))
        } catch (_: IllegalArgumentException) {
            // The window has no surface yet, or lost it.
            waiting.resume(null)
        }
    }
}

private const val MAX_SHORT_SIDE = 1080f
