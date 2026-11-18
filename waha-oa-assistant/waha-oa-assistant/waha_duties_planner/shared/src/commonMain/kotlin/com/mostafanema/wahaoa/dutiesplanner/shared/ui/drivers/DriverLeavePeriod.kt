package com.mostafanema.wahaoa.dutiesplanner.shared.ui.drivers

import kotlinx.datetime.LocalDate

internal data class DriverLeavePeriod(val start: LocalDate, val end: LocalDate)

internal fun groupLeavePeriods(dates: List<LocalDate>): List<DriverLeavePeriod> =
    buildList {
        dates.distinct().sorted().forEach { date ->
            val previous = lastOrNull()
            if (previous != null && date.toEpochDays() == previous.end.toEpochDays() + 1) {
                this[lastIndex] = previous.copy(end = date)
            } else {
                add(DriverLeavePeriod(date, date))
            }
        }
    }
