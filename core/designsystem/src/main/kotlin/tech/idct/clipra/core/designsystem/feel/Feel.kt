package tech.idct.clipra.core.designsystem.feel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Every number that decides how touching Cosmos feels. Change them here and nowhere else. */
object Feel {
    /** How long a finger rests on a clip before the petals open. */
    const val HOLD_MS = 250L

    /** How far a finger may shake while it rests, in dp. */
    const val HOLD_SLOP_DP = 10f

    /** The finger chooses petals once it is this far from where it held, in dp. */
    const val PETAL_LEAVE_DP = 20f

    /** Each petal starts this long after the one before it, and takes this long to open. */
    const val PETAL_STAGGER_MS = 15
    const val PETAL_OPEN_MS = 170

    /** The accent sliding across the mode switch, and the tray's silk crossfading with it. */
    const val MODE_SWITCH_MS = 200

    /** A panel rising out of the tray. */
    const val PANEL_MS = 180

    /** A pressed control shrinks to this. */
    const val PRESS_SCALE = 0.94f

    /** An edge on the timeline jumps to a cut or the playhead from this far, in dp. */
    const val SNAP_DP = 8f

    /** How fast a timeline flung by the finger slows down: more stops sooner. */
    const val FLING_FRICTION = 1.6f

    /** Shaking the phone for a note: this strong, in g, back and forth this often, within this. */
    const val SHAKE_G = 2.2f
    const val SHAKE_TURNS = 4
    const val SHAKE_WITHIN_MS = 1_200L

    /** Two or three fingers that come and go within this time are a tap. */
    const val FINGERS_TAP_MS = 300L

    /** In the arranging view a tool leaves its place once the finger rests on it this long. */
    const val PICK_UP_MS = 140L

    /** The line under the preview catches on its usual place from this far, in dp. */
    const val LINE_SNAP_DP = 10f

    /** The pad slower and faster than usual. */
    const val PAD_SLOW = 0.6f
    const val PAD_FAST = 1.6f

    /** Tracks lower and taller than usual, as the user likes them. */
    const val TRACK_THIN = 0.8f
    const val TRACK_LARGE = 1.3f

    /** Whether Cosmos touches back at all; the user's choice. */
    var haptics by mutableStateOf(true)

    /** The precision pad's numbers; a state, so the debug sliders change them while it is used. */
    var pad by mutableStateOf(PadFeel())
}

/**
 * How the precision pad turns finger movement into value (docs/spec/product.md, Precision pad):
 * [slowGain] units per dp up to [slowSpeed] dp/s, [midGain] at [midSpeed], [fastGain] from
 * [fastSpeed], eased in between, with the speed smoothed over [smoothingMs].
 */
data class PadFeel(
    val slowGain: Float = 0.15f,
    val midGain: Float = 1f,
    val fastGain: Float = 2.5f,
    val slowSpeed: Float = 40f,
    val midSpeed: Float = 400f,
    val fastSpeed: Float = 1200f,
    val smoothingMs: Float = 50f,
    /** A value resting on a snap point stays there for this much more finger movement, in dp. */
    val snapReleaseDp: Float = 6f,
) {
    /** The same pad, going [times] as far for the same finger. */
    fun faster(times: Float) =
        copy(slowGain = slowGain * times, midGain = midGain * times, fastGain = fastGain * times)
}
