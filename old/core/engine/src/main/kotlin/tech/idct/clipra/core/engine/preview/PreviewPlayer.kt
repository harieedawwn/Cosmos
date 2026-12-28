package tech.idct.clipra.core.engine.preview

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.CompositionPlayer
import tech.idct.clipra.core.engine.media.DecoderTraffic
import tech.idct.clipra.core.engine.media.MediaCache
import tech.idct.clipra.core.engine.media.ProjectMediaResolver
import tech.idct.clipra.core.engine.media.ProxyGenerator
import tech.idct.clipra.core.engine.render.CanvasClips
import tech.idct.clipra.core.engine.render.CompositionFactory
import tech.idct.clipra.core.engine.render.CompositionPlan
import tech.idct.clipra.core.engine.render.DrawnValues
import tech.idct.clipra.core.engine.render.LayerCompositor
import tech.idct.clipra.core.engine.render.LiveEdits
import tech.idct.clipra.core.engine.render.LiveTimeline
import tech.idct.clipra.core.engine.render.ProjectRender
import tech.idct.clipra.core.engine.render.RenderSource
import tech.idct.clipra.core.engine.render.RenderTimeline
import tech.idct.clipra.core.engine.render.drawn
import tech.idct.clipra.core.engine.render.trace
import tech.idct.clipra.core.model.ClipType
import tech.idct.clipra.core.model.ColorGrade
import tech.idct.clipra.core.model.Cutout
import tech.idct.clipra.core.model.Effect
import tech.idct.clipra.core.model.Format
import tech.idct.clipra.core.model.Mask
import tech.idct.clipra.core.model.OnScreen
import tech.idct.clipra.core.model.Project
import tech.idct.clipra.core.model.ShapeSpec
import tech.idct.clipra.core.model.Transform
import kotlin.math.roundToInt

/**
 * The editor's preview (#14): the project's composition, built by the same layer compositor as
 * the export, at preview size from proxies, played by Media3's CompositionPlayer. Use it on the
 * main thread. [listener] hears of every canvas the compositor draws, for measurements (#243).
 *
 * A player that fails stays failed, even with a new composition, so the preview then builds a
 * new one at the same position, playing if it was (#348). After [PreviewRetries]' limit it gives
 * up: the last frame stays, playback stops and [onEnded] is called. [play] (the screen's Play)
 * and the next [setProject] (an edit) try again, without counting against that limit.
 */
