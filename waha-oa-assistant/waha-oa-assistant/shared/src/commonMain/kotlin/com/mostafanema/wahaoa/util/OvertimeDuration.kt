package com.mostafanema.wahaoa.util

fun overtimeDurationHours(fromTime: String, toTime: String): Double? {
    val fromMinutes = fromTime.toMinutesOrNull() ?: return null
    val toMinutes = toTime.toMinutesOrNull() ?: return null
    val durationMinutes = toMinutes - fromMinutes
    return durationMinutes.takeIf { it > 0 }?.div(60.0)
}

private fun String.toMinutesOrNull(): Int? {
    val parts = split(':')
    if (parts.size != 2) return null
    val hour = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
    val minute = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
    return hour * 60 + minute
}
