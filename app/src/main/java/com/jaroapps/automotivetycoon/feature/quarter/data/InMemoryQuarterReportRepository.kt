package com.jaroapps.automotivetycoon.feature.quarter.data

import com.jaroapps.automotivetycoon.feature.quarter.domain.model.QuarterReport
import com.jaroapps.automotivetycoon.feature.quarter.domain.repository.QuarterReportRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class InMemoryQuarterReportRepository : QuarterReportRepository {
    private val _reports = MutableStateFlow<List<QuarterReport>>(emptyList())
    override val reports = _reports.asStateFlow()

    override suspend fun append(report: QuarterReport) {
        require(_reports.value.none {
            it.saveId == report.saveId && it.period == report.period
        }) {
            "A quarter report already exists for ${report.saveId} at ${report.period}."
        }
        _reports.value = _reports.value + report
    }
}
