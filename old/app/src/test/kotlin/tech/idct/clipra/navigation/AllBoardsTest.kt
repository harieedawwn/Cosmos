package tech.idct.clipra.navigation

import org.junit.Assert.assertEquals
import org.junit.Test
import tech.idct.clipra.core.designsystem.placeholder.Board
import tech.idct.clipra.feature.home.HomeBoards

class AllBoardsTest {
    @Test
    fun everyPhoneBoardIsReachableFromHome() {
        val reached = mutableSetOf<Board>()
        val queue = ArrayDeque(listOf(HomeBoards.main))
        while (queue.isNotEmpty()) {
            val board = queue.removeFirst()
            if (reached.add(board)) queue += placeholderLinks(board, debug = false)
        }
        assertEquals(emptyList<String>(), AllBoards.phone.filterNot { it in reached }.map { it.id })
    }
}
