package tech.idct.clipra.feedback

import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import tech.idct.clipra.BuildConfig
import java.io.File
import java.util.concurrent.TimeUnit

/** The phone as it is now, by name. Nothing here says whose phone it is. */
internal fun phoneState(context: Context): Map<String, String> = buildMap {
    // Some phones refuse some of it; a note without one line is still a note.
    fun put(name: String, value: () -> Any?) {
        runCatching(value).getOrNull()?.let { put(name, it.toString()) }
    }
    put("app") { "${BuildConfig.VERSION_NAME} ${BuildConfig.BUILD_TYPE}" }
    put("phone") { "${Build.MANUFACTURER} ${Build.MODEL}" }
    put("android") { "${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT})" }
    val screen = context.resources.configuration
    put("window") { "${screen.screenWidthDp} x ${screen.screenHeightDp} dp" }
    put("density") { screen.densityDpi }
    put("fontScale") { screen.fontScale }
    put("language") { screen.locales[0].toLanguageTag() }
    put("freeSpaceMb") { context.filesDir.usableSpace / MB }
    val memory = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(memory)
    put("memoryFreeMb") { memory.availMem / MB }
    put("memoryMb") { memory.totalMem / MB }
    put("memoryLow") { memory.lowMemory }
    val runtime = Runtime.getRuntime()
    put("appMemoryMb") { (runtime.totalMemory() - runtime.freeMemory()) / MB }
    val battery = context.getSystemService(BatteryManager::class.java)
    put("battery") { battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) }
    put("charging") { battery.isCharging }
    val power = context.getSystemService(PowerManager::class.java)
    put("powerSave") { power.isPowerSaveMode }
    put("heat") { power.currentThermalStatus }
}

/** The last lines this app logged as process [pid], written to [file]. */
internal fun writeLog(file: File, pid: Int = android.os.Process.myPid()) {
    runCatching {
        val logcat = ProcessBuilder(
            "logcat",
            "-d",
            "-v",
            "threadtime",
            "-t",
            "$LOG_LINES",
            "--pid=$pid",
        ).redirectErrorStream(true).redirectOutput(file).start()
        // A crash is waiting for this: a stuck logcat must not hold it.
        if (!logcat.waitFor(LOG_WAIT_MS, TimeUnit.MILLISECONDS)) logcat.destroy()
    }
}

private const val MB = 1024 * 1024
private const val LOG_LINES = 200
private const val LOG_WAIT_MS = 1_500L
