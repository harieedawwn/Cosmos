package tech.idct.clipra.feature.editor.mine

import tech.idct.clipra.core.data.mine.MyCosmos
import tech.idct.clipra.feature.editor.EditorMessage

/** What the quick hands and the user's own choices do, apart from the tools. */
class QuickActions(
    /** Opens the panel last used for this kind of clip. */
    val onLastPanel: (clipId: String) -> Unit = {},
    /** Shows the picture as it was shot while true. */
    val onOriginal: (Boolean) -> Unit = {},
    /** Plays the chosen clip round and round until paused. */
    val onLoop: () -> Unit = {},
    val onJump: (later: Boolean) -> Unit = {},
    /** Picks up the look of the chosen clip: the clips tapped next get it. */
    val onCopyLook: () -> Unit = {},
    val onLookForAll: () -> Unit = {},
    val onLookDone: () -> Unit = {},
    /** Gives the chosen clip an effect or a look, or its cut a transition. */
    val onEffect: (type: String) -> Unit = {},
    val onTransition: (type: String) -> Unit = {},
    /** Says what a command found by its name still needs. */
    val onSay: (EditorMessage) -> Unit = {},
    val onChange: (change: (MyCosmos) -> MyCosmos) -> Unit = {},
)
