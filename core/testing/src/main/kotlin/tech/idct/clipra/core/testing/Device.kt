package tech.idct.clipra.core.testing

import android.app.Activity
import android.graphics.Insets
import android.graphics.Rect
import android.view.DisplayCutout
import android.view.View
import android.view.WindowInsets
import org.robolectric.RuntimeEnvironment
import java.util.Locale

/**
 * The windows every screen has to fit, in Vietnamese: small phones with large text, a large
 * phone in both system themes, a phone on its side, half a screen and a tablet. [insets] are what
 * the system covers, in dp (left, top, right, bottom), and [hole] the camera's side of it.
 */
enum class Device(
    private val size: String,
    val fontScale: Float,
    private val insets: Rect,
    private val hole: Rect? = null,
    private val density: Int = 2,
) {
    Phone320("w320dp-h640dp", 1.3f, Rect(0, 24, 0, 48)),
    Phone360("w360dp-h800dp", 1.3f, Rect(0, 32, 0, 24), Rect(168, 4, 192, 28)),
    Phone430("w430dp-h932dp", 1f, Rect(0, 36, 0, 24), Rect(203, 6, 227, 30)),
    Phone430Night("w430dp-h932dp-night", 1f, Rect(0, 36, 0, 48), Rect(203, 6, 227, 30)),
    Sideways("w800dp-h360dp-land", 1f, Rect(32, 24, 48, 0), Rect(4, 168, 28, 192)),
    HalfScreen("w360dp-h390dp", 1f, Rect(0, 32, 0, 0), Rect(168, 4, 192, 28)),
    Tablet("w1280dp-h800dp-land", 1f, Rect(0, 24, 0, 32), density = 1),
    ;

    /** Call before the content is set. */
    fun use() {
        RuntimeEnvironment.setQualifiers("vi-$size-${if (density == 2) "xhdpi" else "mdpi"}")
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    /** Tells the content of [activity] what the system covers; call once it is set, on main. */
    fun cover(activity: Activity) {
        fun px(r: Rect) = Insets.of(
            r.left * density,
            r.top * density,
            r.right * density,
            r.bottom * density,
        )
        val content = activity.findViewById<View>(android.R.id.content)
        val status = Rect(0, insets.top, 0, 0)
        val bar = Rect(0, 0, insets.right, insets.bottom)
        val built = WindowInsets.Builder()
            .setInsets(WindowInsets.Type.statusBars(), px(status))
            .setInsets(WindowInsets.Type.navigationBars(), px(bar))
        if (hole != null) {
            val left = hole.left < hole.top
            val safe = if (left) Rect(insets.left, 0, 0, 0) else status
            val at = Rect(
                hole.left * density,
                hole.top * density,
                hole.right * density,
                hole.bottom * density,
            )
            built.setDisplayCutout(
                DisplayCutout(
                    px(safe),
                    at.takeIf { left },
                    at.takeIf { !left },
                    null,
                    null,
                ),
            )
            built.setInsets(WindowInsets.Type.displayCutout(), px(safe))
        }
        content.dispatchApplyWindowInsets(built.build())
    }
}
