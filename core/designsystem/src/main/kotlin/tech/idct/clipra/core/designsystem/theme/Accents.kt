package tech.idct.clipra.core.designsystem.theme

import androidx.annotation.StringRes
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import tech.idct.clipra.core.designsystem.R

/** A colour a mode can take, chosen to lie well on its silk; [on] is for what stands on it. */
class Accent(
    /** Kept in the user's choices: never change one. */
    val id: String,
    @param:StringRes val label: Int,
    val color: Color,
    val on: Color,
    internal val hover: Color,
    internal val edge: Color,
)

/** The accents of both modes. The first of each is Cosmos's own; a new one is one line. */
object Accents {
    val edit = listOf(
        Accent(
            "orange",
            R.string.designsystem_accent_orange,
            EditColors.accent,
            EditColors.onAccent,
            EditColors.accentHover,
            EditColors.accentSelectedBorder,
        ),
        accent("amber", R.string.designsystem_accent_amber, 0xFFFFBE45, 0xFF2A1A00, 0xFF7A5C24),
        accent("coral", R.string.designsystem_accent_coral, 0xFFFF7E6B, 0xFF2E0A04, 0xFF7A3D33),
        accent("blossom", R.string.designsystem_accent_blossom, 0xFFFF9DB4, 0xFF31101B, 0xFF7A4A58),
    )
    val effect = listOf(
        Accent(
            "violet",
            R.string.designsystem_accent_violet,
            EffectColors.accent,
            EffectColors.onAccent,
            EffectColors.accentHover,
            EffectColors.accentSelectedBorder,
        ),
        accent("orchid", R.string.designsystem_accent_orchid, 0xFFBE94FF, 0xFF1C0A36, 0xFF5F4A85),
        accent("sky", R.string.designsystem_accent_sky, 0xFF6DB8FF, 0xFF04192C, 0xFF355E85),
        accent("lilac", R.string.designsystem_accent_lilac, 0xFFEB9CF2, 0xFF2C0A30, 0xFF744A78),
    )

    fun of(mode: CosmosMode): List<Accent> = if (mode == CosmosMode.Edit) edit else effect

    /** The mode's accent called [id], or its own when there is none. */
    fun find(mode: CosmosMode, id: String): Accent =
        of(mode).firstOrNull { it.id == id } ?: of(mode).first()

    private var chosenEdit by mutableStateOf(edit.first())
    private var chosenEffect by mutableStateOf(effect.first())

    /** Paints both modes everywhere at once. */
    fun choose(editId: String, effectId: String) {
        chosenEdit = find(CosmosMode.Edit, editId)
        chosenEffect = find(CosmosMode.Effect, effectId)
    }

    // Made once for a choice, not in every composition that asks for a palette.
    internal val editColors by derivedStateOf { EditColors.painted(chosenEdit) }
    internal val effectColors by derivedStateOf { EffectColors.painted(chosenEffect) }

    private fun ClipraColors.painted(accent: Accent): ClipraColors =
        if (accent.color == this.accent) {
            this
        } else {
            copy(
                accent = accent.color,
                accentHover = accent.hover,
                onAccent = accent.on,
                accentSelectedBorder = accent.edge,
                button = accent.color,
                onButton = accent.on,
            )
        }

    private fun accent(id: String, @StringRes label: Int, color: Long, on: Long, edge: Long) =
        Accent(id, label, Color(color), Color(on), Color(color), Color(edge))
}
