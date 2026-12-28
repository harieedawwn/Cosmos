package tech.idct.clipra.core.model

/**
 * What the screen in front would say about itself, for a note the user makes on it. Screens leave
 * a way to ask here; nothing is read until a note is made. Ask on the main thread.
 */
object OnScreen {
    /** The mode, the selection and the like, by name; null while no screen has more to say. */
    @Volatile
    var details: (() -> Map<String, String>)? = null

    /** Whether the preview in front plays. */
    @Volatile
    var playing: (() -> Boolean)? = null
}
