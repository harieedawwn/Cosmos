package tech.idct.clipra.core.engine.preview

/** The numbers behind how scrubbing and playing feel, in one place (docs/spec/smoothness.md). */
object PreviewTuning {
    /**
     * Changes not measured on the phone yet, each off until its number improves
     * (docs/perf/p02.md). SmokeActivity's `--es tune` turns them on by name.
     */
    enum class Switch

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
