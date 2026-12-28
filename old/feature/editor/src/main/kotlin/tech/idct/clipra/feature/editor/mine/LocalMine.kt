package tech.idct.clipra.feature.editor.mine

import androidx.compose.runtime.compositionLocalOf
import tech.idct.clipra.core.data.mine.MyCosmos

/** The user's own arrangement and habits; the editor reads them where they matter. */
val LocalMine = compositionLocalOf { MyCosmos() }
