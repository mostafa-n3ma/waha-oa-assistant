This is a Kotlin Multiplatform project targeting Android, iOS, Desktop (JVM).

* [/iosApp](./iosApp/iosApp) contains an iOS application. Even if you’re sharing your UI with Compose Multiplatform,
  you need this entry point for your iOS app. This is also where you should add SwiftUI code for your project.

* [/shared](./shared/src) is for code that will be shared across your Compose Multiplatform applications.
  It contains several subfolders:
  - [commonMain](./shared/src/commonMain/kotlin) is for code that’s common for all targets.
  - Other folders are for Kotlin code that will be compiled for only the platform indicated in the folder name.
    For example, if you want to use Apple’s CoreCrypto for the iOS part of your Kotlin app,
    the [iosMain](./shared/src/iosMain/kotlin) folder would be the right place for such calls.
    Similarly, if you want to edit the Desktop (JVM) specific part, the [jvmMain](./shared/src/jvmMain/kotlin)
    folder is the appropriate location.

### Running the apps

Use the run configurations provided by the run widget in your IDE's toolbar. You can also use these commands and options:

- Android app: `./gradlew :androidApp:assembleDebug`
- Desktop app:
  - Hot reload: `./gradlew :desktopApp:hotRun --auto`
  - Standard run: `./gradlew :desktopApp:run`
- iOS app: open the [/iosApp](./iosApp) directory in Xcode and run it from there.

### Timesheet event export

Refresh applications before opening **Export timesheet events**. The CSV uses cached
submitted/completed applications from the current and previous payroll periods;
drafts are excluded. Exporting does not certify approval (the existing status
columns remain `FALSE` for later reconciliation).

Swap applications (OA flow 178) export one `SWAP` row per application with the
employee ID/name, `START_DATE` = work date, and `END_DATE` = rest date (not a
continuous date range). `DURATION` is the number of swapped days, not the gap
between the dates. For multi-day swaps these columns contain each period's first
date, and `NOTE` preserves both full ranges plus the OA application number.
Both dates are retained when either period overlaps the export window. Missing/invalid dates or
unmatched employees are reported under **Skipped applications**. Existing CSV
columns and non-swap event rows are unchanged.

### Desktop release builds

The repository-root workflow `.github/workflows/desktop-release.yml` runs after
pushes to `main` or `dev` that change this app, and can also be started manually
from GitHub Actions. It has two build jobs: Windows x64 and macOS Apple Silicon.
After both succeed, one GitHub prerelease contains OA Assistant MSI and DMG
installers, the Windows Signed Forms MSI, and their SHA-256 checksum files.
Versions use `1.1.<workflow run number>`. Rerunning a run replaces its assets.

Configure repository Actions variables (or secrets) `SUPABASE_URL` and
`SUPABASE_PUBLISHABLE_KEY` before running the workflow. Use only the public
publishable/anon key, never a service-role key. CI writes the ignored local build
configuration; credentials and OA session cookies are not committed. The builds
bundle Java; Signed Forms also bundles its .NET engines and IE driver.

For gateway heartbeat testing on a Windows laptop, download **WahaSignedForms**,
sign into the existing Supabase account, and keep the app open. It is the current
reporting host, not a new standalone gateway. IE/ActiveX setup is still needed
for signing and submission. The macOS installer is for Apple Silicon only.
Installers currently have no release code-signing certificate; the DMG is not
notarized. Publishing installers does not add automatic updates to installed apps.

### Running tests

Use the run button in your IDE's editor gutter, or run tests using Gradle tasks:

- Android tests: `./gradlew :shared:testAndroidHostTest`
- Desktop tests: `./gradlew :shared:jvmTest`
- iOS tests: `./gradlew :shared:iosSimulatorArm64Test`

---

Learn more about [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html)…
