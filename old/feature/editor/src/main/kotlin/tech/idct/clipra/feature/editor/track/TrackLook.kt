package tech.idct.clipra.feature.editor.track

/** The ways the phone draws the same timeline. Sizes in dp. */
enum class TrackLook(
    /** The times above the rows. */
    val ruler: Float,
    /** The layers' names at the left; the clips run under the playhead beside them. */
    val gutter: Float,
    /** How tall every row is; null where it depends on what the row holds. */
    val height: Float?,
) {
    /** Edit: one main track, what lies over it above, the sounds below. */
    Tracks(ruler = TrackModel.RULER, gutter = 0f, height = null),

    /** Effect: a row for each layer in its order, with its name. */
    Layers(ruler = TrackModel.RULER, gutter = 118f, height = 36f),

    /** One clip and its keyframes, over the panel that moves it. */
    Strip(ruler = 0f, gutter = 0f, height = 32f),
}
