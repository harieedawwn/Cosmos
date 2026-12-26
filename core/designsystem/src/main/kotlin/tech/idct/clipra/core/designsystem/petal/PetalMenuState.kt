package tech.idct.clipra.core.designsystem.petal

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.theme.CosmosMode

/**
 * One petal. Its place in the list is its place in the flower and never changes; a command that
 * can do nothing for what was held is there but not [enabled]. [color] paints the petal in the
 * colour of the mode it leads to.
 */
class Petal(
    val id: String,
    val label: String,
    @param:DrawableRes val icon: Int,
    val enabled: Boolean = true,
    val color: CosmosMode? = null,
    val run: () -> Unit,
)

/**
 * The petal menu while it is open. The gesture that opened it goes on driving it ([slide],
 * [release]) from wherever it began, so the finger never has to lift. All places are in dp.
 */
@Stable
class PetalMenuState(private val onTick: () -> Unit = {}) {
    var petals by mutableStateOf<List<Petal>>(emptyList())
        private set

    /** What the heart says, such as the clip's length. */
    var heart by mutableStateOf("")
        private set

    /** The flower's middle in the area it is drawn in; null while it is closed. */
    var center by mutableStateOf<Offset?>(null)
        private set

    /** The petal under the finger. */
    var chosen by mutableStateOf<Int?>(null)
        private set

    /** The flower's last middle, for drawing it while it closes. */
    internal var last = Offset.Zero
        private set

    /** Set by the layer the menu is drawn in: its size in dp, its corner and a dp in pixels. */
    var area = Size.Zero
    internal var corner = Offset.Zero
    internal var px = 1f

    /** A place in the window's root, in pixels, as the menu counts it. */
    fun fromRoot(at: Offset): Offset = (at - corner) / px

    /** Where the hold was, until the finger has really moved from it: only then may it choose. */
    private var held: Offset? = null

    val isOpen: Boolean get() = center != null

    fun open(at: Offset, heart: String, petals: List<Petal>) {
        val middle = PetalGeometry.place(at, area)
        this.petals = petals
        this.heart = heart
        chosen = null
        held = at
        last = middle
        center = middle
    }

    /** The finger, still down since the hold, is at [at]. */
    fun slide(at: Offset) {
        val middle = center ?: return
        // Near an edge a petal opens under the finger; a shake must not run it.
        held?.let { if ((at - it).getDistance() < Feel.PETAL_LEAVE_DP) return }
        held = null
        choose(PetalGeometry.petalAt(at - middle))
    }

    /** The finger lifted: runs the petal under it, or leaves the menu open for a tap. */
    fun release() {
        held = null
        chosen?.let(::pick)
    }

    /** The gesture was taken away; nothing runs. */
    fun cancel() = close()

    /** A finger on the open menu, after the first one lifted. */
    fun press(at: Offset) {
        val middle = center ?: return
        val from = at - middle
        choose(PetalGeometry.petalAt(from)?.takeIf { from.getDistance() <= PetalGeometry.REACH })
    }

    /** That finger lifted at [at]: on a petal it runs it, on the heart or outside it closes. */
    fun tap(at: Offset) {
        press(at)
        val petal = chosen
        when {
            petal != null -> pick(petal)

            // A petal that is off is still part of the flower.
            isOff(at) -> Unit

            else -> close()
        }
    }

    /** Runs petal [index] at once, as from a list. */
    fun run(index: Int) = pick(index)

    fun close() {
        center = null
        chosen = null
    }

    private fun isOff(at: Offset): Boolean {
        val from = at - (center ?: return false)
        val petal = PetalGeometry.petalAt(from) ?: return false
        return from.getDistance() <= PetalGeometry.REACH && petals.getOrNull(petal) != null
    }

    private fun choose(petal: Int?) {
        val next = petal?.takeIf { petals.getOrNull(it)?.enabled == true }
        if (next == chosen) return
        chosen = next
        if (next != null) onTick()
    }

    private fun pick(index: Int) {
        val petal = petals.getOrNull(index) ?: return
        close()
        petal.run()
    }
}
