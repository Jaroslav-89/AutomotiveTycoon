package com.jaroapps.automotivetycoon.feature.newgame.data

import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryGameRepositoryTest {

    @Test
    fun keepsIndependentSlotsAndRestoresSelectedWorld() = runBlocking {
        val repository = InMemoryGameRepository()
        val first = newGame(seed = 101L, name = "First Motors")
        val second = newGame(seed = 202L, name = "Second Motors")

        repository.save(first)
        repository.save(second)

        assertEquals(2, repository.savedGames.value.size)
        assertEquals(second.saveId, repository.currentGame.value?.saveId)
        assertTrue(repository.savedGames.value.first { it.saveId == second.saveId }.isActive)

        val restored = repository.load(first.saveId)

        assertEquals(first, restored)
        assertEquals(first, repository.currentGame.value)
        assertTrue(repository.savedGames.value.first { it.saveId == first.saveId }.isActive)
        assertFalse(repository.savedGames.value.first { it.saveId == second.saveId }.isActive)
    }

    @Test
    fun deletingActiveSlotSelectsAnotherExistingSlot() = runBlocking {
        val repository = InMemoryGameRepository()
        val first = newGame(seed = 301L, name = "First Motors")
        val second = newGame(seed = 302L, name = "Second Motors")
        repository.save(first)
        repository.save(second)

        repository.delete(second.saveId)

        assertEquals(first, repository.currentGame.value)
        assertEquals(listOf(first.saveId), repository.savedGames.value.map { it.saveId })
    }

    @Test
    fun deletingLastSlotClearsActiveGame() = runBlocking {
        val repository = InMemoryGameRepository()
        val game = newGame(seed = 401L, name = "Solo Motors")
        repository.save(game)

        repository.delete(game.saveId)

        assertNull(repository.currentGame.value)
        assertTrue(repository.savedGames.value.isEmpty())
    }

    private fun newGame(seed: Long, name: String) = NewGameFactory().create(
        NewGameConfig(
            companyName = name,
            brandName = name,
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 200_000_000L,
            directorArchetype = DirectorArchetype.BALANCED,
            worldSeed = seed
        )
    )
}
