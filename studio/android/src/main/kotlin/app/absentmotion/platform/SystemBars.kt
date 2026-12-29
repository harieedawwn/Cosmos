package app.absentmotion.platform

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge

/**
 * Edge-to-edge system bar controller separating status and navigation bar contrast
 * so Home can use white status icons over silk with dark nav buttons over cream,
 * while Editor uses white icons/buttons over dark ground (zero scrim strip).
 */
internal object SystemBars {
    private const val CLEAR = 0

    private var statusScreen = true
    private var navScreen = true
    var cover: Boolean? = null
        private set

    private val statusLight get() = cover ?: statusScreen
    private val navLight get() = cover ?: navScreen

    private val status = SystemBarStyle.auto(CLEAR, CLEAR) { !statusLight }
    private val navigation = SystemBarStyle.auto(CLEAR, CLEAR) { !navLight }

    fun screen(activity: ComponentActivity, light: Boolean, navLight: Boolean = light) {
        statusScreen = light
        navScreen = navLight
        activity.enableEdgeToEdge(status, navigation)
    }

    fun cover(activity: ComponentActivity, light: Boolean?) {
        cover = light
        activity.enableEdgeToEdge(status, navigation)
    }
}
