package com.jaroapps.automotivetycoon.feature.newgame.domain.usecase

import com.jaroapps.automotivetycoon.core.domain.model.DirectorArchetype
import com.jaroapps.automotivetycoon.core.domain.model.MarketSegment
import com.jaroapps.automotivetycoon.core.domain.model.StrategicProfile
import com.jaroapps.automotivetycoon.feature.newgame.data.InMemoryGameRepository
import com.jaroapps.automotivetycoon.feature.newgame.domain.factory.NewGameFactory
import com.jaroapps.automotivetycoon.feature.newgame.domain.model.NewGameConfig
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CreateNewGameUseCaseTest {

    @Test
    fun createsWorldAndPublishesItThroughRepository() = runTest {
        val repository = InMemoryGameRepository()
        val useCase = CreateNewGameUseCase(repository, NewGameFactory())
        val config = NewGameConfig(
            companyName = "Northstar Automotive",
            brandName = "Northstar",
            strategicProfile = StrategicProfile.FAMILY,
            targetSegment = MarketSegment.FAMILY,
            initialCapitalMajorUnits = 300_000_000L,
            directorArchetype = DirectorArchetype.FINANCIAL_STEWARD,
            worldSeed = 1234L
        )

        val created = useCase(config)

        assertEquals(created, repository.currentGame.value)
        assertNotNull(repository.currentGame.value)
    }
}
