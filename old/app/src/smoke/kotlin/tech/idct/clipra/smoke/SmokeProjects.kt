package tech.idct.clipra.smoke

import android.content.Context
import android.media.MediaExtractor
import android.net.Uri
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import tech.idct.clipra.core.data.project.OpenProjects
import tech.idct.clipra.core.data.project.ProjectRepository
import tech.idct.clipra.core.engine.export.ExportManager
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.engine.media.MediaImporter
import tech.idct.clipra.core.engine.media.MediaInspector
import tech.idct.clipra.core.engine.media.Proxies
import tech.idct.clipra.core.engine.media.ProxyWorker
import tech.idct.clipra.core.engine.preview.ProjectWarmUp
import tech.idct.clipra.core.model.Clip
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.Covers
import tech.idct.clipra.core.model.Effect
import tech.idct.clipra.core.model.Format
import tech.idct.clipra.core.model.Keyframed
import tech.idct.clipra.core.model.Layer
import tech.idct.clipra.core.model.Mask
import tech.idct.clipra.core.model.MaskShape
import tech.idct.clipra.core.model.MediaAsset
import tech.idct.clipra.core.model.MediaKind
import tech.idct.clipra.core.model.MediaRef
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.Transform
import java.io.File
import java.nio.ByteBuffer
import javax.inject.Inject

