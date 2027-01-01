package com.jaroapps.automotivetycoon.core.domain.model

/**
 * The simulation calendar. A game turn represents one calendar quarter.
 */
data class GameCalendar(
    val year: Int,
    val quarter: Int
) {
    init {
        require(year >= 1) { "Year must be a positive calendar year." }
        require(quarter in 1..4) { "Quarter must be between 1 and 4." }
    }

    fun nextQuarter(): GameCalendar =
        if (quarter == 4) {
            GameCalendar(year = Math.addExact(year, 1), quarter = 1)
        } else {
            copy(quarter = quarter + 1)
        }
}
