package tech.idct.clipra.feature.editor.tools

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import tech.idct.clipra.core.data.mine.Arranged
import tech.idct.clipra.core.data.mine.Arrangement
import tech.idct.clipra.core.data.mine.Bar
import tech.idct.clipra.core.data.mine.MyCosmos
import tech.idct.clipra.core.data.mine.arrange
import tech.idct.clipra.core.data.mine.fillPlaces

/** What can lie on a bar: a [tool], a [group] that opens its own row, or a petal. */
class BarItem(
    val id: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    val group: ToolGroup? = null,
    val tool: EditTool? = null,
)

private fun List<EditTool>.items() = map { BarItem(it.id, it.label, it.icon, tool = it) }

/** The six groups, and in the drawer every tool in them, for who wants one within reach. */
private val EditItems: List<BarItem> =
    ToolGroups.map { BarItem(it.id, it.label, it.icon, group = it) } +
        ToolGroups.flatMap { it.tools }.distinctBy { it.id }.items()
private val EffectItems = EffectTools.items()
private val ClipItems = ClipTools.items()

private fun petals(effect: Boolean) = petalsOf(effect).map { BarItem(it.id, it.label, it.icon) }

/** How many petals a flower has. */
private const val PETALS = 6

/** All that [bar] could show, in the order it comes in. */
internal fun itemsOf(bar: Bar): List<BarItem> = when (bar) {
    Bar.Edit -> EditItems
    Bar.Effect -> EffectItems
    Bar.Clip -> ClipItems
    Bar.EditPetals -> petals(effect = false)
    Bar.EffectPetals -> petals(effect = true)
}

/** Six places that are always full, rather than a row that can grow. */
internal val Bar.isPetals get() = this == Bar.EditPetals || this == Bar.EffectPetals

/** [bar] as the user has it: what is on it, and what is in its drawer. */
internal fun MyCosmos.arranged(bar: Bar): Arranged<BarItem> = arranged(bar, bars[bar])

internal fun arranged(bar: Bar, saved: Arrangement?): Arranged<BarItem> {
    val all = itemsOf(bar)
    if (bar.isPetals) return fillPlaces(all.take(PETALS), all, saved) { it.id }
    return arrange(all, saved, { it.id }, startsHidden = { bar == Bar.Edit && it.group == null })
}
