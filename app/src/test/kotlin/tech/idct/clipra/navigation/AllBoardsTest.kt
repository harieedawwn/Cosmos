package tech.idct.clipra.navigation

import org.junit.Assert.assertEquals
import org.junit.Test
import tech.idct.clipra.core.designsystem.placeholder.Board
import tech.idct.clipra.feature.models.ModelsBoards

class AllBoardsTest {
    @Test
    fun everyPhoneBoardIsReachableFromTheFirstRun() {
        val reached = mutableSetOf<Board>()
        val queue = ArrayDeque(listOf(ModelsBoards.onboarding))
        while (queue.isNotEmpty()) {
            val board = queue.removeFirst()
            if (reached.add(board)) queue += placeholderLinks(board, debug = false)
        }
        assertEquals(emptyList<String>(), AllBoards.phone.filterNot { it in reached }.map { it.id })
    }
}
