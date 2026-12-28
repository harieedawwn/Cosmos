package tech.idct.clipra.feature.export

import android.content.Context
import androidx.core.content.edit
import tech.idct.clipra.core.engine.export.ExportState
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.export.ExportSettings
import tech.idct.clipra.core.model.export.VideoCodec
import kotlin.math.roundToInt

/**
 * How fast this phone exports, learned from its own finished exports, so Export can say how long
 * the next one takes. Before the first there is nothing to go by, and it says nothing.
 */
class ExportPace(context: Context) {
    private val store = context.getSharedPreferences("export_pace", Context.MODE_PRIVATE)
    private var running: ExportState.Running? = null
    private var countedMs = 0L
    private var lastMs = 0L

    /** Follows the export through its states; [nowMs] is a clock that only goes forward. */
    fun watch(state: ExportState, nowMs: Long) {
        val before = running
        when (state) {
            is ExportState.Running -> {
                if (before ==
                    null
                ) {
                    countedMs = 0
                } else if (!before.paused) {
                    countedMs += nowMs - lastMs
                }
                lastMs = nowMs
                running = state
            }

            is ExportState.Done -> {
                if (before != null && !before.paused) countedMs += nowMs - lastMs
                if (before != null && countedMs > 0) learn(before)
                running = null
            }

            else -> running = null
        }
    }

    /** About how many seconds [settings] take for [project]; null until this phone has shown. */
    fun seconds(project: Project, settings: ExportSettings): Int? {
        val pace = store.getFloat(settings.codec.name, 0f)
        if (pace <= 0f) return null
        val size = settings.outputSize(project)
        val frames = project.durationUs / 1_000_000f * settings.frameRate.fps
        return (frames * size.width * size.height / pace).roundToInt().coerceAtLeast(1)
    }

    /** Pixels a second of [export], for its codec; the last export counts, as phones change. */
    private fun learn(export: ExportState.Running) {
        val pixels = export.framesTotal.toFloat() * export.width * export.height
        val codec: VideoCodec = export.settings.codec
        store.edit { putFloat(codec.name, pixels / (countedMs / 1000f)) }
    }
}
