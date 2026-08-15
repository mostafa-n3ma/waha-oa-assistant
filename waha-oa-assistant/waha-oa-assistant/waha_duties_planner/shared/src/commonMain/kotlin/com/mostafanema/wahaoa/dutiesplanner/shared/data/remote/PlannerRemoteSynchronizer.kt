package com.mostafanema.wahaoa.dutiesplanner.shared.data.remote

import com.mostafanema.wahaoa.dutiesplanner.shared.data.database.PlannerDao
import com.mostafanema.wahaoa.dutiesplanner.shared.data.preferences.PlannerSavedValuesStore

class PlannerRemoteSynchronizer(
    private val service: PlannerSupabaseService,
    private val dao: PlannerDao,
    private val savedValuesStore: PlannerSavedValuesStore,
) {
    suspend fun refreshLocalCache() {
        val snapshot = service.fetchSnapshot()
        dao.replaceRemoteCache(
            wahaDrivers = snapshot.wahaDrivers,
            rentDrivers = snapshot.rentDrivers,
            wahaCars = snapshot.wahaCars,
            fuelRefills = snapshot.fuelRefills,
            driverLeaves = snapshot.driverLeaves,
            holidays = snapshot.holidays,
            wahaHistory = snapshot.wahaHistory,
            rentHistory = snapshot.rentHistory,
        )
        savedValuesStore.replaceAll(snapshot.savedUsers, snapshot.savedDestinations)
    }
}
