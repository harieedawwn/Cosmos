package tech.idct.clipra.feature.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import tech.idct.clipra.core.designsystem.ClipraTheme
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.TextSpec
import tech.idct.clipra.feature.editor.timeline.FilmstripLoader
import tech.idct.clipra.feature.editor.timeline.TimelineActions
import tech.idct.clipra.feature.editor.timeline.WaveformLoader
import tech.idct.clipra.feature.editor.track.TrackPictures
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

/** The project of docs/ref/ui-1: flowers, a title, a picture above the main track, and music. */
internal object PhoneScene {
    private const val SEC = 1_000_000L

    private fun media(id: String, kind: MediaKind) = MediaAsset(
        id,
        "content://$id",
        kind,
        "$id.mp4",
        durationUs = 60 * SEC,
        width = 1080,
        height = 1920,
        hasAudio = kind == MediaKind.Video,
    )

    private fun clip(id: String, type: ClipType, start: Double, length: Double, media: String?) =
        Clip(
            id = id,
            type = type,
            startUs = (start * SEC).toLong(),
            durationUs = (length * SEC).toLong(),
            source = media?.let { MediaRef(it, 0, (length * SEC).toLong()) },
        )

    val project = Project(
        id = "garden",
        name = "Vườn cánh bướm",
        media = listOf(
            media("white", MediaKind.Video),
            media("pink", MediaKind.Video),
            media("music", MediaKind.Audio),
        ),
        layers = listOf(
            Layer(
                "L1",
                clips = listOf(
                    clip("first", ClipType.Video, 0.0, 5.8, "white"),
                    clip("middle", ClipType.Video, 5.8, 4.4, "pink"),
                    clip("last", ClipType.Video, 10.2, 13.8, "white"),
                ),
            ),
            Layer("L2", clips = listOf(clip("song", ClipType.Audio, 0.0, 24.0, "music"))),
            Layer("L3", clips = listOf(clip("over", ClipType.Video, 8.4, 3.2, "white"))),
            Layer(
                "L4",
                clips = listOf(
                    clip("title", ClipType.Text, 5.5, 4.4, null)
                        .copy(text = TextSpec("Sáng nay ngoài vườn")),
                ),
            ),
        ),
    )

    val state = EditorUiState(
        project = project,
        loaded = true,
        canUndo = true,
        playheadUs = 8 * SEC,
        dpPerSecond = 40f,
    )

    fun callbacks(timeline: TimelineActions = timeline()) = EditorCallbacks(
        onClose = {}, onExport = {}, onTool = {}, onPlayPause = {}, onUndo = {}, onRedo = {},
        onPickVisual = {}, onPickAudio = {}, onPickReplacement = {}, onSplit = {},
        onDuplicate = {}, onDelete = {}, onFreeze = {}, onExtract = {}, onLayers = {},
        onCrop = {}, onDismissMessage = {},
        timeline = timeline,
    )

    fun timeline(onSelect: (String?) -> Unit = {}, onSeek: (Long) -> Unit = {}) =
        TimelineActions(onSeek, {}, onSelect, { _, _, _ -> }, { _, _, _ -> }, {})

    /** A piece of the reference picture, which has the flowers the reference shows. */
    private fun flower(x: Int, y: Int, width: Int, height: Int): Bitmap {
        val sheet = BitmapFactory.decodeFile("../../docs/ref/ui-1-home-edit-petal-color.png")
        return Bitmap.createBitmap(sheet, x, y, width, height)
    }

    fun pictures(context: Context, folder: File): TrackPictures {
        val cache = MediaCache(folder)
        val flowers = mapOf(
            "pink" to flower(40, 484, 150, 96),
            "white" to flower(222, 484, 150, 96),
        )
        for ((media, picture) in flowers) {
            val files = (0..24).map { cache.filmstripFrame(media, it) } + cache.thumbnail(media)
            files.forEach { file ->
                file.parentFile!!.mkdirs()
                file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            }
        }
        cache.waveform("music").apply { parentFile!!.mkdirs() }.writeBytes(
            ByteArray(60 * 50) { i ->
                (40 + 150 * abs(sin(i / 5.0) * sin(i / 23.0))).toInt().toByte()
            },
        )
        return TrackPictures(FilmstripLoader(context, cache), WaveformLoader(context, cache))
    }

    @Composable
    fun Preview() {
        Box(Modifier.fillMaxSize()) {
            Image(
                flower(516, 98, 186, 336).asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    @Composable
    fun Scaled(fontScale: Float, content: @Composable () -> Unit) {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, fontScale),
        ) { ClipraTheme(content = content) }
    }
}
