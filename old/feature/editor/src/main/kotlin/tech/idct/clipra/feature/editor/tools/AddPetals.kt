package tech.idct.clipra.feature.editor.tools

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import tech.idct.clipra.core.designsystem.icon.ClipraIcons
import tech.idct.clipra.core.designsystem.petal.Petal
import tech.idct.clipra.feature.editor.EditorCallbacks
import tech.idct.clipra.feature.editor.R

internal class AddPetal(
    val id: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    val run: EditorCallbacks.() -> Unit,
)

/** What the button under the layers adds, clockwise from the top. */
internal val AddPetals = listOf(
    AddPetal("add-text", R.string.editor_tool_text, ClipraIcons.Text) { onAddText() },
    AddPetal("add-visual", R.string.editor_add_visual, ClipraIcons.Image) { onPickLayer() },
    AddPetal("add-shape", R.string.editor_clip_shape, ClipraIcons.Shape) { onAddShape() },
    AddPetal("add-adjustment", R.string.editor_add_adjustment, ClipraIcons.Color) {
        onAddAdjustment()
    },
    AddPetal("add-sound", R.string.editor_tool_audio, ClipraIcons.Music) { onPickAudio() },
    AddPetal("add-voice", R.string.editor_add_voiceover, ClipraIcons.Microphone) { onVoiceover() },
)

internal fun addPetals(names: Map<String, String>, callbacks: EditorCallbacks): List<Petal> =
    AddPetals.map { petal ->
        Petal(petal.id, names.getValue(petal.id), petal.icon) { petal.run(callbacks) }
    }
