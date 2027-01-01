package com.jaroapps.automotivetycoon.feature.persistence.data.snapshot

import com.jaroapps.automotivetycoon.core.domain.model.CurrencyCode
import com.jaroapps.automotivetycoon.core.domain.model.GameCalendar
import com.jaroapps.automotivetycoon.core.domain.model.Money
import kotlinx.serialization.Serializable

@Serializable
internal data class MoneySnapshot(
    val minorUnits: Long,
    val currency: String
) {
    fun toDomain(): Money = Money(
        minorUnits = minorUnits,
        currency = enumValueOf<CurrencyCode>(currency)
    )
}

@Serializable
internal data class CalendarSnapshot(
    val year: Int,
    val quarter: Int
) {
    fun toDomain(): GameCalendar = GameCalendar(year, quarter)
}

@Serializable
internal data class SegmentValueSnapshot(
    val key: String,
    val value: Double
)

internal fun Money.toSnapshot() = MoneySnapshot(minorUnits, currency.name)
internal fun GameCalendar.toSnapshot() = CalendarSnapshot(year, quarter)
