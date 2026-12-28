package app.absentmotion.library

import app.absentmotion.engine.EngineThread
import app.absentmotion.export.ExportSettings
import app.absentmotion.platform.encodeRgba
import app.absentmotion.model.Scene
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

internal const val OfficialPackMaxBytes = 8L shl 20

private const val PRESET_PROBES = 5
private const val PRESET_PROBE_SIDE = 64
private const val PRESET_PICTURE_SIDE = 512

internal fun keepCached(cached: File, bytes: ByteArray): Boolean {
    val dir = cached.parentFile ?: return false
    dir.mkdirs()
    val prefix = "part-${cached.name}.".take(24)
    val part = try {
        File.createTempFile(prefix, ".part", dir)
    } catch (_: IOException) {
        return false
    }
    return try {
        part.writeBytes(bytes)
        part.renameTo(cached) || (cached.delete() && part.renameTo(cached))
    } catch (_: IOException) {
        false
    } finally {
        part.delete()
    }
}

internal suspend fun renderPresetPicture(engine: EngineThread, scene: Scene): ByteArray? {
    val layers = scene.layers.takeIf { it.isNotEmpty() } ?: return null
    val start = layers.minOf { it.startTime }.coerceAtLeast(0)
    val span = (layers.maxOf { it.endTime } - start).coerceAtLeast(0)
    val times = List(PRESET_PROBES) { start + (span * (2L * it + 1) / (2 * PRESET_PROBES)).toInt() }
    val long = maxOf(scene.width, scene.height, 1)
    fun size(edge: Int) = (edge * scene.width / long).coerceAtLeast(1) to (edge * scene.height / long).coerceAtLeast(1)
    val (probeWidth, probeHeight) = size(PRESET_PROBE_SIDE)
    val (width, height) = size(PRESET_PICTURE_SIDE)
    val pixels = engine.exportSession(scene) {
        val sums = times.map { still(it, probeWidth, probeHeight)?.let(::opacitySum) ?: -1L }
        val best = sums.indices.maxBy { sums[it] }
        if (sums[best] > 0) still(times[best], width, height) else null
    } ?: return null
    return ByteArrayOutputStream().also { encodeRgba(pixels, width, height, ExportSettings(minOf(width, height), scene.fps), null, it) }.toByteArray()
}

private fun opacitySum(rgba: ByteArray): Long {
    var sum = 0L
    for (i in 3 until rgba.size step 4) sum += rgba[i].toInt() and 0xff
    return sum
}
