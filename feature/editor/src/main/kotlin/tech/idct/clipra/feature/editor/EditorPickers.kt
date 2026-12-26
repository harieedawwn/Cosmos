package tech.idct.clipra.feature.editor

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind

/** The pickers the editor opens; each gives what was picked to the view model. */
internal class EditorPickers(
    val visual: () -> Unit,
    /** Videos and photos for a layer of their own, at the playhead. */
    val layer: () -> Unit,
    /** Sounds, also taken from videos that aren't in the project. */
    val audio: () -> Unit,
    val replacement: () -> Unit,
    /** The file of missing media (#216), in the picker that fits it. */
    val missing: (MediaAsset) -> Unit,
    val record: () -> Unit,
)

private val pictures =
    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)

/**
 * Photos and videos come from the system photo picker, or from the system file picker on phones
 * without it: the picker Google Play services offers there gives links that don't last (#226).
 * With [pickMedia] the editor opens on it once: a project made by the tablet's "Import from
 * Gallery" (#71) or by Home's "Auto captions" (#231), which with [autoCaptions] leads on to Auto
 * captions. A project made from a share (#338) takes the [shared] items in, once.
 */
@Composable
internal fun rememberEditorPickers(
    viewModel: EditorViewModel,
    pickMedia: Boolean,
    autoCaptions: Boolean,
    shared: List<String>,
): EditorPickers {
    val context = LocalContext.current
    var captionsAfterPick by rememberSaveable { mutableStateOf(false) }
    val pickVisual = rememberLauncherForActivityResult(PickMultipleMedia()) {
        viewModel.import(it, thenCaptions = captionsAfterPick)
        captionsAfterPick = false
    }
    val pickLayer = rememberLauncherForActivityResult(PickMultipleMedia()) {
        viewModel.importAbove(it)
    }
    var picked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(pickMedia) {
        if (pickMedia && !picked) {
            picked = true
            captionsAfterPick = autoCaptions
            pickVisual.launch(pictures)
        }
    }
    var sharedTaken by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(shared) {
        if (shared.isNotEmpty() && !sharedTaken) {
            sharedTaken = true
            viewModel.importShared(shared)
        }
    }
    val pickAudio =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
            viewModel.importSound(it)
        }
    val pickReplacement = rememberLauncherForActivityResult(PickMedia()) {
        it?.let(viewModel::replace)
    }
    val findMissing = rememberMissingPicker(viewModel)
    // The microphone is asked for only when a voiceover starts recording (#41).
    val askMicrophone =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                viewModel.startRecording()
            } else {
                viewModel.say(EditorMessage.NeedsMicrophone)
            }
        }
    return remember(viewModel) {
        EditorPickers(
            visual = { pickVisual.launch(pictures) },
            layer = { pickLayer.launch(pictures) },
            audio = { pickAudio.launch(arrayOf("audio/*", "video/*")) },
            replacement = { pickReplacement.launch(pictures) },
            missing = findMissing,
            record = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    viewModel.startRecording()
                } else {
                    askMicrophone.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
        )
    }
}

/**
 * Opens the picker that fits missing media: photos or videos as Add media picks them, sounds from
 * the system file picker. What it was opened for is kept while the picker is in front (the editor
 * can be recreated meanwhile).
 */
@Composable
private fun rememberMissingPicker(viewModel: EditorViewModel): (MediaAsset) -> Unit {
    var relinking by rememberSaveable { mutableStateOf<String?>(null) }
    val relinkPicked = { uri: Uri? ->
        val mediaId = relinking
        relinking = null
        if (uri != null && mediaId != null) viewModel.relink(mediaId, uri)
    }
    val pickVisual = rememberLauncherForActivityResult(PickMedia(), relinkPicked)
    val pickSound =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), relinkPicked)
    return remember(viewModel) {
        { asset: MediaAsset ->
            relinking = asset.id
            when (asset.kind) {
                MediaKind.Video -> pickVisual.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                )

                MediaKind.Photo -> pickVisual.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )

                MediaKind.Audio -> pickSound.launch(arrayOf("audio/*"))
            }
        }
    }
}
