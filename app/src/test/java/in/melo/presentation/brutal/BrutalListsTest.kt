package `in`.melo.presentation.brutal

import androidx.compose.ui.unit.Constraints
import org.junit.Assert.assertEquals
import org.junit.Test

class BrutalListsTest {
    @Test fun `content fills the line beside its lead`() {
        val room = roomBeside(60, Constraints(maxWidth = 400, maxHeight = 900))
        assertEquals(340, room.minWidth)
        assertEquals(340, room.maxWidth)
        assertEquals(900, room.maxHeight)
    }

    @Test fun `a menu may ask for a row's width with no limit set`() {
        val room = roomBeside(0, Constraints())
        assertEquals(0, room.minWidth)
        assertEquals(Constraints.Infinity, room.maxWidth)
    }
}
