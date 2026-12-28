package tech.idct.clipra.core.engine.render

import android.content.Context
import android.media.MediaCodec
import android.media.MediaFormat
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import androidx.annotation.VisibleForTesting
import tech.idct.clipra.core.engine.media.DecoderTraffic
import tech.idct.clipra.core.engine.preview.PreviewMeter
import tech.idct.clipra.core.engine.preview.PreviewTuning

/**
 * Reads and decodes one video on a thread of its own, for [VideoFrameSource]. It works in two ways:
 *
 * - Running on ([seek], [await]): it keeps up to [LOOKAHEAD] decoded frames ready, for playing.
 * - Chasing one frame ([chase], [awaitChased]), while paused or scrubbed: it decodes up to the frame
 *   asked for and no further. A phone's layers share one video chip; frames decoded ahead for one
 *   layer kept the others' waiting, about 60 decoded for the 12 that were needed.
 */
internal class FrameDecoder(
    context: Context,
    private val path: String,
    private val surface: Surface,
) {
    // Ahead of the codec: a file that can't be opened leaves none behind. From the start of the
    // thread on, the thread owns it and every call that feeds the codec or takes frames out of it.
    private val reader = SampleReader(context, path)
    val format: MediaFormat get() = reader.format

    class Decoded(val index: Int, val timeUs: Long)

    /** Asked for by [chase]: the last frame at or before [targetUs]. */
    private class Chase(
        val targetUs: Long,
        val seek: Boolean,
        /** After a seek its key frame will do, unless that is the one at [shownUs] already. */
        val near: Boolean,
        val shownUs: Long,
    )

    private val lock = Object()

    /** Decoded frames not yet shown or dropped, in order: their output buffers and times. */
    private val decoded = ArrayDeque<Decoded>()
    private var endOfStream = false
    private var seekRequestUs = NONE

    /** The time of the key frame the last seek reached, or [NONE] at the end of the file. */
    private var seekKeyUs = NONE
    private var chased: Chase? = null

    /** The seek asked for is only worth it to a key frame further on than what is read already. */
    private var onlyAhead = false

    /** While playing late: frames with a later one at or before this time are passed over. */
    private var dueUs = NONE

    /** What [chased] came to: a frame at the front of [decoded], or null when there is no newer. */
    private var caught: Decoded? = null
    private var runsOn = true

    private var opened = false
    private var released = false
    private var failure: Throwable? = null

    /** How many frames the codec has put out, shown or not: what reading the file cost. */
    @Volatile
    var decodedFrames = 0L
        private set

    // The decoder thread's own, and the owner's once that has ended.
    private var codec: MediaCodec? = null
    private var started = false
    private var inputDone = false
    private var inputQueued = false
    private val info = MediaCodec.BufferInfo()

    /** The times fed to the codec and not given back yet, and the last one fed. */
    private val inside = ArrayDeque<Long>()
    private var lastFedUs = NONE

    /** Frames fed before a jump that went without a flush: the next ones out, to be dropped. */
    private var stale = 0

    /** Frames the codec wants to be fed after one before it gives that one back. */
    private var lag = 0

    private val thread = Thread({ decode() }, "clipra-decoder")

    init {
        thread.start()
    }

    /** Waits until the codec is there; throws what kept it from opening. */
    fun awaitOpen() = synchronized(lock) {
        while (!opened) {
            failure?.let { throw it }
            lock.wait()
        }
    }

    val hasFailed: Boolean get() = synchronized(lock) { failure != null }

    /**
     * Goes to the key frame before [timeUs]; [awaitSeek] before anything else is asked. With
     * [onlyAhead] it reads on instead when that key frame is behind already: a decoder that is
     * late would only do the same frames twice.
     */
    fun seek(timeUs: Long, onlyAhead: Boolean = false) = synchronized(lock) {
        // One that has to happen isn't lost to one that may.
        this.onlyAhead = onlyAhead && (seekRequestUs == NONE || this.onlyAhead)
        dueUs = NONE
        chased = null
        runsOn = true
        seekRequestUs = timeUs
        lock.notifyAll()
    }

    /** The key frame the seek reached; [NONE] at the end of the file. */
    fun awaitSeek(): Long = synchronized(lock) {
        while (seekRequestUs != NONE) {
            checkRunning()
            lock.wait()
        }
        seekKeyUs
    }

    /** Has the thread look for the frame that shows at [targetUs]; see [Chase]. */
    fun chase(targetUs: Long, seek: Boolean, near: Boolean, shownUs: Long) = synchronized(lock) {
        // A seek asked for and not done yet would be lost: this one has to do it.
        val seeks = seek || seekRequestUs != NONE
        seekRequestUs = NONE
        dueUs = NONE
        caught = null
        chased = Chase(targetUs, seeks, near, shownUs)
        runsOn = false
        lock.notifyAll()
    }

    /** The frame [chase] asked for, or null when the one shown before is it. */
    fun awaitChased(): Decoded? {
        val deadline = SystemClock.uptimeMillis() + DECODE_TIMEOUT_MS
        synchronized(lock) {
            while (chased != null) {
                checkRunning()
                val left = deadline - SystemClock.uptimeMillis()
                check(left > 0) { "The decoder produced no frame" }
                lock.wait(left)
            }
            return caught
        }
    }

    /** Has the frames that follow decoded, so that playing starts at once. */
    fun runOn() = synchronized(lock) {
        runsOn = true
        lock.notifyAll()
    }

    /** Whether a seek or a chase is still under way; throws what ended the decoder. */
    val isLooking: Boolean
        get() = synchronized(lock) {
            checkRunning()
            seekRequestUs != NONE || chased != null
        }

    /**
     * Takes the newest frame at or before [targetUs] that is decoded, for [giveBack]; null when
     * there is none, without waiting. The thread passes over what is late by the time it comes.
     */
    fun takeDue(targetUs: Long): Decoded? = synchronized(lock) {
        checkRunning()
        runsOn = true
        dueUs = targetUs
        passLate()
        lock.notifyAll()
        if (decoded.isEmpty() || decoded.first().timeUs > targetUs) return null
        decoded.removeFirst()
    }

    private fun passLate() {
        while (dueUs != NONE && decoded.size > 1 && decoded[1].timeUs <= dueUs) dropFirst()
    }

    /** The decoded frame at [position], if it is there; throws what ended the decoder. */
    fun peek(position: Int): Decoded? = synchronized(lock) {
        checkRunning()
        decoded.getOrNull(position)
    }

    /** The first decoded frame, if there is one ready. */
    fun first(): Decoded? = synchronized(lock) { decoded.firstOrNull() }

    /**
     * The decoded frame at [position] in the queue, once the decoder has it; null at the end of
     * the stream.
     */
    fun await(position: Int): Decoded? {
        val deadline = SystemClock.uptimeMillis() + DECODE_TIMEOUT_MS
        synchronized(lock) {
            if (!runsOn) runOn()
            while (true) {
                decoded.getOrNull(position)?.let { return it }
                checkRunning()
                if (endOfStream) return null
                val left = deadline - SystemClock.uptimeMillis()
                check(left > 0) { "The decoder produced no frame" }
                lock.wait(left)
            }
        }
    }

    /** Takes the first frame when [wanted] agrees to it and the one after it. */
    fun takeIf(wanted: (Decoded, Decoded?) -> Boolean): Decoded? = synchronized(lock) {
        val next = decoded.firstOrNull() ?: return null
        if (!wanted(next, decoded.getOrNull(1))) return null
        decoded.removeFirst()
        lock.notifyAll()
        next
    }

    /** Takes [frame], the first decoded one, out of the queue, for [giveBack]. */
    fun take(frame: Decoded) = synchronized(lock) {
        check(decoded.removeFirst() === frame)
        lock.notifyAll()
    }

    /** Gives a taken frame's buffer back, onto the surface when it is to be shown. */
    fun giveBack(frame: Decoded, show: Boolean) = codec!!.releaseOutputBuffer(frame.index, show)

    fun release() {
        synchronized(lock) {
            released = true
            lock.notifyAll()
        }
        thread.join()
        // The thread has ended, so its state can be read here.
        try {
            if (started) codec?.stop()
        } catch (e: IllegalStateException) {
            // A decoder can fail as it stops, on a busy device. Its frames were drawn already,
            // and the rest is still to be released.
            Log.w("FrameDecoder", "The decoder failed as it stopped", e)
        }
        codec?.release()
        reader.release()
    }

    private fun checkRunning() {
        failure?.let { throw IllegalStateException("The decoder failed", it) }
    }

    private fun decode() {
        try {
            open()
            while (true) {
                var seekUs = NONE
                val chase = synchronized(lock) {
                    while (!released && chased == null && seekRequestUs == NONE && isFull()) {
                        lock.wait()
                    }
                    if (released) return
                    check(dies?.invoke(path) != true) { "Ended by a test" }
                    seekUs = seekRequestUs
                    chased
                }
                when {
                    chase != null -> trace("cosmos:chase") { run(chase) }

                    seekUs != NONE -> trace("cosmos:seek") {
                        if (isBehind(seekUs)) readOn(seekUs) else goTo(seekUs)
                    }

                    else -> {
                        while (feed()) Unit
                        takeOutput(DEQUEUE_TIMEOUT_US)
                    }
                }
            }
        } catch (e: Throwable) {
            synchronized(lock) {
                failure = e
                lock.notifyAll()
            }
        }
    }

    /** Whether the seek to [timeUs] may be left out, and would lead back. */
    private fun isBehind(timeUs: Long): Boolean =
        synchronized(lock) { onlyAhead } && started && !inputDone && lastFedUs != NONE &&
            !reader.hasKeyFrameAhead(timeUs)

    /** Counts the seek to [timeUs] as done. */
    private fun readOn(timeUs: Long) = synchronized(lock) {
        seekKeyUs = lastFedUs
        if (seekRequestUs == timeUs) seekRequestUs = NONE
        lock.notifyAll()
    }

    /** Whether there is nothing to do ahead. */
    private fun isFull() = !runsOn || !started || endOfStream || decoded.size >= LOOKAHEAD

    private fun open() {
        PreviewMeter.decoderOpened()
        reader.look()
        trace("cosmos:open") {
            DecoderTraffic.shared.open {
                codec?.release()
                codec = null
                createVideoDecoder(format).also {
                    codec = it
                    it.configure(format, surface, null, 0)
                }
            }
        }
        synchronized(lock) {
            opened = true
            lock.notifyAll()
        }
    }

    /** To the key frame before [timeUs]; only a chase [mayJump], playing and exporting never do. */
    private fun goTo(timeUs: Long, mayJump: Boolean = false) {
        // The GL thread waits meanwhile.
        val jumps = mayJump && started && canJump()
        synchronized(lock) {
            // A flush gives the frames held here back to the codec by itself.
            if (jumps) while (decoded.isNotEmpty()) dropFirst() else decoded.clear()
            endOfStream = false
        }
        if (!started) {
            startCodec()
            started = true
        } else if (jumps) {
            stale += inside.size
        } else if (inputQueued) {
            // Flushing before any input would drop the codec-specific data given at configure().
            codec!!.flush()
            stale = 0
            inputQueued = false
        }
        inside.clear()
        lastFedUs = NONE
        val keyUs = reader.seek(timeUs)
        inputDone = false
        synchronized(lock) {
            seekKeyUs = keyUs ?: NONE
            // A newer request may have come meanwhile: that one is still to be done.
            if (seekRequestUs == timeUs) seekRequestUs = NONE
            lock.notifyAll()
        }
    }

    /**
     * Whether the codec can go on at another key frame without a flush, which takes 10 to 25 ms on a
     * Helio G85, more than the frame itself. An H.264 key frame refers to nothing before it. What is
     * still inside has to come out first, so that must be little.
     */
    private fun canJump() = reader.inOrder && !inputDone && stale + inside.size <= MOST_STALE &&
        format.getString(MediaFormat.KEY_MIME) == MediaFormat.MIMETYPE_VIDEO_AVC

    /** A phone out of decoders says so at the first start: background work then gives way. */
    private fun startCodec() {
        var failed = false
        val codec = codec!!
        DecoderTraffic.shared.open {
            if (failed) {
                codec.reset()
                codec.configure(format, surface, null, 0)
            }
            failed = true
            codec.start()
        }
    }

    /** Decodes up to the frame [chase] wants. */
    private fun run(chase: Chase) {
        val ordered = reader.inOrder
        // A picture near a moving finger takes any key frame on the way, and few frames without one.
        val jumpUs = if (chase.near) 0 else JUMP_AHEAD_US
        val far = ordered && lastFedUs != NONE && chase.targetUs - lastFedUs > jumpUs
        val seeks = chase.seek || !started || (far && reader.hasKeyFrameAhead(chase.targetUs))
        if (seeks) goTo(chase.targetUs, mayJump = true)
        val most = if (chase.near) PreviewTuning.NEAR_FRAMES else Int.MAX_VALUE
        val goal = ChaseGoal(chase.targetUs, chase.near && seeks, chase.shownUs, most)
        if (!seeks) {
            synchronized(lock) { decoded.forEach { goal.onFed(it.timeUs) } }
            inside.forEach(goal::onFed)
            if (lastFedUs != NONE && lastFedUs > chase.targetUs) goal.close()
        }
        var extra = 0
        var movedMs = SystemClock.uptimeMillis()
        while (true) {
            // Fed: everything up to the goal; without an order, all the codec takes.
            while (!inputDone && (!ordered || !goal.isSet)) {
                val nextUs = reader.nextUs
                if (ordered && nextUs != null && !goal.wants(nextUs)) break
                if (!feed()) break
                if (!inputDone) goal.onFed(lastFedUs)
                movedMs = SystemClock.uptimeMillis()
            }
            if (inputDone) goal.close()
            if (ordered && goal.isSet && extra < lag && feed()) extra++

            synchronized(lock) {
                if (released || chased !== chase) return
                val done = if (ordered) reached(goal) else passed(chase, seeks)
                if (done || (endOfStream && inside.isEmpty())) {
                    caught = decoded.firstOrNull()?.takeIf { it.timeUs <= chase.targetUs }
                    chased = null
                    lock.notifyAll()
                    return
                }
            }
            if (takeOutput(CHASE_TIMEOUT_US)) {
                movedMs = SystemClock.uptimeMillis()
            } else if (ordered && goal.isSet && !inputDone &&
                SystemClock.uptimeMillis() - movedMs >= HELD_BACK_MS && feed()
            ) {
                // The codec keeps the frame until it sees what follows: next time it gets that.
                extra++
                lag = maxOf(lag, minOf(extra, MOST_LAG))
                movedMs = SystemClock.uptimeMillis()
            }
        }
    }

    /** Drops what comes before the goal; whether the goal is ready, or nothing newer comes. */
    private fun reached(goal: ChaseGoal): Boolean {
        while (decoded.isNotEmpty() && goal.passes(decoded.first().timeUs)) dropFirst()
        return goal.isSet && (goal.us == NONE || decoded.isNotEmpty())
    }

    /** The same by the frames that came out, for a file whose frames aren't in order. */
    private fun passed(chase: Chase, sought: Boolean): Boolean {
        while (decoded.size > 1 && decoded[1].timeUs <= chase.targetUs) dropFirst()
        val first = decoded.firstOrNull() ?: return false
        if (chase.near && sought && first.timeUs != chase.shownUs) return true
        return decoded.last().timeUs > chase.targetUs
    }

    private fun dropFirst() = codec!!.releaseOutputBuffer(decoded.removeFirst().index, false)

    /** Feeds the codec the file's next frame; false when it takes none now or the file is over. */
    private fun feed(): Boolean {
        if (inputDone) return false
        val codec = codec!!
        val index = codec.dequeueInputBuffer(0)
        if (index < 0) return false
        val read = reader.read(codec.getInputBuffer(index)!!) { size, us ->
            codec.queueInputBuffer(index, 0, size, us, 0)
            lastFedUs = reader.toFile(us)
            inside.addLast(lastFedUs)
            inputQueued = true
        }
        if (!read) {
            codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            inputDone = true
        }
        return true
    }

    /** Whether the codec gave something back within [timeoutUs]. */
    private fun takeOutput(timeoutUs: Long): Boolean {
        val codec = codec!!
        val index = codec.dequeueOutputBuffer(info, timeoutUs)
        if (index < 0) return false
        val endsStream = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
        // Some codecs mark their last frame as the end, others an empty buffer after it.
        val isFrame = !endsStream || info.size > 0
        val us = reader.toFile(info.presentationTimeUs)
        synchronized(lock) {
            val isStale = isFrame && stale > 0
            if (isFrame) {
                if (isStale) stale-- else inside.remove(us)
                decodedFrames++
            }
            if (isFrame && !isStale) {
                decoded.addLast(Decoded(index, us))
                if (chased == null) passLate()
            } else {
                codec.releaseOutputBuffer(index, false)
            }
            if (endsStream) {
                endOfStream = true
                inside.clear()
            }
            lock.notifyAll()
        }
        return true
    }

    companion object {
        /** Says for a file whether its decoder dies now, for tests. */
        @VisibleForTesting
        @Volatile
        var dies: ((path: String) -> Boolean)? = null

        const val NONE = Long.MIN_VALUE

        /**
         * Decoded frames kept ready. The GL thread never waits for more than three of the
         * codec's output buffers at once (the one shown, then the one sent on or the next one,
         * and one more), as many as decoding frame by frame on the GL thread held.
         */
        const val LOOKAHEAD = 2
        private const val DEQUEUE_TIMEOUT_US = 10_000L
        private const val DECODE_TIMEOUT_MS = 5_000L

        /** From this far ahead on it is worth looking for a key frame on the way. */
        private const val JUMP_AHEAD_US = 200_000L
        private const val MOST_STALE = 3
        private const val CHASE_TIMEOUT_US = 2_000L

        /**
         * A codec that gave nothing for this long is waiting for more frames. One frame takes up to
         * 40 ms while the phone's clocks are low, and longer when three layers share the chip.
         */
        private const val HELD_BACK_MS = 80L
        private const val MOST_LAG = 8
    }
}
