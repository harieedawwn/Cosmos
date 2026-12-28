package tech.idct.clipra.core.data.mine

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tech.idct.clipra.core.model.AspectRatio
import tech.idct.clipra.core.model.FrameRate
import java.io.File

class MyCosmosTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Stays when the app is killed. A real file can't be replaced by DataStore on Windows. */
    private class Disk : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
        ): Preferences = transform(data.value).also { data.value = it }
    }

    private val memory = Disk()

    /** The app, from its start until it is killed. */
    private fun run(
        disk: (CoroutineScope) -> DataStore<Preferences> = { memory },
        use: suspend (MyCosmosStore) -> Unit,
    ): Unit = runBlocking {
        val app = CoroutineScope(Dispatchers.IO + Job())
        val kept = disk(app)
        val store = MyCosmosStore(kept, app)
        store.state.filterNotNull().first()
        use(store)
        // What was started is written before the app is gone.
        withTimeout(5_000) { kept.data.first { readMine(it) == store.now } }
        app.coroutineContext.job.cancelAndJoin()
    }

    private fun file(app: CoroutineScope) = PreferenceDataStoreFactory.create(scope = app) {
        File(folder.root, "settings.preferences_pb")
    }

    private val everything = MyCosmos(
        trackHeight = TrackHeight.Large,
        padPace = PadPace.Slow,
        snapping = false,
        haptics = false,
        measures = true,
        addSide = AddSide.Left,
        gestures = false,
        holdToLoop = false,
        jumpToCut = false,
        recentCommands = false,
        photoSeconds = 8,
        transition = "dissolve",
        ratio = AspectRatio.Square1x1,
        frameRate = FrameRate.Fps60,
        openIn = OpenIn.Last,
        preview = PreviewLook.Light,
        editAccent = "amber",
        effectAccent = "sky",
        shares = mapOf(Hold.Upright to 0.3f, Hold.Sideways to 0.6f),
        bars = Bar.entries.associateWith { Arrangement(listOf("b", "a"), listOf("c")) },
        lastEffect = true,
        lastPanels = mapOf("Video" to "Speed", "Audio" to "Volume"),
        recent = listOf("tool:split", "effect:blur"),
    )

    @Test
    fun everythingIsThereAtOnceAndAfterARestart() {
        run(::file) { store ->
            store.change { everything }
            assertEquals(everything, store.state.value)
        }
        run(::file) { assertEquals(everything, it.now) }
    }

    @Test
    fun resetBringsBackTheDefaultsForGood() {
        run { it.change { everything } }
        run { it.reset() }
        run { assertEquals(MyCosmos(), it.now) }
    }

    /** A change made before the file was read is added to what it says. */
    @Test
    fun anEarlyChangeKeepsTheRest() {
        run { it.change { everything } }
        runBlocking {
            val app = CoroutineScope(Dispatchers.IO + Job())
            val store = MyCosmosStore(memory, app)
            store.change { it.copy(photoSeconds = 2) }
            val changed = store.state.filterNotNull().first { it.photoSeconds == 2 }
            assertEquals(everything.copy(photoSeconds = 2), changed)
            app.coroutineContext.job.cancelAndJoin()
        }
    }

    private val tools = listOf("split", "speed", "volume", "mask")

    private fun arranged(saved: Arrangement?, all: List<String> = tools, away: String = "mask") =
        arrange(all, saved, { it }, { it == away })

    @Test
    fun anArrangementKeepsItsOrderAndItsDrawer() {
        assertEquals(Arranged(listOf("split", "speed", "volume"), listOf("mask")), arranged(null))
        val saved = Arrangement(listOf("mask", "volume", "split"), listOf("speed"))
        assertEquals(Arranged(saved.shown, saved.hidden), arranged(saved))
    }

    @Test
    fun unknownToolsAreIgnoredAndNewOnesComeLast() {
        val saved = Arrangement(listOf("volume", "gone", "split"), listOf("lost", "speed"))
        val more = tools + listOf("glow", "tint")
        assertEquals(
            Arranged(listOf("volume", "split", "mask", "glow"), listOf("speed", "tint")),
            arranged(saved, more, away = "tint"),
        )
    }

    /** Every tool the user kept on the bar went away: the bar is not left empty. */
    @Test
    fun aBarOfToolsThatAreGoneStartsOver() {
        val saved = Arrangement(listOf("gone", "lost"), tools)
        assertEquals(arranged(null), arranged(saved))
    }

    @Test
    fun placesStayFullWhateverWasSaved() {
        val defaults = listOf("split", "speed")
        fun placed(vararg ids: String) =
            fillPlaces(defaults, tools, Arrangement(ids.toList())) { it }.shown
        assertEquals(defaults, fillPlaces(defaults, tools, null) { it }.shown)
        assertEquals(listOf("volume", "split"), placed("volume", "split"))
        assertEquals(listOf("split", "volume"), placed("gone", "volume"))
        assertEquals(listOf("speed", "split"), placed("speed", "speed"))
        assertEquals(listOf("mask", "split"), placed("mask"))
    }
}
