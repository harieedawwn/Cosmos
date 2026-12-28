package tech.idct.clipra.smoke

import android.app.Activity
import android.graphics.SurfaceTexture
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

/** One frame of the app's window, in nanoseconds of [System.nanoTime]. */
class UiFrame(val vsyncNs: Long, val totalNs: Long) {
    val endNs get() = vsyncNs + totalNs
}

/**
 * What [activity]'s window shows: its frames, the pictures its preview takes, and where its
 * controls are. Use it on the main thread.
 */
class Screen(private val activity: Activity) {
    private val thread = HandlerThread("smoke-frames").apply { start() }
    private val frames = ArrayList<UiFrame>()
    private val pictures = ArrayList<Long>()
    private var watched: TextureView? = null

    private val onFrame = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
        val frame = UiFrame(
            metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP),
            metrics.getMetric(FrameMetrics.TOTAL_DURATION),
        )
        synchronized(frames) { frames += frame }
    }

    init {
        activity.window.addOnFrameMetricsAvailableListener(onFrame, Handler(thread.looper))
    }

    fun close() {
        activity.window.removeOnFrameMetricsAvailableListener(onFrame)
        thread.quitSafely()
    }

    /** The window's frames that began from [fromNs] to [toNs]. */
    fun framesIn(fromNs: Long, toNs: Long): List<UiFrame> =
        synchronized(frames) { frames.filter { it.vsyncNs in fromNs..toNs } }

    /** When the preview took each new picture from [fromNs] to [toNs]. */
    fun picturesIn(fromNs: Long, toNs: Long): List<Long> = pictures.filter { it in fromNs..toNs }

    /** Waits for the preview's first picture after [fromNs]: when it came. */
    suspend fun pictureAfter(fromNs: Long, timeoutMs: Long = WAIT_MS): Long =
        withTimeout(timeoutMs) {
            while (true) {
                watchPreview()
                pictures.firstOrNull { it >= fromNs }?.let { return@withTimeout it }
                delay(POLL_MS)
            }
            @Suppress("UNREACHABLE_CODE")
            0L
        }

    /** Listens to the preview on screen, passing everything on to its own listener. */
    fun watchPreview() {
        val view = find(activity.window.decorView) { it is TextureView } as TextureView?
        if (view == null || view === watched) return
        val own = view.surfaceTextureListener ?: return
        watched = view
        view.surfaceTextureListener = object : TextureView.SurfaceTextureListener by own {
            override fun onSurfaceTextureUpdated(texture: SurfaceTexture) {
                pictures += System.nanoTime()
                own.onSurfaceTextureUpdated(texture)
            }
        }
    }

    /** Where the control with test tag [tag] is in the window; null when it isn't there. */
    fun boundsOf(tag: String): Rect? = roots(activity.window.decorView).firstNotNullOfOrNull {
        search(it.semanticsOwner.unmergedRootSemanticsNode, tag)?.boundsInWindow
    }

    /** Waits until the control [tag] is on screen: where it is. */
    suspend fun await(tag: String): Rect = withTimeout(WAIT_MS) {
        while (boundsOf(tag) == null) delay(POLL_MS)
        boundsOf(tag)!!
    }

    private fun search(node: SemanticsNode, tag: String): SemanticsNode? =
        if (node.config.getOrNull(SemanticsProperties.TestTag) == tag) {
            node
        } else {
            node.children.firstNotNullOfOrNull { search(it, tag) }
        }

    private fun roots(view: View): List<RootForTest> = buildList {
        if (view is RootForTest) add(view)
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) addAll(roots(view.getChildAt(i)))
        }
    }

    private fun find(view: View, match: (View) -> Boolean): View? {
        if (match(view)) return view
        if (view !is ViewGroup) return null
        return (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it), match) }
    }

    private companion object {
        const val WAIT_MS = 30_000L
        const val POLL_MS = 5L
    }
}
