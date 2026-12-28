package tech.idct.clipra.core.data.mine

import tech.idct.clipra.core.model.AspectRatio
import tech.idct.clipra.core.model.FrameRate

enum class TrackHeight { Thin, Normal, Large }

enum class PadPace { Slow, Normal, Fast }

/** The side of the timeline the + button stands on. */
enum class AddSide { Left, Right }

/** The mode a project opens in from home. */
enum class OpenIn { Edit, Effect, Last }

enum class PreviewLook { Auto, Sharp, Light }

/** What can be arranged, each on its own. */
enum class Bar { Edit, Effect, Clip, EditPetals, EffectPetals }

/** How the window is held; the preview's share is remembered for each. */
enum class Hold { Upright, Sideways }

/**
 * Everything the user has made their own ("Cosmos của tôi"). The defaults here are the only ones.
 * A colour, a transition and a tool are kept by id, so what a later version doesn't know, or no
 * longer has, falls back by itself.
 */
data class MyCosmos(
    val trackHeight: TrackHeight = TrackHeight.Normal,
    val padPace: PadPace = PadPace.Normal,
    val snapping: Boolean = true,
    val haptics: Boolean = true,
    val addSide: AddSide = AddSide.Right,
    /** Hold the preview, double tap a clip, taps with two and three fingers. */
    val gestures: Boolean = true,
    /** Holding play plays the chosen clip round and round. */
    val holdToLoop: Boolean = true,
    /** Tapping twice beside the clips goes to the cut on that side. */
    val jumpToCut: Boolean = true,
    /** The last commands used stand under the empty search. */
    val recentCommands: Boolean = true,
    val photoSeconds: Int = 3,
    /** The transition new clips on the main track get between them; null for none. */
    val transition: String? = null,
    /** What a new project starts with; null leaves it to the New project screen. */
    val ratio: AspectRatio? = null,
    val frameRate: FrameRate? = null,
    val openIn: OpenIn = OpenIn.Edit,
    val preview: PreviewLook = PreviewLook.Auto,
    /** How the preview does on this phone, in two lines over it. */
    val measures: Boolean = false,
    /** The accents, by the id the design system gives them; empty for the mode's own. */
    val editAccent: String = "",
    val effectAccent: String = "",
    /** The preview's share of the room it divides with the timeline; missing for the default. */
    val shares: Map<Hold, Float> = emptyMap(),
    val bars: Map<Bar, Arrangement> = emptyMap(),
    /** Remembered, not chosen: the mode used last, each kind of clip's last panel, commands. */
    val lastEffect: Boolean = false,
    val lastPanels: Map<String, String> = emptyMap(),
    val recent: List<String> = emptyList(),
) {
    companion object {
        val PHOTO_SECONDS = listOf(1, 2, 3, 5, 8)
        const val RECENT = 6
    }
}
