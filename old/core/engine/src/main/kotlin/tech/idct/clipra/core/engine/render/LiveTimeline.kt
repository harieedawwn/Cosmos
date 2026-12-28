package tech.idct.clipra.core.engine.render

/**
 * The timeline a [LayerCompositor] draws, which an edit replaces between two pictures: the shaders,
 * textures and decoders stay as they are. The compositor reads [current] as it starts a picture, so
 * of several edits in between only the newest is drawn. The size and the frame rate never change;
 * those take a compositor of their own.
 */
class LiveTimeline(first: RenderTimeline) {
    @Volatile
    var current: RenderTimeline = first
        set(value) {
            require(fits(value)) { "Another size or frame rate needs another compositor" }
            field = value
        }

    /** The timeline of the last finished picture; null before the first. */
    @Volatile
    var drawn: RenderTimeline? = null
        internal set

    fun fits(timeline: RenderTimeline): Boolean = timeline.width == current.width &&
        timeline.height == current.height && timeline.frameRate == current.frameRate
}
