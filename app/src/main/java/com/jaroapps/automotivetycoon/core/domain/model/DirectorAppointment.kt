package com.jaroapps.automotivetycoon.core.domain.model

enum class DirectorAppointmentStatus { SCHEDULED, APPLIED }

/** Immutable history item. A null newDirectorId selects manual management. */
data class DirectorAppointment(
    val companyId: CompanyId,
    val previousDirectorId: DirectorId?,
    val newDirectorId: DirectorId?,
    val effectiveFrom: GameCalendar,
    val status: DirectorAppointmentStatus = DirectorAppointmentStatus.SCHEDULED
) {
    init {
        require(previousDirectorId != newDirectorId) {
            "A director appointment must change the assigned director."
        }
    }
}

internal fun GameCalendar.toQuarterIndex(): Long =
    (year.toLong() - 1L) * 4L + quarter

/** Changes requested during a quarter become effective at the next quarter boundary. */
object DirectorAppointmentPolicy {
    fun scheduleForNextQuarter(state: GameState, newDirectorId: DirectorId?): GameState {
        require(state.phase != GamePhase.RESOLVING) {
            "A director cannot be changed while a quarter is being resolved."
        }
        val company = requireNotNull(state.companies[state.playerCompanyId]) {
            "Player company does not exist."
        }
        require(company.status == CompanyStatus.ACTIVE) {
            "An inactive company cannot appoint a director."
        }
        require(company.directorId != newDirectorId) {
            "The selected director is already assigned to the player company."
        }
        if (newDirectorId != null) {
            require(state.directors.containsKey(newDirectorId)) {
                "The selected director does not exist in this world."
            }
            require(state.companies.values.none {
                it.id != company.id && it.directorId == newDirectorId
            }) {
                "A director already assigned to another company cannot be appointed."
            }
        }

        val effectiveFrom = state.calendar.nextQuarter()
        require(state.directorAppointments.none {
            it.companyId == company.id && it.effectiveFrom == effectiveFrom
        }) {
            "A director change is already scheduled for the next quarter."
        }
        require(state.directorAppointments.none {
            it.status == DirectorAppointmentStatus.SCHEDULED &&
                newDirectorId != null &&
                it.newDirectorId == newDirectorId &&
                it.effectiveFrom == effectiveFrom &&
                it.companyId != company.id
        }) {
            "The selected director is already scheduled for another company."
        }

        val appointment = DirectorAppointment(
            companyId = company.id,
            previousDirectorId = company.directorId,
            newDirectorId = newDirectorId,
            effectiveFrom = effectiveFrom
        )
        val updated = state.copy(
            directorAppointments = (state.directorAppointments + appointment)
                .sortedBy { it.effectiveFrom.toQuarterIndex() }
        )
        GameStateValidator.requireValid(updated)
        return updated
    }

    /**
     * The quarter workflow calls this after moving the calendar and before
     * annual/quarterly decisions are formed.
     */
    fun applyAtQuarterStart(state: GameState): GameState {
        require(state.phase == GamePhase.PLANNING) {
            "Director appointments are applied only at the start of a planning quarter."
        }
        val due = state.directorAppointments.filter {
            it.status == DirectorAppointmentStatus.SCHEDULED &&
                it.effectiveFrom == state.calendar
        }
        if (due.isEmpty()) return state

        val companies = state.companies.toMutableMap()
        due.forEach { appointment ->
            val company = requireNotNull(companies[appointment.companyId]) {
                "Appointed company no longer exists."
            }
            require(company.directorId == appointment.previousDirectorId) {
                "The company's director changed before the scheduled appointment could be applied."
            }
            appointment.newDirectorId?.let { newId ->
                require(companies.values.none { it.id != company.id && it.directorId == newId }) {
                    "The selected director is no longer available."
                }
            }
            companies[company.id] = company.copy(directorId = appointment.newDirectorId)
        }

        val applied = due.toSet()
        val updated = state.copy(
            companies = companies,
            directorAppointments = state.directorAppointments.map { appointment ->
                if (appointment in applied) appointment.copy(status = DirectorAppointmentStatus.APPLIED)
                else appointment
            }
        )
        GameStateValidator.requireValid(updated)
        return updated
    }
}
