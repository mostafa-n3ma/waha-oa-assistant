package com.mostafanema.wahaoa.dutiesplanner.shared.ui.history

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.DailyHistorySummary
import com.mostafanema.wahaoa.dutiesplanner.shared.domain.toCalendarMonthPeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

internal data class HistoryMonthPeriod(
    val year: Int,
    val month: Month,
    val plans: List<DailyHistorySummary>,
) {
    val key: String = "$year-${month.ordinal + 1}"
    val startDate: LocalDate = LocalDate(year, month, 1)
    val endDate: LocalDate = startDate.toCalendarMonthPeriod().endInclusive
    val title: String = "${month.displayName()} $year"
}

internal fun groupHistoryByMonth(summaries: List<DailyHistorySummary>): List<HistoryMonthPeriod> =
    summaries
        .groupBy { it.date.year to it.date.month }
        .map { (period, plans) ->
            HistoryMonthPeriod(
                year = period.first,
                month = period.second,
                plans = plans.sortedByDescending(DailyHistorySummary::date),
            )
        }
        .sortedWith(compareByDescending<HistoryMonthPeriod> { it.year }.thenByDescending { it.month.ordinal })

private fun Month.displayName(): String = name.lowercase().replaceFirstChar(Char::uppercase)
