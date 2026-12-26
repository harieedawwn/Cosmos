package tech.idct.clipra.feedback

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import tech.idct.clipra.core.designsystem.feel.Feel

/**
 * Tells a phone shaken on purpose from one carried, tapped or put down: strong pushes, each
 * against the one before, several in a short time.
 */
internal class ShakeDetector {
    private var x = 0f
    private var y = 0f
    private var z = 0f
    private val turns = ArrayDeque<Long>()

    /** Takes a push in g at [timeMs]; true when it completes a shake. */
    fun push(nowX: Float, nowY: Float, nowZ: Float, timeMs: Long): Boolean {
        if (nowX * nowX + nowY * nowY + nowZ * nowZ < Feel.SHAKE_G * Feel.SHAKE_G) return false
        val turned = nowX * x + nowY * y + nowZ * z < 0
        val first = x == 0f && y == 0f && z == 0f
        x = nowX
        y = nowY
        z = nowZ
        if (first || turned) turns.addLast(timeMs)
        while (turns.isNotEmpty() && timeMs - turns.first() > Feel.SHAKE_WITHIN_MS) {
            turns.removeFirst()
        }
        if (turns.size < Feel.SHAKE_TURNS) return false
        turns.clear()
        return true
    }
}

/** Listens for a shake between [start] and [stop], on a thread of its own. */
internal class ShakeListener(context: Context, private val onShake: () -> Unit) :
    SensorEventListener {
    // Asked for once it listens: an activity has no services while it is being made.
    private val sensors by lazy { context.getSystemService(SensorManager::class.java) }
    private var thread: HandlerThread? = null
    private var detector = ShakeDetector()

    fun start() {
        val sensor = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        if (thread != null) return
        detector = ShakeDetector()
        val own = HandlerThread("shake").apply { start() }
        thread = own
        sensors?.registerListener(
            this,
            sensor,
            SensorManager.SENSOR_DELAY_GAME,
            Handler(own.looper),
        )
    }

    fun stop() {
        sensors?.unregisterListener(this)
        thread?.quitSafely()
        thread = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        val g = SensorManager.GRAVITY_EARTH
        if (detector.push(x / g, y / g, z / g, event.timestamp / NS_PER_MS)) onShake()
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit

    private companion object {
        const val NS_PER_MS = 1_000_000
    }
}
