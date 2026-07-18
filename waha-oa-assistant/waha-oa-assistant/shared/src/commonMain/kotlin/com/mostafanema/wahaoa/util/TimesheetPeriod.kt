package com.mostafanema.wahaoa.util

import kotlinx.datetime.LocalDate

data class DatePeriod(
    val start: LocalDate,
    val endInclusive: LocalDate,
) {
    init {
        require(start <= endInclusive) { "A date period cannot end before it starts." }
    }

    fun overlaps(start: LocalDate, endInclusive: LocalDate = start): Boolean =
        start <= this.endInclusive && endInclusive >= this.start
}

/** Returns the company period containing this date: the 26th through the next 25th. */
fun LocalDate.toTimesheetPeriod(): DatePeriod {
    val monthNumber = month.ordinal + 1
    val startsThisMonth = day >= 26
    val startMonth = if (startsThisMonth) {
        year to monthNumber
    } else {
        previousMonth(year, monthNumber)
    }
    val endMonth = if (startsThisMonth) {
        nextMonth(year, monthNumber)
    } else {
        year to monthNumber
    }

    return DatePeriod(
        start = LocalDate(startMonth.first, startMonth.second, 26),
        endInclusive = LocalDate(endMonth.first, endMonth.second, 25),
    )
}

/** Returns the current company period together with the immediately previous period. */
fun LocalDate.toTwoTimesheetPeriodsWindow(): DatePeriod {
    val current = toTimesheetPeriod()
    val currentStartMonth = current.start.month.ordinal + 1
    val previousStartMonth = previousMonth(current.start.year, currentStartMonth)
    return DatePeriod(
        start = LocalDate(previousStartMonth.first, previousStartMonth.second, 26),
        endInclusive = current.endInclusive,
    )
}

private fun previousMonth(year: Int, month: Int): Pair<Int, Int> =
    if (month == 1) year - 1 to 12 else year to month - 1

private fun nextMonth(year: Int, month: Int): Pair<Int, Int> =
    if (month == 12) year + 1 to 1 else year to month + 1
