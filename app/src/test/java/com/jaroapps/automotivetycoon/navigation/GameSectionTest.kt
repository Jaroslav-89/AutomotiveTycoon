package com.jaroapps.automotivetycoon.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSectionTest {

    @Test
    fun navigationRoutesAreUnique() {
        val routes = GameSection.entries.map { it.route }

        assertEquals(GameSection.entries.size, routes.distinct().size)
    }

    @Test
    fun allPrimarySectionsAreRepresented() {
        assertTrue(GameSection.entries.contains(GameSection.HEADQUARTERS))
        assertTrue(GameSection.entries.contains(GameSection.MARKET))
        assertTrue(GameSection.entries.contains(GameSection.PRODUCTS))
        assertTrue(GameSection.entries.contains(GameSection.MANAGEMENT))
        assertTrue(GameSection.entries.contains(GameSection.OPERATIONS))
        assertTrue(GameSection.entries.contains(GameSection.FINANCE))
    }

    @Test
    fun unknownRouteFallsBackToHeadquarters() {
        assertEquals(GameSection.HEADQUARTERS, GameSection.fromRoute("unknown"))
    }
}
