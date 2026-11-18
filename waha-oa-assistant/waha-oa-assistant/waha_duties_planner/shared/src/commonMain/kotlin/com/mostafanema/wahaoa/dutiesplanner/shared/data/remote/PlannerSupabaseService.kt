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
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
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
            fetchAllRows("waha_drivers", RemoteWahaDriver::toEntity)
        }
        val rentDrivers = async {
            fetchAllRows("rent_drivers", RemoteRentDriver::toEntity)
        }
        val wahaCars = async {
            fetchAllRows("waha_cars", RemoteWahaCar::toEntity)
        }
        val fuelRefills = async {
            fetchAllRows("car_fuel_refills", RemoteFuelRefill::toEntity)
        }
        val driverLeaves = async {
            fetchAllRows("waha_driver_leaves", RemoteDriverLeave::toEntity)
        }
        val holidays = async {
            fetchAllRows("planner_holidays", RemoteHoliday::toEntity)
        }
        val wahaHistory = async {
            fetchAllRows("waha_assignment_history", RemoteWahaHistory::toEntity)
        }
        val rentHistory = async {
            fetchAllRows("rent_assignment_history", RemoteRentHistory::toEntity)
        }
        val users = async {
            fetchAllRows("saved_users") { it: RemoteSavedValue -> it.value }
        }
        val destinations = async {
            fetchAllRows("saved_destinations") { it: RemoteSavedValue -> it.value }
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

    suspend fun saveWahaDriverOrder(drivers: List<WahaDriverEntity>) {
        drivers.forEach { driver ->
            require(driver.id > 0) { "A saved driver is required before it can be reordered." }
            client.from("waha_drivers").update(driver.toRemoteWrite()) {
                filter { eq("id", driver.id) }
            }
        }
    }

    suspend fun saveRentDriverOrder(drivers: List<RentDriverEntity>) {
        drivers.forEach { driver ->
            require(driver.id > 0) { "A saved driver is required before it can be reordered." }
            client.from("rent_drivers").update(driver.toRemoteWrite()) {
                filter { eq("id", driver.id) }
            }
        }
    }

    suspend fun deleteWahaDriver(driverId: Long) = deleteById("waha_drivers", driverId)
    suspend fun deleteRentDriver(driverId: Long) = deleteById("rent_drivers", driverId)

    suspend fun saveWahaCar(car: WahaCarEntity) {
        upsertById("waha_cars", car.id, car.toRemoteWrite())
    }

    suspend fun saveWahaCarOrder(cars: List<WahaCarEntity>) {
        cars.forEach { car ->
            require(car.id > 0) { "A saved car is required before it can be reordered." }
            client.from("waha_cars").update(WahaCarWrite(car.type, car.plateNumber, car.status, car.displayOrder)) {
                filter { eq("id", car.id) }
            }
        }
    }

    suspend fun saveFuelRefill(refill: CarFuelRefillEntity) {
        upsertById("car_fuel_refills", refill.id, refill.toRemoteWrite())
    }

    suspend fun deleteFuelRefill(refillId: Long) = deleteById("car_fuel_refills", refillId)

    suspend fun saveDriverLeave(leave: WahaDriverLeaveEntity) {
        upsertById("waha_driver_leaves", leave.id, leave.toRemoteWrite())
    }

    suspend fun saveDriverLeaves(leaves: List<WahaDriverLeaveEntity>) {
        if (leaves.isEmpty()) return
        client.from("waha_driver_leaves").upsert(leaves.map(WahaDriverLeaveEntity::toRemoteWrite)) {
            onConflict = "driver_id,date"
            ignoreDuplicates = true
        }
    }

    suspend fun replaceDriverLeavePeriod(
        driverId: Long, originalStart: LocalDate, originalEnd: LocalDate,
        start: LocalDate?, end: LocalDate?,
    ) {
        client.postgrest.rpc("replace_driver_leave_period", buildJsonObject {
            put("p_driver_id", driverId)
            put("p_original_start", originalStart.toString())
            put("p_original_end", originalEnd.toString())
            put("p_start", start?.toString())
            put("p_end", end?.toString())
        })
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

    suspend fun deleteHistoryMonth(monthStart: LocalDate) {
        val parameters = DeleteHistoryMonthParameters(monthStart = monthStart.toString())
        client.postgrest.rpc(
            function = "delete_history_month",
            parameters = Json.encodeToJsonElement(parameters).jsonObject,
        )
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

        // Older deployments of replace_daily_plan accepted p_rent but did not persist it.
        // Verify the remote source of truth before the repository refreshes and replaces the
        // local cache. The direct repair keeps existing installations usable while the SQL
        // migration that restores atomic rent insertion is rolled out.
        if (!rentPlanMatches(fetchRentHistory(date), rent)) {
            replaceRentHistory(date, rent)
            check(rentPlanMatches(fetchRentHistory(date), rent)) {
                "The Waha plan was saved, but the rent plan could not be verified in Supabase. Please save again."
            }
        }
    }

    suspend fun fetchDailyPlan(
        date: LocalDate,
    ): Pair<List<WahaAssignmentHistoryEntity>, List<RentAssignmentHistoryEntity>> = coroutineScope {
        val waha = async { fetchWahaHistory(date) }
        val rent = async { fetchRentHistory(date) }
        waha.await() to rent.await()
    }

    suspend fun moveDailyPlanDate(fromDate: LocalDate, toDate: LocalDate) {
        val parameters = MoveDailyPlanDateParameters(
            fromDate = fromDate.toString(),
            toDate = toDate.toString(),
        )
        client.postgrest.rpc(
            function = "move_daily_plan_date",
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

    private suspend fun fetchWahaHistory(date: LocalDate): List<WahaAssignmentHistoryEntity> =
        client.from("waha_assignment_history").select {
            filter { eq("date", date.toString()) }
        }.decodeList<RemoteWahaHistory>().map(RemoteWahaHistory::toEntity)

    private suspend fun fetchRentHistory(date: LocalDate): List<RentAssignmentHistoryEntity> =
        client.from("rent_assignment_history").select {
            filter { eq("date", date.toString()) }
        }.decodeList<RemoteRentHistory>().map(RemoteRentHistory::toEntity)

    private suspend fun replaceRentHistory(
        date: LocalDate,
        records: List<RentAssignmentHistoryEntity>,
    ) {
        client.from("rent_assignment_history").delete {
            filter { eq("date", date.toString()) }
        }
        if (records.isNotEmpty()) {
            client.from("rent_assignment_history").insert(
                records.map { it.toRemoteWrite(includeDate = true) },
            )
        }
    }

    private suspend inline fun <reified Remote : Any, Entity> fetchAllRows(
        table: String,
        crossinline toEntity: (Remote) -> Entity,
    ): List<Entity> = collectAllPages { offset, pageSize ->
        client.from(table).select {
            order("id", Order.ASCENDING)
            range(offset.toLong(), (offset + pageSize - 1).toLong())
        }.decodeList<Remote>().map(toEntity)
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

private const val REMOTE_PAGE_SIZE = 1_000

internal suspend fun <T> collectAllPages(
    pageSize: Int = REMOTE_PAGE_SIZE,
    fetchPage: suspend (offset: Int, pageSize: Int) -> List<T>,
): List<T> {
    require(pageSize > 0) { "Page size must be positive." }
    val result = mutableListOf<T>()
    var offset = 0
    do {
        val page = fetchPage(offset, pageSize)
        result += page
        offset += page.size
    } while (page.size == pageSize)
    return result
}

internal fun rentPlanMatches(
    actual: List<RentAssignmentHistoryEntity>,
    expected: List<RentAssignmentHistoryEntity>,
): Boolean = actual.map(RentAssignmentHistoryEntity::remotePlanValue).sortedBy { it.driverId } ==
    expected.map(RentAssignmentHistoryEntity::remotePlanValue).sortedBy { it.driverId }

private data class RemoteRentPlanValue(
    val driverId: Long,
    val driverNameSnapshot: String,
    val carPlateSnapshot: String,
    val date: LocalDate,
    val usedBy: String?,
    val destination: String?,
    val dutyStatus: com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyStatus,
    val dutyType: com.mostafanema.wahaoa.dutiesplanner.shared.data.database.RentDutyType?,
)

private fun RentAssignmentHistoryEntity.remotePlanValue() = RemoteRentPlanValue(
    driverId = driverId,
    driverNameSnapshot = driverNameSnapshot.trim(),
    carPlateSnapshot = carPlateSnapshot.trim(),
    date = date,
    usedBy = usedBy?.trim()?.ifEmpty { null },
    destination = destination?.trim()?.ifEmpty { null },
    dutyStatus = dutyStatus,
    dutyType = dutyType,
)
