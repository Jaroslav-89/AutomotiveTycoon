package com.jaroapps.automotivetycoon.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class GameCalendarTest {

    @Test
    fun advancesWithinYear() {
        assertEquals(GameCalendar(year = 2027, quarter = 2), GameCalendar(2027, 1).nextQuarter())
        assertEquals(GameCalendar(year = 2027, quarter = 4), GameCalendar(2027, 3).nextQuarter())
    }

    @Test
    fun rollsOverAtFourthQuarter() {
        assertEquals(GameCalendar(year = 2028, quarter = 1), GameCalendar(2027, 4).nextQuarter())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidQuarter() {
        GameCalendar(year = 2027, quarter = 5)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidYear() {
        GameCalendar(year = 0, quarter = 1)
    }
}
