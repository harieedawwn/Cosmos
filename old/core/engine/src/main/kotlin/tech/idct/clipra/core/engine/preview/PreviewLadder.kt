package tech.idct.clipra.core.engine.preview

/**
 * The preview's resolution, by how playing goes: a step down when many frames come late or the
 * phone gets hot, a step back up after a clean stretch. Sound and the export never change. The
 * GL thread reports frames; the main thread reads [shortSide] when it next builds the preview.
 */
internal class PreviewLadder(private val sides: List<Int> = PreviewTuning.LADDER_SIDES) {
    private var step = 0
    private var windowFromMs = NONE
    private var lastMs = NONE
    private var lastLateMs = NONE
    private var frames = 0
    private var late = 0

    val shortSide: Int
        @Synchronized get() = sides[step]

    /** Playing starts: the wait before its first frame counts for nothing. */
    @Synchronized
    fun start() {
        windowFromMs = NONE
        lastMs = NONE
        lastLateMs = NONE
        frames = 0
        late = 0
    }

    /** A frame was drawn at [nowMs]; one comes every [intervalMs] when none is late. */
    @Synchronized
    fun onFrame(nowMs: Long, intervalMs: Float) {
        val before = lastMs
        lastMs = nowMs
        if (before == NONE) {
            windowFromMs = nowMs
            lastLateMs = nowMs
            return
        }
        frames++
        if (nowMs - before > intervalMs * LATE) {
            late++
            lastLateMs = nowMs
        }
        if (nowMs - windowFromMs >= PreviewTuning.LADDER_WINDOW_MS) {
            if (late > frames * PreviewTuning.LADDER_LATE_SHARE) move(1)
            windowFromMs = nowMs
            frames = 0
            late = 0
        }
        if (nowMs - lastLateMs >= PreviewTuning.LADDER_CLEAN_MS) {
            move(-1)
            lastLateMs = nowMs
        }
    }

    /** The phone's thermal headroom, 1 where it slows itself; NaN when it doesn't say. */
    @Synchronized
    fun onHeadroom(headroom: Float) {
        if (headroom >= PreviewTuning.HOT) move(1)
    }

    private fun move(by: Int) {
        step = (step + by).coerceIn(sides.indices)
    }

    private companion object {
        const val NONE = Long.MIN_VALUE

        /** A frame this many intervals after the one before is late. */
        const val LATE = 1.5f
    }
}
