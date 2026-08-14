# Car Daily Planner

This directory is an isolated Compose Multiplatform application inside the Waha Assistance Gradle build.

## Modules

- `androidApp`: Android launcher (`com.mostafanema.wahaoa.dutiesplanner`)
- `desktopApp`: JVM desktop launcher
- `iosApp`: SwiftUI/Xcode launcher that embeds the shared Compose controller
- `shared`: shared Compose entry point and the Car Daily Planner Room database

The existing Waha Assistance launchers and `:shared` module are not dependencies of this application.

## Database

`WahaDutiesPlannerDatabase` owns these tables:

1. `waha_drivers`
2. `rent_drivers`
3. `waha_cars`
4. `car_fuel_refills`
5. `waha_driver_leaves`
6. `waha_assignment_history`
7. `rent_assignment_history`

`PlannerDao.replaceHistoryForDate` maps the future daily-plan UI state into the two history tables in one transaction. Waha overtime is excluded from regular-duty totals, and rental rest is included in attendance totals.

## Sync boundary

Room is currently local to each platform. Google Sheets synchronization is intentionally not implemented yet. It should be added behind a shared sync repository after defining remote IDs, conflict resolution, deletion handling, authentication, and the Apps Script API contract.

## Verification

```shell
./gradlew :waha_duties_planner:shared:allTests \
  :waha_duties_planner:androidApp:assembleDebug \
  :waha_duties_planner:desktopApp:compileKotlin
```

The iOS project is at `iosApp/iosApp.xcodeproj`; its build phase invokes `:waha_duties_planner:shared:embedAndSignAppleFrameworkForXcode`.