@OptIn(UnstableApi::class, ExperimentalApi::class)
class PreviewPlayer internal constructor(
    private val context: Context,
    private val cache: MediaCache,
    private val listener: LayerCompositor.Listener?,
    /** Builds each player; tests count the builds and listen to each player. */
    private val newPlayer: () -> CompositionPlayer,
    /** The device's uptime in milliseconds, for [retries]. */
    private val uptimeMs: () -> Long,
) {
    constructor(
        context: Context,
        cache: MediaCache,
        listener: LayerCompositor.Listener? = null,
    ) : this(context, cache, listener, { compositionPlayer(context) }, SystemClock::uptimeMillis)

    private val main = Handler(Looper.getMainLooper())

    // Declared before the first player is built, since that adds it.
    private val events = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState != Player.STATE_ENDED) return
            traffic.idle(this@PreviewPlayer)
            onEnded?.invoke()
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.w(TAG, "The preview's player failed: ${error.errorCodeName}", error)
            // Never release a player inside its own callback.
            main.post { recover() }
        }
    }

    /** The player; a new one takes the place of one that failed. */
    private var player = buildPlayer()
    private val retries = PreviewRetries()
    private val media = CachingResolver(ProjectMediaResolver(context, cache, false, IMAGE_SIDE))

    /** CompositionPlayer can't seek or play before it has a composition. */
    private var hasComposition = false

    /** The gesture values, which every edit clears, and the moment a finger scrubs to. */
    private val live = LiveEdits()

    /** The timeline the compositor draws and the compositor itself, kept while they fit. */
    private class Stage(val timeline: LiveTimeline, val compositor: LayerCompositor)

    @Volatile
    private var stage: Stage? = null

    /** What the player's composition plays; an edit that keeps it needs no new one. */
    private var built: CompositionPlan? = null

    /** The positions a finger drags through while paused; the player follows once it is still. */
    private val scrub = ScrubQueue(
        // The time last: the compositor reads it first, so it never has it with an older stage.
        aim = { timeUs, stage ->
            live.scrubNear = stage == ScrubStage.Near
            live.scrubUs = timeUs
        },
        draw = { player.experimentalRedrawLastFrame() },
        settle = {
            // A player about to be built again goes there then.
            if (!sounds.isDue) follow()
            if (!player.playWhenReady) traffic.idle(this)
        },
        after = { delayMs, task -> main.postDelayed(task, delayMs) },
        fastUs = ::fastUs,
    )

    /** Where the finger is while the player hasn't been sent there yet; null when it has. */
    private var aheadMs: Long? = null
    private val ladder = PreviewLadder()

    /** The short side the composition was built at. */
    private var builtSide = PREVIEW_SHORT_SIDE

    @Volatile
    private var frameRate = 30
    private var durationUs = 0L
    private val traffic = DecoderTraffic.shared

    /** How this preview does, for the numbers over it. */
    val watch = PreviewWatch()

    /** How many of the project's videos that need a proxy have it, and how many need one. */
    fun proxies(): Pair<Int, Int> {
        val needed = project?.media.orEmpty().filter(ProxyGenerator::needsProxy)
        return needed.count { cache.proxy(it.id).exists() } to needed.size
    }
    private val draws = object : LayerCompositor.Listener {
        /** Whether a clip of the picture being drawn is late. */
        private var late = false

        override fun onFrameDrawn(presentationTimeUs: Long, drawTimeNs: Long) {
            listener?.onFrameDrawn(presentationTimeUs, drawTimeNs)
            PreviewProbe.add(presentationTimeUs, live.stage)
            val nowMs = SystemClock.uptimeMillis()
            val shown = stage?.timeline
            if (shown != null && shown.drawn === shown.current) watch.onEditShown(nowMs)
            if (playing) {
                ladder.onFrame(nowMs, 1_000f / frameRate)
                watch.onFrame(nowMs, presentationTimeUs, late, videoStarts(shown?.drawn))
            }
            late = false
            if (live.scrubUs != null) main.post { scrub.onDrawn(presentationTimeUs) }
        }

        override fun onPictureMissing(clipId: String) {
            listener?.onPictureMissing(clipId)
        }

        override fun onPictureLate(clipId: String) {
            late = true
            listener?.onPictureLate(clipId)
        }

        private fun videoStarts(timeline: RenderTimeline?) = timeline?.layers.orEmpty()
            .asSequence().filterNot { it.hidden }.flatMap { it.clips }
            .filter { it.source is RenderSource.Video }.map { it.startUs }
    }

    /** The project of the last [setProject], to rebuild with once its canvas clip is made. */
    private var project: Project? = null
    private var timeline: RenderTimeline? = null

    /** Called when playback reaches the end, or when the preview gives up after errors. */
    var onEnded: (() -> Unit)? = null

    val positionUs: Long get() = (aheadMs ?: player.currentPosition) * 1_000

    /** Whether [setProject] was called: later ones are edits. */
    val hasProject: Boolean get() = project != null

    val isPlaying: Boolean get() = player.playWhenReady

    /**
     * Shows [project], at [positionUs]. After an edit the compositor draws the new timeline from
     * its next picture on, with everything it has open. What changes the sound or the length
     * also takes a new composition ([CompositionPlan]), after a moment of quiet or on Play; what
     * changes the format, one at once. A player that failed is replaced first, without asking
     * [retries]: an edit is the user's own retry.
     */
    fun setProject(project: Project, positionUs: Long) {
        if (hasProject) watch.onEdit(SystemClock.uptimeMillis())
        this.project = project
        val size = previewSize(project.format, if (stage == null) wantedSide() else builtSide)
        val timeline = ProjectRender.timeline(project, media, size.width, size.height)
        if (!swap(timeline, positionUs)) build(timeline, positionUs)
    }

    /** Draws [timeline] from the next picture on; false when it has to be built at once. */
    private fun swap(timeline: RenderTimeline, positionUs: Long): Boolean {
        val stage = stage ?: return false
        if (!hasComposition || player.playerError != null || !stage.timeline.fits(timeline)) {
            return false
        }
        val soundsNew = CompositionFactory.plan(timeline, built?.canvas) != built
        if (soundsNew && player.playWhenReady) {
            // The player would stop at the old end, or run past the new one.
            val leftUs = minOf(durationUs, timeline.durationUs) - this.positionUs
            val lastsLonger = leftUs > 2_000 * PreviewTuning.SOUND_QUIET_MS
            if (durationUs != timeline.durationUs && !lastsLonger) return false
        }
        if (soundsNew) sounds.ask() else sounds.drop()
        val shownUs = live.scrubUs
            ?: CanvasTimes.shownAt(this.positionUs / 1_000, frameRate, durationUs)
        this.timeline = timeline
        durationUs = timeline.durationUs
        // In this order: a picture in between shows the edit with the gesture that made it.
        stage.timeline.current = timeline
        live.clear()
        if (player.playWhenReady) return true
        val ms = positionUs / 1_000
        if (CanvasTimes.shownAt(ms, frameRate, durationUs) != shownUs) {
            seekTo(positionUs)
        } else {
            showEdit(PreviewTuning.LOST_TIMES)
        }
        return true
    }

    /** Draws the paused picture until it is the edited one: a player that seeks drops a redraw. */
    private fun showEdit(times: Int) {
        redraw()
        main.removeCallbacks(redrawLost)
        redrawsLeft = times - 1
        main.postDelayed(redrawLost, PreviewTuning.LOST_MS)
    }

    private var redrawsLeft = 0
    private val redrawLost = Runnable {
        val shown = stage?.timeline
        val isLate = shown != null && shown.drawn !== shown.current
        if (!released && isLate && redrawsLeft > 0) showEdit(redrawsLeft)
    }

    /** Has the player play the sounds and the length of [timeline], which is drawn already. */
    private val sounds = QuietTask(
        PreviewTuning.SOUND_QUIET_MS,
        after = { delayMs, task -> main.postDelayed(task, delayMs) },
        run = { timeline?.takeIf { !released }?.let { build(it, positionUs) } },
    )

    /** Builds the composition of the project again, at the size it is wanted at now. */
    private fun rebuild(project: Project) {
        val size = previewSize(project.format, wantedSide())
        build(ProjectRender.timeline(project, media, size.width, size.height), positionUs)
    }

    /** Has the player play a composition of [timeline] from [positionUs]. */
    private fun build(timeline: RenderTimeline, positionUs: Long) {
        val wasPlaying = player.playWhenReady
        val replaced = player.playerError != null
        if (replaced) replacePlayer()
        sounds.drop()
        builtSide = minOf(timeline.width, timeline.height)
        this.timeline = timeline
        // Background work leaves the decoders alone while the new composition opens its own.
        traffic.busy(this)
        if (!wasPlaying) traffic.idle(this)
        scrub.clear()
        aheadMs = null
        frameRate = timeline.frameRate
        durationUs = timeline.durationUs
        // Media3 keeps its effects, and so the shaders and decoders, while the compositor is the
        // same one: only another size or rate, or another player, takes a new one.
        val kept = stage?.takeIf { !replaced && it.timeline.fits(timeline) }
        val stage = kept ?: LiveTimeline(timeline).let {
            Stage(it, LayerCompositor(timeline, draws, live = live, edits = it))
        }
        this.stage = stage
        stage.timeline.current = timeline
        live.clear()
        live.playing = wasPlaying
        live.scrubUs = if (kept == null || wasPlaying) {
            null
        } else {
            CanvasTimes.shownAt(positionUs / 1_000, frameRate, durationUs)
        }
        val canvas = canvasClip(timeline.frameRate)
        built = CompositionFactory.plan(timeline, canvas)
        PreviewMeter.compositionBuilt()
        trace("cosmos:setComposition") {
            player.setComposition(
                CompositionFactory.create(
                    context,
                    timeline,
                    live = live,
                    canvas = canvas,
                    listener = draws,
                    compositor = stage.compositor,
                ),
            )
        }
        hasComposition = true
        player.seekTo(positionUs / 1_000)
        player.prepare()
        // The failed player was playing: so is the new one, as a kept player would be.
        if (replaced && wasPlaying) player.playWhenReady = true
    }

    /**
     * After a player error (posted, so never inside the player's own callback): a new player at
     * the failed one's position, playing if it was, while [retries] allows; otherwise the last
     * frame stays and the screen hears of the end, and shows Play again; a tap on it ([play]) or
     * an edit tries again.
     */
    private fun recover() {
        val project = project
        if (released || project == null || player.playerError == null) return
        if (!retries.allow(uptimeMs())) {
            val rebuilds = PreviewRetries.MAX_REBUILDS
            Log.w(TAG, "The preview gave up: its player failed again after $rebuilds new ones")
            player.playWhenReady = false
            onEnded?.invoke()
            return
        }
        setProject(project, positionUs)
    }

    /** Lets go of the failed player; the new one gets the surface and the volume it had. */
    private fun replacePlayer() {
        // Its release can still report an error (a release that timed out): not the preview's.
        player.removeListener(events)
        player.release()
        player = buildPlayer()
        hasComposition = false
        player.volume = volume
        val surface = surface
        val surfaceSize = surfaceSize
        if (surface != null && surfaceSize != null) player.setVideoSurface(surface, surfaceSize)
    }

    private fun buildPlayer(): CompositionPlayer = newPlayer().also { it.addListener(events) }

    /**
     * The canvas clip at [frameRate] (#227). The first time a rate is used it is made in the
     * background, under a second; until then the preview plays on the image canvas, at 30
     * frames a second, and it is rebuilt where it is once the clip is there.
     */
    private fun canvasClip(frameRate: Int): CanvasClips.Clip? =
        CanvasClips.clip(context, frameRate) {
            main.post {
                val project = project
                if (released || project == null) return@post
                if (project.format.frameRate.fps != frameRate) return@post
                val playing = player.playWhenReady
                rebuild(project)
                if (playing) play()
            }
        }

    /**
     * Shows the preview on [surface] and draws the paused frame on it at once from the kept
     * frame, without building the composition again: a surface that comes back after [detach],
     * or a new one (another view, as when the layout changes, #68).
     */
    fun attach(surface: Surface, width: Int, height: Int) {
        if (released) return
        this.surface = surface
        surfaceSize = Size(width, height)
        player.setVideoSurface(surface, Size(width, height))
        OnScreen.playing = shows
        redraw()
    }

    /**
     * The view of [gone] lets go of it. When the layout changes (#68), the new view attaches
     * before the old one goes, so an old surface is only let go of.
     */
    fun detach(gone: Surface) {
        // The screen may release the player before its view lets go of the surface.
        if (released || gone !== surface) return
        // CompositionPlayer clears only the surface it was given.
        player.clearVideoSurface(gone)
        surface = null
    }

    fun play() {
        val project = project
        // A failed player plays nothing: Play is the user's own retry, as an edit is.
        if (player.playerError != null && project != null && !released) {
            setProject(project, positionUs)
        }
        if (!hasComposition) return
        if (!player.playWhenReady) sounds.now()
        traffic.busy(this)
        follow()
        scrub.clear()
        live.scrubUs = null
        live.playing = true
        ladder.start()
        if (!playing) watch.onPlay()
        playing = true
        player.playWhenReady = true
    }

    fun pause() {
        val wasPlaying = playing
        playing = false
        player.playWhenReady = false
        live.playing = false
        if (aheadMs == null) traffic.idle(this)
        if (wasPlaying) stepLadder()
    }

    /** Plays the sound at [volume], 0 to 1: silent while a voiceover is recorded (#41). */
    fun setVolume(volume: Float) {
        this.volume = volume
        player.volume = volume
    }

    /**
     * Goes to [positionUs]. While paused the compositor draws that moment on the canvas the
     * player shows already, which takes only the layers' own decoders; the player itself, whose
     * seek takes most of a second on a slow phone, follows once the finger is still.
     */
    fun seekTo(positionUs: Long) {
        if (!hasComposition) return
        val ms = positionUs / 1_000
        if (player.playWhenReady) return player.seekTo(ms)
        val frameUs = CanvasTimes.shownAt(ms, frameRate, durationUs)
        if (frameUs == scrub.latestUs) return
        aheadMs = ms
        sounds.touch()
        traffic.busy(this)
        scrub.request(frameUs)
    }

    /** After playing: builds the preview at the ladder's resolution when that changed. */
    private fun stepLadder() {
        if (released) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val power = context.getSystemService(PowerManager::class.java)
            ladder.onHeadroom(power.getThermalHeadroom(HEADROOM_SECONDS))
        }
        val project = project ?: return
        if (wantedSide() != builtSide) rebuild(project)
    }

    private fun wantedSide(): Int = PreviewTuning.shortSide(auto = ladder.shortSide)

    /** The layers' videos at [timeUs] share one chip: the more, the sooner a key frame has to do. */
    private fun fastUs(timeUs: Long): Long {
        val videos = project?.layers.orEmpty().filterNot { it.hidden }
            .sumOf { layer ->
                layer.clips.count { it.type == ClipType.Video && it.contains(timeUs) }
            }
        return PreviewTuning.FAST_US / maxOf(1, videos)
    }

    /** Sends the player where the finger went. */
    private fun follow() {
        aheadMs?.let(player::seekTo)
        aheadMs = null
    }

    /**
     * Shows [clipId] with [transform] while a gesture is going, without an edit: the paused
     * frame is drawn again. The next [setProject] (the committed edit) replaces it.
     */
    fun setLiveTransform(clipId: String, transform: Transform) {
        live.setTransform(clipId, transform)
        redraw()
    }

    /** Like [setLiveTransform], for the filter strength and hold-to-compare; null restores. */
    fun setLiveEffects(clipId: String, effects: List<Effect>?) {
        live.setEffects(clipId, effects)
        redraw()
    }

    /** Like [setLiveTransform], for a mask being dragged. */
    fun setLiveMask(clipId: String, mask: Mask) {
        live.setMask(clipId, mask)
        redraw()
    }

    /**
     * Like [setLiveTransform], for the Color board (#28): [grade] while a slider moves or a
     * LUT is tried; null goes back to the clip's own.
     */
    fun setLiveColor(clipId: String, grade: ColorGrade?) {
        live.setColor(clipId, grade?.let { LiveEdits.LiveColor(it, it.lut?.let(media::lut)) })
        redraw()
    }

    /**
     * The gesture is over, whether or not it became an edit: the clips draw as [project] has
     * them. Not while another project waits to be built, which brings values of its own.
     */
    fun dropLive(project: Project?) {
        if (project === this.project) live.clear()
    }

    /** What the preview draws [clipId] with at [timeUs]; null while it isn't on screen. */
    fun drawn(clipId: String, timeUs: Long): DrawnValues? = timeline?.drawn(clipId, timeUs, live)

    /** Shows [clipId] with [cutout]'s settings while a slider moves (#50); null goes back. */
    fun setLiveCutout(clipId: String, cutout: Cutout?) {
        live.setCutout(clipId, cutout)
        redraw()
    }

    /** Shows [clipId] ungraded left of [split] (a share of its width); null shows it all graded. */
    fun setColorSplit(clipId: String, split: Float?) {
        live.setSplit(clipId, split)
        redraw()
    }

    /** Like [setLiveTransform], for the opacity slider. */
    fun setLiveOpacity(clipId: String, opacity: Float) {
        live.setOpacity(clipId, opacity)
        redraw()
    }

    /** Draws a shape clip as [shape] while a gesture is going, as [setLiveTransform] does. */
    fun setLiveShape(clipId: String, shape: ShapeSpec) {
        live.setShape(clipId, shape)
        redraw()
    }

    /**
     * Draws the paused frame again with the current gesture values: the compositor runs on the
     * last frame again, with no seek. A seek per change used to cancel the one before, so a
     * drag showed nothing until it stopped.
     */
    private fun redraw() {
        if (!hasComposition || player.playWhenReady) return
        sounds.touch()
        player.experimentalRedrawLastFrame()
    }

    fun release() {
        released = true
        main.removeCallbacks(redrawLost)
        sounds.drop()
        if (OnScreen.playing === shows) OnScreen.playing = null
        scrub.clear()
        traffic.idle(this)
        player.release()
    }

    private var released = false

    private val shows = { isPlaying }

    private val LiveEdits.stage: ScrubStage
        get() = when {
            scrubUs == null -> ScrubStage.Exact
            scrubNear -> ScrubStage.Near
            else -> ScrubStage.Exact
        }

    /** Between [play] and [pause], for the GL thread. */
    @Volatile
    private var playing = false

    /** The surface the preview is on, and its size, for a new player. */
    private var surface: Surface? = null
    private var surfaceSize: Size? = null

    /** The volume of the last [setVolume], for a new player. */
    private var volume = 1f

    companion object {
        /** Preview renders at 540p on its short side: proxies are 720p, and the view is small. */
        const val PREVIEW_SHORT_SIDE = 540
        private const val IMAGE_SIDE = PREVIEW_SHORT_SIDE * 2
        private const val HEADROOM_SECONDS = 10
        private const val TAG = "PreviewPlayer"

        // The replayable cache keeps the last frame, so a gesture redraws it through the
        // compositor without a seek.
        internal fun compositionPlayer(context: Context): CompositionPlayer =
            CompositionPlayer.Builder(context)
                .experimentalSetEnableReplayableCache(true)
                .build()

        fun previewSize(
            format: Format,
            shortSide: Int = PREVIEW_SHORT_SIDE,
        ): tech.idct.clipra.core.model.Size {
            val output = format.outputSize
            val scale = shortSide.toFloat() / minOf(output.width, output.height)
            fun even(v: Float) = (v / 2).roundToInt() * 2
            return tech.idct.clipra.core.model.Size(
                even(output.width * scale),
                even(output.height * scale),
            )
        }
    }
}
