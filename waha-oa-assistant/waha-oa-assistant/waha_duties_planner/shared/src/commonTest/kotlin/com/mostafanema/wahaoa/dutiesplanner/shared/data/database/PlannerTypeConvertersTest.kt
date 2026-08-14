package com.mostafanema.wahaoa.dutiesplanner.shared.data.database

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlannerTypeConvertersTest {
    private val converters = PlannerTypeConverters()

    @Test
    fun convertsLocalDateWithoutLosingTheCalendarDay() {
        val date = LocalDate(2026, 8, 8)
        assertEquals(date, converters.stringToLocalDate(converters.localDateToString(date)))
    }

    @Test
    fun convertsEveryPlannerEnumUsingStableNames() {
        assertEquals(
            WahaCarType.BULLETPROOF_PICKUP,
            converters.stringToWahaCarType("BULLETPROOF_PICKUP"),
        )
        assertEquals(WahaDutyType.OVERTIME, converters.stringToWahaDutyType("OVERTIME"))
        assertEquals(RentDutyStatus.ON_REST, converters.stringToRentDutyStatus("ON_REST"))
        assertEquals(RentDutyType.BAGHDAD, converters.stringToRentDutyType("BAGHDAD"))
        assertNull(converters.stringToRentDutyType(null))
    }
}
