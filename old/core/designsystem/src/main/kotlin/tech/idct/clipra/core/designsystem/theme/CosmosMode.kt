package tech.idct.clipra.core.designsystem.theme

import androidx.annotation.DrawableRes
import tech.idct.clipra.core.designsystem.R

/** The two ways to work on one project, each with its fold of silk (docs/DESIGN.md). */
enum class CosmosMode(@param:DrawableRes val silk: Int, @param:DrawableRes val traySilk: Int) {
    Edit(R.drawable.silk_orange, R.drawable.tray_orange),
    Effect(R.drawable.silk_violet, R.drawable.tray_violet),
}
