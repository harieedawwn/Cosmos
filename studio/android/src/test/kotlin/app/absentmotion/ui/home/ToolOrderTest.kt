package app.absentmotion.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class ToolOrderTest {
    @Test fun emptyOrBlankRestoresDefaultOrder() {
        assertEquals(DefaultToolOrder, toolOrder(emptyList()))
        assertEquals(DefaultToolOrder, toolOrder(listOf("", "   ")))
    }

    @Test fun importerAppendsToAnOldSavedOrder() {
        val old = listOf("enhance", "compress", "gif", "trim", "extract")
        assertEquals(old + "merge" + "split" + "slowmo" + "convert" + "importer", toolOrder(old))
        val custom = listOf("importer", "convert") + old
        assertEquals(custom + "merge" + "split" + "slowmo", toolOrder(custom))
    }

    @Test fun unknownIdsAreDroppedAndMissingIdsAppendInDefaultOrder() {
        assertEquals(
            listOf("enhance", "compress", "trim", "extract", "gif", "merge", "split", "slowmo", "convert", "importer"),
            toolOrder(listOf("unknown", "downloader", "future_tool", "enhance", "")),
        )
    }

    @Test fun duplicateIdsKeepFirstOccurrence() {
        assertEquals(
            listOf("gif", "trim", "compress", "extract", "merge", "enhance", "split", "slowmo", "convert", "importer"),
            toolOrder(listOf("gif", "trim", "gif", "compress", "trim")),
        )
    }

    @Test fun movedToolOrderSwapsWithinBounds() {
        assertEquals(
            listOf("trim", "compress", "extract", "gif", "merge", "enhance", "split", "slowmo", "convert", "importer"),
            movedToolOrder(DefaultToolOrder, 0, 1),
        )
        assertEquals(
            listOf("enhance", "compress", "trim", "extract", "gif", "merge", "split", "slowmo", "convert", "importer"),
            movedToolOrder(DefaultToolOrder, 5, 0),
        )
        assertEquals(DefaultToolOrder, movedToolOrder(DefaultToolOrder, 0, -1))
        assertEquals(DefaultToolOrder, movedToolOrder(DefaultToolOrder, 9, 10))
        assertEquals(DefaultToolOrder, movedToolOrder(DefaultToolOrder, 2, 2))
    }
}
