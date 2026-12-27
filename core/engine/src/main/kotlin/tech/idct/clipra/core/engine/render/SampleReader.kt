package tech.idct.clipra.core.engine.render

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteBuffer

/**
 * The compressed frames of the video at [path], for [FrameDecoder]. All times are the file's, not
 * the extractor's, which the codec is fed and gives back (#437): see [toFile].
 */
internal class SampleReader(context: Context, path: String) {
    private val extractor = MediaSources.open(context, path)
    private val offset: TrackOffset
    val format: MediaFormat

    /**
     * Whether the file's frames come in the order they show. Without it nobody knows from the times
     * read so far which frame shows at a moment.
     */
    var inOrder = false
        private set
    private var lastUs = NONE

    init {
        try {
            val track = checkNotNull(extractor.videoTrack()) { "No picture in $path" }
            offset = extractor.selectTimed(context, path, track)
            format = extractor.getTrackFormat(track)
        } catch (e: Throwable) {
            extractor.release()
            throw e
        }
    }

    /** The time of the next frame; null at the end of the file. */
    val nextUs: Long? get() = extractor.sampleTime.takeIf { it >= 0 }?.let(offset::toFile)

    fun toFile(codecUs: Long): Long = offset.toFile(codecUs)

    /** Reads the first frames' times, for [inOrder]; seek before reading on. */
    fun look() {
        var before = Long.MIN_VALUE
        inOrder = true
        repeat(ORDER_FRAMES) {
            val us = extractor.sampleTime
            if (us < 0) return
            if (us < before) {
                inOrder = false
                return
            }
            before = us
            extractor.advance()
        }
    }

    /** Goes to the key frame that the frame at [timeUs] is decoded from: its time, or null. */
    fun seek(timeUs: Long): Long? {
        lastUs = NONE
        return extractor.seekToKeyFrameOf(offset.toExtractor(timeUs))?.let(offset::toFile)
    }

    /**
     * Whether a key frame between the next frame and [timeUs] makes a jump there shorter than
     * decoding on. When there is none, the reader stays where it was.
     */
    fun hasKeyFrameAhead(timeUs: Long): Boolean {
        val nextUs = extractor.sampleTime
        if (nextUs < 0) return false
        val keyUs = extractor.seekToKeyFrameOf(offset.toExtractor(timeUs))
        if (keyUs != null && keyUs > nextUs) return true
        extractor.seekTo(nextUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        while (extractor.sampleTime in 0 until nextUs) extractor.advance()
        return false
    }

    /** Hands the next frame, put in [into], to [feed] with the codec's time for it; false at the end. */
    fun read(into: ByteBuffer, feed: (size: Int, codecUs: Long) -> Unit): Boolean {
        val size = extractor.readSampleData(into, 0)
        if (size < 0) return false
        val us = extractor.sampleTime
        feed(size, us)
        // B-frames that begin later in the file than [look] looked.
        if (lastUs != NONE && us < lastUs) inOrder = false
        lastUs = us
        extractor.advance()
        return true
    }

    fun release() = extractor.release()

    private companion object {
        const val NONE = Long.MIN_VALUE

        /** A file with B-frames shows the first of them by then. */
        const val ORDER_FRAMES = 16
    }
}
