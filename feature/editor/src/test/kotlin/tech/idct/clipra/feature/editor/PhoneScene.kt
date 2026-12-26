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
import tech.idct.clipra.core.designsystem.theme.CosmosMode
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Curve
import tech.idct.clipra.core.model.Keyframe
import tech.idct.clipra.core.model.Keyframed
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.ShapeKind
import tech.idct.clipra.core.model.ShapeSpec
import tech.idct.clipra.core.model.TextSpec
import tech.idct.clipra.core.model.Transform
import tech.idct.clipra.feature.editor.mine.QuickActions
import tech.idct.clipra.feature.editor.timeline.FilmstripLoader
import tech.idct.clipra.feature.editor.timeline.TimelineActions
import tech.idct.clipra.feature.editor.timeline.WaveformLoader
import tech.idct.clipra.feature.editor.track.TrackPictures
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

/** The project of docs/ref/ui-1: flowers, a title, a picture above the main track, and music. */
internal object PhoneScene {
    /** The middle of the main track, in dp: under the ruler, the words and the picture. */
    const val MAIN_Y = 24 + 38 + 38 + 26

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

    private fun key(second: Double, x: Float, y: Float) =
        Keyframe((second * SEC).toLong(), Transform(x = x, y = y), Curve.Smooth)

    private fun Clip.moving(vararg keys: Keyframe<Transform>) =
        copy(transform = Keyframed(Transform(fit = transform.value.fit), keys.toList()))

    /** The layers of docs/ref/ui-2: a title and a circle that move over two pictures. */
    val effectProject = project.copy(
        media = listOf(
            media("white", MediaKind.Video).copy(displayName = "Hoa trắng"),
            media("pink", MediaKind.Video).copy(displayName = "Hoa hồng"),
        ),
        layers = listOf(
            Layer(
                "E1",
                clips = listOf(
                    clip("rose", ClipType.Video, 5.8, 12.0, "pink").moving(key(0.3, 0f, 0f)),
                ),
            ),
            Layer("E2", clips = listOf(clip("daisy", ClipType.Video, 8.0, 9.0, "white"))),
            Layer(
                "E3",
                clips = listOf(
                    clip("circle", ClipType.Shape, 6.8, 2.9, null)
                        .copy(shape = ShapeSpec.new(ShapeKind.Oval))
                        .moving(key(0.6, 0f, 0.2f), key(2.0, 0f, 0f)),
                ),
            ),
            Layer(
                "E4",
                clips = listOf(
                    clip("headline", ClipType.Text, 6.2, 6.0, null)
                        .copy(text = TextSpec("Sáng nay ngoài vườn"))
                        .moving(
                            key(0.3, -0.35f, 0.35f),
                            key(1.7, 0f, -0.3375f),
                            key(3.2, 0f, -0.3375f),
                        ),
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

    fun callbacks(timeline: TimelineActions = timeline(), quick: QuickActions = QuickActions()) =
        EditorCallbacks(
            onClose = {}, onExport = {}, onTool = {}, onPlayPause = {}, onUndo = {}, onRedo = {},
            onPickVisual = {}, onPickAudio = {}, onPickReplacement = {}, onSplit = {},
            onDuplicate = {}, onDelete = {}, onFreeze = {}, onExtract = {}, onLayers = {},
            onCrop = {}, onDismissMessage = {},
            timeline = timeline,
            quick = quick,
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

    /** Stands for every effect: they are drawn by the phone's graphics chip. */
    val effectPicture by lazy { flower(60, 484, 96, 96) }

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
    fun Scaled(
        fontScale: Float,
        mode: CosmosMode = CosmosMode.Edit,
        content: @Composable () -> Unit,
    ) {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, fontScale),
        ) { ClipraTheme(mode = mode, content = content) }
    }
}
