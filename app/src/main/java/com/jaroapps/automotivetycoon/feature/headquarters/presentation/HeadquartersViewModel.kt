package com.jaroapps.automotivetycoon.feature.headquarters.presentation

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class HeadquartersUiState(
    val hasActiveGame: Boolean = false,
    val companyName: String? = null,
    val year: Int? = null,
    val quarter: Int? = null
)

class HeadquartersViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(HeadquartersUiState())
    val uiState = _uiState.asStateFlow()
}
