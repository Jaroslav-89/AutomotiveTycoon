package com.jaroapps.automotivetycoon.feature.headquarters.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaroapps.automotivetycoon.core.domain.model.GameState
import com.jaroapps.automotivetycoon.core.domain.model.Money
import com.jaroapps.automotivetycoon.feature.newgame.domain.repository.GameRepository
import java.text.NumberFormat
import java.util.Currency
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HeadquartersUiState(
    val hasActiveGame: Boolean = false,
    val companyName: String? = null,
    val year: Int? = null,
    val quarter: Int? = null,
    val cashText: String = "—",
    val debtText: String = "—",
    val directorLabel: String? = null
) {
    val calendarLabel: String?
        get() = if (year != null && quarter != null) "$year · Q$quarter" else null
}

class HeadquartersViewModel(
    gameRepository: GameRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(HeadquartersUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            gameRepository.currentGame.collect { state ->
                _uiState.value = state?.toUiState() ?: HeadquartersUiState()
            }
        }
    }

    private fun GameState.toUiState(): HeadquartersUiState {
        val company = companies.getValue(playerCompanyId)
        val directorLabel = company.directorId
            ?.let(directors::get)
            ?.let { "Директор: ${it.name}" }
            ?: "Ручное управление"

        return HeadquartersUiState(
            hasActiveGame = true,
            companyName = company.name,
            year = calendar.year,
            quarter = calendar.quarter,
            cashText = company.cash.formatForDashboard(),
            debtText = company.debt.formatForDashboard(),
            directorLabel = directorLabel
        )
    }

    private fun Money.formatForDashboard(): String {
        val formatter = NumberFormat.getCurrencyInstance()
        formatter.currency = Currency.getInstance(currency.name)
        return formatter.format(minorUnits.toDouble() / currency.minorUnitsPerMajorUnit)
    }
}
