package com.mostafanema.wahaoa.util

import kotlinx.datetime.LocalDate

fun annualLeaveDuration(startDate: LocalDate, endDate: LocalDate): Int? {
    val days = endDate.toEpochDays() - startDate.toEpochDays() + 1
    return days.takeIf { it > 0 }?.toInt()
}

fun String.toOaLocalDateOrNull(): LocalDate? = runCatching {
    LocalDate.parse(trim().replace('/', '-'))
}.getOrNull()
