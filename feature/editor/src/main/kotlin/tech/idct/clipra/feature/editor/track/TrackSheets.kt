package tech.idct.clipra.feature.editor.track

import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * The timeline as ready pictures: pieces as wide as the view, side by side along the time, each
 * recorded once. While only the playhead moves, a frame moves the pieces in view and draws over
 * them what stands still or follows the view. A frame records one piece at most, the next ones
 * ahead of time. While anything else changes with every frame (the zoom, a clip in the hand) the
 * timeline is drawn as it is without them.
 */
internal class TrackSheets(private val graphics: GraphicsContext) : RememberObserver {
    private class Sheet(val layer: GraphicsLayer) {
        var place = NOWHERE
        var pictures = 0

        /**
         * Where the sheet stands, its own: a layer may run its drawing again long after it was
         * recorded, when the system took its display list or a screenshot draws in software.
         */
        var view: TrackState? = null
    }

    private val sheets = ArrayList<Sheet>(COUNT)

    /** What the sheets show; when any of it changes they are all old. */
    private var model: TrackModel? = null
    private var choice: TrackChoice? = null
    private var painter: TrackPainter? = null
    private var dps = 0f
    private var scroll = 0f
    private var size = Size.Zero
    private var density = 0f

    /** Draws once more: a sheet in view still lacks a picture that has come. */
    private var again by mutableIntStateOf(0)

    /** How many sheets were recorded, for tests. */
    var recorded = 0
        private set

    fun DrawScope.draw(
        painter: TrackPainter,
        model: TrackModel,
        state: TrackState,
        choice: TrackChoice,
    ) {
        again
        state.holding {
            if (!drawSheets(painter, model, state, choice)) {
                with(painter) { draw(model, state, choice) }
            }
        }
    }

    /** False when the frame has to be drawn without sheets. */
    private fun DrawScope.drawSheets(
        painter: TrackPainter,
        model: TrackModel,
        state: TrackState,
        choice: TrackChoice,
    ): Boolean {
        val same = isSame(painter, model, state, choice, this)
        if (!same || state.drag != null) {
            for (i in sheets.indices) sheets[i].place = NOWHERE
            return false
        }
        val gutter = model.look.gutter * density
        val width = (size.width - gutter).toInt()
        val height = size.height.toInt()
        if (width <= 0 || height <= 0 || state.size.width <= 0f) return false
        // Whole pixels: the pieces stay sharp and meet without a seam.
        val origin = (state.x(0) * density).roundToInt()
        val left = gutter.toInt()
        val first = Math.floorDiv(left - origin, width)
        val last = Math.floorDiv(this.size.width.toInt() - 1 - origin, width)
        val version = painter.pictures.version
        val old = firstOld(first, last, version)
        if (old != NOWHERE) record(old, first, painter, model, state, choice, width, height)
        for (place in first..last) {
            val sheet = at(place) ?: return false
            if (sheet.pictures != version) again++
        }
        clipRect(left = gutter) {
            for (place in first..last) {
                val layer = at(place)!!.layer
                layer.topLeft = IntOffset(origin + place * width, 0)
                drawLayer(layer)
            }
        }
        with(painter) { drawOver(model, state, choice) }
        return true
    }

    /** The place to record now: in view and missing, in view and old, then one to each side. */
    private fun firstOld(first: Int, last: Int, version: Int): Int {
        for (place in first..last) if (at(place) == null) return place
        for (place in first..last) if (at(place)!!.pictures != version) return place
        if (at(last + 1) == null) return last + 1
        if (first > 0 && at(first - 1) == null) return first - 1
        return NOWHERE
    }

    private fun at(place: Int): Sheet? {
        for (i in sheets.indices) if (sheets[i].place == place) return sheets[i]
        return null
    }

    private fun DrawScope.record(
        place: Int,
        first: Int,
        painter: TrackPainter,
        model: TrackModel,
        state: TrackState,
        choice: TrackChoice,
        width: Int,
        height: Int,
    ) {
        val sheet = at(place) ?: free(first)
        sheet.place = place
        sheet.pictures = painter.pictures.version
        // A view of its own on the timeline, whose left edge is the sheet's.
        val view = sheet.view?.takeIf { it.look == model.look }
            ?: TrackState(state.playheadUs, state.dpPerSecond, model.look).also { sheet.view = it }
        view.size = Size(width / density, height / density)
        view.scroll = state.scroll
        val dps = state.dpNow
        val startUs = place.toDouble() * width / density / dps * 1_000_000
        val middleUs = view.middle.toDouble() / dps * 1_000_000
        view.holdAt((startUs + middleUs).roundToLong(), dps)
        // A density of its own: the short form hands this scope to itself as its density.
        val same = Density(density, fontScale)
        sheet.layer.record(same, layoutDirection, IntSize(width, height)) {
            with(painter) { drawSheet(model, view, choice) }
        }
        recorded++
    }

    /** A sheet to write on: a new one while there are few, else the one farthest from view. */
    private fun free(first: Int): Sheet {
        if (sheets.size < COUNT) {
            val layer = graphics.createGraphicsLayer()
            layer.compositingStrategy = CompositingStrategy.Offscreen
            layer.clip = true
            return Sheet(layer).also { sheets += it }
        }
        var far = sheets[0]
        for (i in sheets.indices) {
            val sheet = sheets[i]
            if (sheet.place == NOWHERE) return sheet
            if (abs(sheet.place - first) > abs(far.place - first)) far = sheet
        }
        return far
    }

    /** Whether nothing the sheets show has changed since the last frame. */
    private fun isSame(
        painter: TrackPainter,
        model: TrackModel,
        state: TrackState,
        choice: TrackChoice,
        scope: DrawScope,
    ): Boolean {
        val same = this.painter === painter && this.model === model && this.choice === choice &&
            dps == state.dpNow && scroll == state.scroll && size == scope.size &&
            density == scope.density
        this.painter = painter
        this.model = model
        this.choice = choice
        dps = state.dpNow
        scroll = state.scroll
        size = scope.size
        density = scope.density
        return same
    }

    override fun onRemembered() = Unit

    override fun onAbandoned() = onForgotten()

    override fun onForgotten() {
        for (sheet in sheets) graphics.releaseGraphicsLayer(sheet.layer)
        sheets.clear()
    }

    private companion object {
        /** Two in view and one to each side. */
        const val COUNT = 4
        const val NOWHERE = Int.MIN_VALUE
    }
}

@Composable
internal fun rememberTrackSheets(): TrackSheets {
    val graphics = LocalGraphicsContext.current
    return remember(graphics) { TrackSheets(graphics) }
}