/** Makes and removes the projects a smoke run edits, from the videos the script pushed. */
class SmokeProjects @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val importer: MediaImporter,
    private val cache: MediaCache,
    private val repository: ProjectRepository,
    private val open: OpenProjects,
    val proxies: Proxies,
    val exports: ExportManager,
    val warmUp: ProjectWarmUp,
) {
    /** The script's videos, clip1.mp4 to clip3.mp4. */
    fun videos(): List<Uri> = context.getExternalFilesDir(null)!!
        .listFiles { file -> file.name.matches(Regex("clip\\d\\.mp4")) }
        .orEmpty().sortedBy { it.name }.map(Uri::fromFile)

    /** The files of `scripts/phone/compat.sh`, by name. */
    fun compatFiles(): List<Uri> = File(context.getExternalFilesDir(null), "compat")
        .listFiles().orEmpty().filter { it.isFile }.sortedBy { it.name }.map(Uri::fromFile)

    /** Three seconds of [asset] alone, from the end of a long one, where seeking is hardest. */
    suspend fun alone(asset: MediaAsset): Project {
        val photo = asset.kind == MediaKind.Photo
        val lengthUs = if (photo) ALONE_US else minOf(ALONE_US, asset.durationUs)
        val fromUs = if (photo) 0 else (asset.durationUs - lengthUs) * 5 / 6
        val clip = Clip(
            "alone",
            if (photo) ClipType.Photo else ClipType.Video,
            0,
            lengthUs,
            MediaRef(asset.id, fromUs, fromUs + lengthUs),
        )
        return save("$NAME file", listOf(asset), listOf(Layer("L1", clips = listOf(clip))))
    }

    /** Imports [videos] as the editor does, which queues their proxies. */
    suspend fun import(videos: List<Uri>): List<MediaAsset> = videos.map { importer.import(it) }

    fun hasProxy(asset: MediaAsset): Boolean = cache.proxy(asset.id).exists()

    /** The size, key frames and frames of [asset]'s proxy, as `540x960 key 162/1290`. */
    fun proxyKind(asset: MediaAsset): String {
        val file = cache.proxy(asset.id).takeIf { it.exists() } ?: return "none"
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.path)
            val video = (0 until extractor.trackCount).first {
                extractor.getTrackFormat(it).getString("mime").orEmpty().startsWith("video/")
            }
            val format = extractor.getTrackFormat(video)
            extractor.selectTrack(video)
            var frames = 0
            var keys = 0
            while (extractor.sampleTime >= 0) {
                frames++
                if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) keys++
                extractor.advance()
            }
            return "${format.getInteger("width")}x${format.getInteger("height")} " +
                "key $keys/$frames ${file.length() / 1024} KB"
        } finally {
            extractor.release()
        }
    }

    /** Deletes what earlier runs left of [videos], so that this run imports them afresh. */
    suspend fun forget(videos: List<Uri>) = withContext(Dispatchers.IO) {
        videos.forEach { uri ->
            val id = MediaInspector.inspect(context, uri).id
            WorkManager.getInstance(context).cancelAllWorkByTag(ProxyWorker.tag(id)).result.get()
            val root = cache.proxy(id).parentFile!!.parentFile!!
            root.walkTopDown().filter { it.isFile && it.name.startsWith(id) }.toList()
                .forEach(File::delete)
        }
        repository.observeRecent().first().filter { it.name.startsWith(NAME) }
            .forEach { open.delete(it.id) }
    }

    /** The three clips one after the other on one layer. */
    suspend fun inARow(media: List<MediaAsset>): Project {
        val clips = media.mapIndexed { i, asset ->
            Clip("row-$i", ClipType.Video, i * ROW_US, ROW_US, MediaRef(asset.id, 0, ROW_US))
        }
        return save("$NAME 1 layer", media, listOf(Layer("L1", clips = clips)))
    }

    /** The three clips over each other for 42 s, with two masks: the targets' heavy case. */
    suspend fun stacked(media: List<MediaAsset>): Project {
        val places = listOf(
            Transform(),
            Transform(x = 0.2f, y = -0.25f, scale = 0.5f),
            Transform(x = -0.25f, y = 0.3f, scale = 0.35f),
        )
        val covers = listOf(Covers.MOSAIC, Covers.BLUR, null)
        val layers = media.mapIndexed { i, asset ->
            val lengthUs = minOf(STACK_US, asset.durationUs)
            val clip = Clip(
                "stack-$i",
                ClipType.Video,
                0,
                lengthUs,
                MediaRef(asset.id, 0, lengthUs),
                transform = Keyframed(places[i]),
                effects = listOfNotNull(covers[i]?.let { Effect(it, 1f) }),
                mask = covers[i]?.let { Mask(MaskShape.Oval, feather = 0.05f, effect = it) },
            )
            Layer("L${i + 1}", clips = listOf(clip))
        }
        return save("$NAME 3 layers", media, layers)
    }

    /** The project with its edits so far, shared with the editor that has it open. */
    suspend fun session(id: String) = open.acquire(id)!!

    suspend fun release(id: String) = open.release(id)

    private suspend fun save(name: String, media: List<MediaAsset>, layers: List<Layer>): Project {
        val project = repository.create(name, Format()).copy(media = media, layers = layers)
        repository.save(project)
        return project
    }

    /** Reads every sample of the exported video: the last picture's time, in seconds. */
    suspend fun readToEnd(uri: Uri): Double = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            val video = (0 until extractor.trackCount).first {
                extractor.getTrackFormat(it).getString("mime").orEmpty().startsWith("video/")
            }
            extractor.selectTrack(video)
            val buffer = ByteBuffer.allocate(SAMPLE_BYTES)
            var lastUs = -1L
            while (extractor.readSampleData(buffer, 0) >= 0) {
                lastUs = maxOf(lastUs, extractor.sampleTime)
                extractor.advance()
            }
            lastUs / 1e6
        } finally {
            extractor.release()
        }
    }

    /** Copies the export beside the report, for the script to decode, and out of the Gallery. */
    suspend fun takeOut(uri: Uri) = withContext(Dispatchers.IO) {
        val copy = File(context.getExternalFilesDir(null), "export.mp4")
        context.contentResolver.openInputStream(uri)!!.use { input ->
            copy.outputStream().use { input.copyTo(it) }
        }
        context.contentResolver.delete(uri, null, null)
    }

    private companion object {
        const val NAME = "Smoke test"
        const val ROW_US = 14_000_000L
        const val ALONE_US = 3_000_000L
        const val STACK_US = 42_000_000L
        const val SAMPLE_BYTES = 8 * 1024 * 1024
    }
}
