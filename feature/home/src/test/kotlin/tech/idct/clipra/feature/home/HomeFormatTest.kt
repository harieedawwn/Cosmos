package tech.idct.clipra.feature.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.idct.clipra.core.models.ModelCatalog
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

class HomeFormatTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private val now = LocalDateTime.of(2026, 10, 28, 18, 30)

    private fun day(then: LocalDateTime) = EditedDay.of(now.toMillis(), then.toMillis(), zone)

    private fun LocalDateTime.toMillis() = atZone(zone).toInstant().toEpochMilli()

    @Test
    fun theDayAProjectWasEdited() {
        // Still today, however many hours ago; yesterday even if under 24 hours ago.
        assertEquals(EditedDay.Today, day(now.minusHours(18).minusMinutes(20)))
        assertEquals(EditedDay.Yesterday, day(LocalDateTime.of(2026, 10, 27, 23, 0)))
        assertTrue(day(now.minusDays(3)) is EditedDay.On)
    }

    @Test
    fun aClockSetBackwardsCountsAsToday() {
        assertEquals(EditedDay.Today, day(now.plusMinutes(3)))
    }

    @Test
    fun durationsAsTheDesignShowsThem() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:42", formatDuration(42_000_000))
        assertEquals("1:18", formatDuration(78_400_000))
        assertEquals("2:05", formatDuration(125_000_000))
        assertEquals("1:02:03", formatDuration(3_723_000_000))
    }

    /** The AI card as on the Main board: "On-device AI ready", Whisper Base and DeepFilterNet 3. */
    @Test
    fun theAiCardNamesTheDownloadedModels() {
        val installed = listOf(
            ModelCatalog.translateEnPl,
            ModelCatalog.deepFilterNet,
            ModelCatalog.whisperBase,
        )

        val status = aiStatus(installed, "Whisper %1${'$'}s", Locale.US)

        assertEquals(
            AiStatus(ready = true, summary = "Whisper Base · DeepFilterNet 3 · English → Polish"),
            status,
        )
    }

    /** Without a captions model the card says what the models are for. */
    @Test
    fun theAiCardIsNotReadyWithoutCaptions() {
        assertNull(aiStatus(emptyList(), "Whisper %1${'$'}s", Locale.US))
        assertNull(aiStatus(listOf(ModelCatalog.deepFilterNet), "Whisper %1${'$'}s", Locale.US))
    }
}
