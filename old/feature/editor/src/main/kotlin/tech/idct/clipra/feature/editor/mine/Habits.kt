package tech.idct.clipra.feature.editor.mine

import tech.idct.clipra.core.data.mine.MyCosmos
import tech.idct.clipra.core.data.mine.OpenIn
import tech.idct.clipra.core.data.mine.TrackHeight
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.theme.CosmosMode

/** How tall the rows of the timeline are beside the usual. */
internal val TrackHeight.scale: Float
    get() = when (this) {
        TrackHeight.Thin -> Feel.TRACK_THIN
        TrackHeight.Normal -> 1f
        TrackHeight.Large -> Feel.TRACK_LARGE
    }

/** The mode a project from home opens in. */
internal val MyCosmos.startMode: CosmosMode
    get() = when (openIn) {
        OpenIn.Edit -> CosmosMode.Edit
        OpenIn.Effect -> CosmosMode.Effect
        OpenIn.Last -> if (lastEffect) CosmosMode.Effect else CosmosMode.Edit
    }
