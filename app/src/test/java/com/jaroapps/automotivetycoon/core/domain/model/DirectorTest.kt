package com.jaroapps.automotivetycoon.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectorTest {

    @Test
    fun allStartingArchetypesHaveValidNormalizedTraits() {
        assertEquals(7, DirectorArchetype.entries.size)
        DirectorArchetype.entries.forEach { archetype ->
            val traits = archetype.defaultTraits
            assertTrue(traits.marketInsight in 0.0..1.0)
            assertTrue(traits.operationalDiscipline in 0.0..1.0)
            assertTrue(traits.financialDiscipline in 0.0..1.0)
            assertTrue(traits.adaptability in 0.0..1.0)
            assertTrue(traits.productVision in 0.0..1.0)
            assertTrue(traits.riskTolerance in 0.0..1.0)
            assertTrue(traits.commercialSkill in 0.0..1.0)
        }
    }

    @Test
    fun directorUsesArchetypeDefaultsWhenTraitsAreNotCustomized() {
        val director = Director(
            id = DirectorId("director-1"),
            name = "Alex Morgan",
            archetype = DirectorArchetype.FINANCIAL_STEWARD
        )

        assertEquals(DirectorArchetype.FINANCIAL_STEWARD.defaultTraits, director.traits)
    }

    @Test
    fun directorTraitsRejectValuesOutsideNormalizedRange() {
        val result = runCatching {
            DirectorTraits(
                marketInsight = 1.01,
                operationalDiscipline = 0.5,
                financialDiscipline = 0.5,
                adaptability = 0.5,
                productVision = 0.5,
                riskTolerance = 0.5,
                commercialSkill = 0.5
            )
        }

        assertTrue(result.isFailure)
    }

    @Test
    fun directorRequiresNonBlankName() {
        val result = runCatching {
            Director(
                id = DirectorId("director-1"),
                name = " ",
                archetype = DirectorArchetype.BALANCED
            )
        }

        assertTrue(result.isFailure)
    }
}
