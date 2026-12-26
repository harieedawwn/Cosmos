package tech.idct.clipra.core.engine.preview

/** The numbers behind how scrubbing and playing feel, in one place (docs/spec/smoothness.md). */
object PreviewTuning {
    /** A finger still for this long has stopped: the player follows, so that Play starts at once. */
    const val SETTLE_MS = 300L

    /** A picture asked for that didn't come by then is asked for again. */
    const val LOST_MS = 250L
    const val LOST_TIMES = 8

    /** Proxies are made again after this much quiet; filmstrips, cheaper, sooner. */
    const val PROXY_QUIET_MS = 2_000L
    const val STRIP_QUIET_MS = 300L

    /** How long the preview waits for background work to give its decoder back. */
    const val MAKE_ROOM_MS = 1_500L

    /** Ring memory for each video layer: about eleven frames of a 540p proxy. */
    const val RING_BYTES = 24L * 1024 * 1024

    /** The ladder: this share of late frames goes down a step; a clean stretch climbs back. */
    const val LADDER_WINDOW_MS = 2_000L
    const val LADDER_LATE_SHARE = 0.1f
    const val LADDER_CLEAN_MS = 3_000L
    val LADDER_SIDES = listOf(540, 360)

    /** Thermal headroom from which the ladder goes down before the phone slows itself. */
    const val HOT = 0.95f

    /** How sharp the preview is; the export is always full quality. */
    enum class Quality {
        /** As sharp as the phone can play without late frames. */
        Auto,

        /** [SHARP_SIDE] always, even when frames come late. */
        Sharp,

        /** The lowest step of the ladder: smoothest, and cooler. */
        Light,
    }

    /** The person's choice; a preview takes it up when it is next built, as when a project opens. */
    @Volatile
    var quality = Quality.Auto

    const val SHARP_SIDE = 720

    /** The preview's short side at [quality]; [auto] is the ladder's. */
    fun shortSide(auto: Int): Int = when (quality) {
        Quality.Auto -> auto
        Quality.Sharp -> SHARP_SIDE
        Quality.Light -> LADDER_SIDES.last()
    }

    /**
     * Changes not measured on the phone yet, each off until its number improves
     * (docs/perf/p02.md). SmokeActivity's `--es tune` turns them on by name.
     */
    enum class Switch {
        /** Proxies and filmstrips wait while the preview plays or is scrubbed. */
        Background,

        /** 540p proxies on small phones, with a key frame every 8 frames. */
        Proxies,

        /** Scrubbing draws on the canvas shown already instead of seeking the player. */
        Redraw,

        /** The layers' decoders seek side by side. */
        Together,

        /** Frames passed on the way to a scrubbed one are kept, for dragging back. */
        Ring,

        /** An opening project's preview starts without the wait meant for bursts of edits. */
        OpenAtOnce,

        /** The preview's resolution goes down when frames come late or the phone is hot. */
        Ladder,
    }

    @Volatile
    private var on: Set<Switch> = emptySet()

    fun isOn(switch: Switch): Boolean = switch in on

    /** Turns on the switches in [names], separated by commas, or all of them for `all`. */
    fun set(names: String) {
        on = if (names == "all") {
            Switch.entries.toSet()
        } else {
            names.split(',').filter { it.isNotBlank() }.map { Switch.valueOf(it.trim()) }.toSet()
        }
    }
}
