package tech.idct.clipra

import tech.idct.clipra.core.data.mine.MyCosmos
import tech.idct.clipra.core.data.mine.PadPace
import tech.idct.clipra.core.data.mine.PreviewLook
import tech.idct.clipra.core.designsystem.feel.Feel
import tech.idct.clipra.core.designsystem.feel.PadFeel
import tech.idct.clipra.core.designsystem.theme.Accents
import tech.idct.clipra.core.engine.preview.PreviewTuning

/** Hands the user's choices to what reads its numbers from an object of its own. */
internal fun MyCosmos.apply() {
    Feel.haptics = haptics
    Feel.pad = when (padPace) {
        PadPace.Slow -> PadFeel().faster(Feel.PAD_SLOW)
        PadPace.Normal -> PadFeel()
        PadPace.Fast -> PadFeel().faster(Feel.PAD_FAST)
    }
    Accents.choose(editAccent, effectAccent)
    PreviewTuning.quality = when (preview) {
        PreviewLook.Auto -> PreviewTuning.Quality.Auto
        PreviewLook.Sharp -> PreviewTuning.Quality.Sharp
        PreviewLook.Light -> PreviewTuning.Quality.Light
    }
}
