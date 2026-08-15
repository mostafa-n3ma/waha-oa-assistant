package com.mostafanema.wahaoa.dutiesplanner.shared.data.remote

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.CarFuelRefillEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerHolidayEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaAssignmentHistoryEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaCarEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDriverEntity
import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.WahaDriverLeaveEntity
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

class PlannerSupabaseService private constructor(
    private val client: SupabaseClient,
) {
    val sessionStatus: StateFlow<SessionStatus> = client.auth.sessionStatus

    suspend fun awaitInitialization() {
        client.auth.awaitInitialization()
    }

    suspend fun signIn(email: String, password: String) {
        require(email.isNotBlank()) { "Email is required." }
        require(password.isNotBlank()) { "Password is required." }
        client.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    suspend fun signOut() {
        client.auth.signOut()
    }

    suspend fun fetchSnapshot(): PlannerRemoteSnapshot = coroutineScope {
        val wahaDrivers = async {
            client.from("waha_drivers").select().decodeList<RemoteWahaDriver>().map { it.toEntity() }
        }
        val rentDrivers = async {
            client.from("rent_drivers").select().decodeList<RemoteRentDriver>().map { it.toEntity() }
        }
        val wahaCars = async {
            client.from("waha_cars").select().decodeList<RemoteWahaCar>().map { it.toEntity() }
        }
        val fuelRefills = async {
            client.from("car_fuel_refills").select().decodeList<RemoteFuelRefill>().map { it.toEntity() }
        }
        val driverLeaves = async {
            client.from("waha_driver_leaves").select().decodeList<RemoteDriverLeave>().map { it.toEntity() }
        }
        val holidays = async {
            client.from("planner_holidays").select().decodeList<RemoteHoliday>().map { it.toEntity() }
        }
        val wahaHistory = async {
            client.from("waha_assignment_history").select().decodeList<RemoteWahaHistory>().map { it.toEntity() }
        }
        val rentHistory = async {
            client.from("rent_assignment_history").select().decodeList<RemoteRentHistory>().map { it.toEntity() }
        }
        val users = async {
            client.from("saved_users").select().decodeList<RemoteSavedValue>().map { it.value }
        }
        val destinations = async {
            client.from("saved_destinations").select().decodeList<RemoteSavedValue>().map { it.value }
        }

        PlannerRemoteSnapshot(
            wahaDrivers = wahaDrivers.await(),
            rentDrivers = rentDrivers.await(),
            wahaCars = wahaCars.await(),
            fuelRefills = fuelRefills.await(),
            driverLeaves = driverLeaves.await(),
            holidays = holidays.await(),
            wahaHistory = wahaHistory.await(),
            rentHistory = rentHistory.await(),
            savedUsers = users.await(),
            savedDestinations = destinations.await(),
        )
    }

    suspend fun saveWahaDriver(driver: WahaDriverEntity) {
        upsertById("waha_drivers", driver.id, driver.toRemoteWrite())
    }

    suspend fun saveRentDriver(driver: RentDriverEntity) {
        upsertById("rent_drivers", driver.id, driver.toRemoteWrite())
    }

    suspend fun deleteWahaDriver(driverId: Long) = deleteById("waha_drivers", driverId)
    suspend fun deleteRentDriver(driverId: Long) = deleteById("rent_drivers", driverId)

    suspend fun saveWahaCar(car: WahaCarEntity) {
        upsertById("waha_cars", car.id, car.toRemoteWrite())
    }

    suspend fun saveFuelRefill(refill: CarFuelRefillEntity) {
        upsertById("car_fuel_refills", refill.id, refill.toRemoteWrite())
    }

    suspend fun deleteFuelRefill(refillId: Long) = deleteById("car_fuel_refills", refillId)

    suspend fun saveDriverLeave(leave: WahaDriverLeaveEntity) {
        upsertById("waha_driver_leaves", leave.id, leave.toRemoteWrite())
    }

    suspend fun deleteDriverLeave(driverId: Long, date: LocalDate) {
        client.from("waha_driver_leaves").delete {
            filter {
                eq("driver_id", driverId)
                eq("date", date.toString())
            }
        }
    }

    suspend fun saveHoliday(holiday: PlannerHolidayEntity) {
        upsertById("planner_holidays", holiday.id, holiday.toRemoteWrite())
    }

    suspend fun deleteHoliday(holidayId: Long) = deleteById("planner_holidays", holidayId)

    suspend fun saveWahaHistory(record: WahaAssignmentHistoryEntity) {
        upsertById("waha_assignment_history", record.id, record.toRemoteWrite())
    }

    suspend fun saveRentHistory(record: RentAssignmentHistoryEntity) {
        upsertById("rent_assignment_history", record.id, record.toRemoteWrite())
    }

    suspend fun deleteWahaHistory(recordId: Long) = deleteById("waha_assignment_history", recordId)
    suspend fun deleteRentHistory(recordId: Long) = deleteById("rent_assignment_history", recordId)

    suspend fun deleteDailyHistory(date: LocalDate) {
        client.from("waha_assignment_history").delete { filter { eq("date", date.toString()) } }
        client.from("rent_assignment_history").delete { filter { eq("date", date.toString()) } }
    }

    suspend fun replaceDailyPlan(
        date: LocalDate,
        waha: List<WahaAssignmentHistoryEntity>,
        rent: List<RentAssignmentHistoryEntity>,
    ) {
        val parameters = ReplaceDailyPlanParameters(
            date = date.toString(),
            waha = waha.map { it.toRemoteWrite(includeDate = false) },
            rent = rent.map { it.toRemoteWrite(includeDate = false) },
        )
        client.postgrest.rpc(
            function = "replace_daily_plan",
            parameters = Json.encodeToJsonElement(parameters).jsonObject,
        )
    }

    suspend fun addSavedUser(value: String) = insertSavedValue("saved_users", value)
    suspend fun addSavedDestination(value: String) = insertSavedValue("saved_destinations", value)
    suspend fun updateSavedUser(previousValue: String, newValue: String) =
        updateSavedValue("saved_users", previousValue, newValue)
    suspend fun updateSavedDestination(previousValue: String, newValue: String) =
        updateSavedValue("saved_destinations", previousValue, newValue)
    suspend fun deleteSavedUser(value: String) = deleteSavedValue("saved_users", value)
    suspend fun deleteSavedDestination(value: String) = deleteSavedValue("saved_destinations", value)

    private suspend inline fun <reified T : Any> upsertById(table: String, id: Long, value: T) {
        if (id == 0L) {
            client.from(table).insert(value)
        } else {
            client.from(table).update(value) { filter { eq("id", id) } }
        }
    }

    private suspend fun deleteById(table: String, id: Long) {
        require(id > 0) { "A saved remote ID is required." }
        client.from(table).delete { filter { eq("id", id) } }
    }

    private suspend fun insertSavedValue(table: String, value: String) {
        val cleanValue = value.trim()
        require(cleanValue.isNotEmpty()) { "The value cannot be empty." }
        client.from(table).insert(SavedValueWrite(cleanValue))
    }

    private suspend fun updateSavedValue(table: String, previousValue: String, newValue: String) {
        val cleanValue = newValue.trim()
        require(cleanValue.isNotEmpty()) { "The value cannot be empty." }
        client.from(table).update(SavedValueWrite(cleanValue)) {
            filter { eq("value", previousValue.trim()) }
        }
    }

    private suspend fun deleteSavedValue(table: String, value: String) {
        client.from(table).delete { filter { eq("value", value.trim()) } }
    }

    companion object {
        fun createOrNull(): PlannerSupabaseService? {
            val url = PlannerSupabaseBuildConfig.url.trim().removeSuffix("/")
            val publishableKey = PlannerSupabaseBuildConfig.publishableKey.trim()
            if (url.isEmpty() || publishableKey.isEmpty()) return null
            return PlannerSupabaseService(
                createSupabaseClient(
                    supabaseUrl = url,
                    supabaseKey = publishableKey,
                ) {
                    install(Auth)
                    install(Postgrest)
                },
            )
        }
    }
}
