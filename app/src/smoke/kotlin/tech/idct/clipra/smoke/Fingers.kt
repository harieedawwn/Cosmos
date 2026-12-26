package tech.idct.clipra.smoke

import android.app.Activity
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.MotionEvent.PointerCoords
import android.view.MotionEvent.PointerProperties
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.AndroidUiDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Touches [activity]'s window with made-up fingers, one move per display frame. */
class Fingers(private val activity: Activity) {
    private var downMs = 0L

    /** A tap at [at]; returns when the finger left, in [System.nanoTime]. */
    suspend fun tap(at: Offset): Long {
        down(at)
        delay(TAP_MS)
        return up(at)
    }

    fun down(at: Offset) = down(listOf(at))

    fun down(at: List<Offset>) {
        downMs = SystemClock.uptimeMillis()
        send(MotionEvent.ACTION_DOWN, at.take(1))
        if (at.size > 1) {
            send(MotionEvent.ACTION_POINTER_DOWN or (1 shl POINTER_SHIFT), at)
        }
    }

    fun up(at: Offset): Long = up(listOf(at))

    fun up(at: List<Offset>): Long {
        if (at.size > 1) send(MotionEvent.ACTION_POINTER_UP or (1 shl POINTER_SHIFT), at)
        val now = System.nanoTime()
        send(MotionEvent.ACTION_UP, at.take(1))
        return now
    }

    /**
     * Moves the fingers for [ms] along [path], given 0 to 1; returns when the last move was sent.
     */
    suspend fun move(ms: Long, path: (Float) -> List<Offset>): Long =
        withContext(AndroidUiDispatcher.Main) {
            val start = System.nanoTime()
            var last = start
            while (true) {
                withFrameNanos { }
                val at = (System.nanoTime() - start) / 1e6f / ms
                last = System.nanoTime()
                send(MotionEvent.ACTION_MOVE, path(at.coerceAtMost(1f)))
                if (at >= 1f) break
            }
            last
        }

    private fun send(action: Int, at: List<Offset>) {
        val properties = Array(at.size) { i ->
            PointerProperties().apply {
                id = i
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(at.size) { i ->
            PointerCoords().apply {
                x = at[i].x
                y = at[i].y
                pressure = 1f
                size = 1f
            }
        }
        val event = MotionEvent.obtain(
            downMs, SystemClock.uptimeMillis(), action, at.size, properties, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0,
        )
        activity.dispatchTouchEvent(event)
        event.recycle()
    }

    private companion object {
        const val TAP_MS = 40L
        const val POINTER_SHIFT = MotionEvent.ACTION_POINTER_INDEX_SHIFT
    }
}
