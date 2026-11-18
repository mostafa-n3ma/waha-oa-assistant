package com.mostafanema.wahaoa.util

import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

internal fun swapDateError(
    workStart: LocalDate, workEnd: LocalDate, restStart: LocalDate, restEnd: LocalDate,
    today: LocalDate? = null,
): String? {
    if (workEnd < workStart) return "Work end date cannot precede work start date."
    if (restEnd < restStart) return "Rest end date cannot precede rest start date."
    if (workStart <= restEnd && restStart <= workEnd) return "Work and rest dates cannot overlap."
    val count = workEnd.toEpochDays() - workStart.toEpochDays() + 1
    if (count != restEnd.toEpochDays() - restStart.toEpochDays() + 1) return "Work and rest periods must have the same number of days."
    if (count > 2) return "Work dates must be Fridays or Saturdays."
    for (day in workStart.toEpochDays()..workEnd.toEpochDays()) {
        if (LocalDate.fromEpochDays(day).dayOfWeek.isoDayNumber !in 5..6) return "Work dates must be Fridays or Saturdays."
    }
    if (restEnd.toEpochDays() - restStart.toEpochDays() >= 5) return "Rest dates must exclude Fridays and Saturdays."
    for (day in restStart.toEpochDays()..restEnd.toEpochDays()) {
        if (LocalDate.fromEpochDays(day).dayOfWeek.isoDayNumber in 5..6) return "Rest dates must exclude Fridays and Saturdays."
    }
    if (today != null && (workStart <= today || restStart <= today)) return "Apply at least one day before the earliest swap date."
    return null
}
