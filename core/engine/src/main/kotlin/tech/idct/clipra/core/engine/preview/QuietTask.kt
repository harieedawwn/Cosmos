package tech.idct.clipra.core.engine.preview

/**
 * Work that waits until nothing was edited or dragged for [quietMs]: [ask] for it, [touch] puts it
 * off, [now] does it at once and [drop] forgets it. It runs once however often it was asked for.
 * Use it on one thread; [after] runs a task on that thread later.
 */
internal class QuietTask(
    private val quietMs: Long,
    private val after: (delayMs: Long, task: () -> Unit) -> Unit,
    private val run: () -> Unit,
) {
    var isDue = false
        private set

    /** Counts what happens, so that an old timer does nothing. */
    private var turn = 0

    fun ask() {
        isDue = true
        val mine = ++turn
        after(quietMs) { if (mine == turn) now() }
    }

    fun touch() {
        if (isDue) ask()
    }

    fun now() {
        if (!isDue) return
        drop()
        run()
    }

    fun drop() {
        isDue = false
        turn++
    }
}
