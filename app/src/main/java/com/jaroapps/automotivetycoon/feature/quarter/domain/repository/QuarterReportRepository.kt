package com.jaroapps.automotivetycoon.feature.quarter.domain.repository

import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterReport
import kotlinx.coroutines.flow.StateFlow

/** In-memory report history port; Room persistence will replace its adapter later. */
interface QuarterReportRepository {
    val reports: StateFlow<List<QuarterReport>>

    suspend fun append(report: QuarterReport)
}
