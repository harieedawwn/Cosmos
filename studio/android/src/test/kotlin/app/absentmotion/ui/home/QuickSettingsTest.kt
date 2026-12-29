package app.absentmotion.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickSettingsTest {
    @Test fun nothingSavedShowsTheDefaults() {
        assertEquals(QuickDefault, quickSettings(null))
        assertTrue("language" in quickSettings(null))
    }

    @Test fun savedOrderIsKeptBehindTheAppCard() {
        assertEquals(listOf("app", "font", "about", "language"), quickSettings(listOf("font", " about", "unknown", "language", "font")))
        assertEquals(listOf("app"), quickSettings(listOf("")))
    }

    @Test fun theAppCardCannotBeRemovedOrMoved() {
        assertEquals(QuickDefault, quickSettings(QuickDefault - "app"))
        assertEquals(listOf("app", "about", "language"), quickSettings(listOf("about", "app", "language")))
        val shown = QuickDefault - "app"
        assertEquals(listOf("app", "crash") + (shown - "crash"), quickSettings(movedToolOrder(shown, shown.indexOf("crash"), 0)))
    }

    @Test fun addAndRemoveStillWork() {
        assertEquals(QuickDefault + "font", quickSettings(QuickDefault + "font"))
        assertEquals(QuickDefault - "about", quickSettings(QuickDefault - "about"))
    }
}
