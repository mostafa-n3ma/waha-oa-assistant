# WAHA Timesheet Assistance

Standalone Compose Desktop application for local timesheet workflows.

The app uses a dedicated WAHA Timesheet icon: the original WAHA droplet and waves combined
with a spreadsheet and attendance-clock badge, making it distinct from other WAHA apps.

The first workflow imports a biometric attendance workbook, groups every row by employee,
generates one employee-specific JPEG report, maintains a private local WhatsApp directory,
and sends reviewed reports through a secured local WAHA gateway running in Docker.

Generated reports show Check-in, Noon, Check-out, Duration, Late, Missing noon, and Early
in separate columns. Imports match both workbook header rows by name, supporting the original
ten-column layout and the newer Clock-Noon / No check-in at noon layout without shifting values.
Calculated cells use Excel's saved results (including array formulas): Clock-Noon selects the first
raw punch between 10:55 and 13:05 inclusive. Missing noon preserves the workbook's `No` flag.
Save/recalculate the workbook in Excel before importing if its formulas or raw punches changed.
When calculated First, Last, or Duration values are absent, the report preserves the available
raw biometric timestamps and leaves the unavailable fields blank.

## Run

```shell
./gradlew run
```

## Test

```shell
./gradlew test
```

## Build a macOS installer

```shell
./gradlew packageDmg
```

WhatsApp sending is independent from the current workbook session. Choose any folder that
contains previously generated JPG/JPEG reports; the app matches each image to the persistent
employee directory by employee name and biometric ID. It shows missing images before sending,
supports sending one employee, and provides a popup for selecting any group of employees.
Changing row counts or date ranges does not change recipient matching.

Every employee found during import is added to the local directory automatically. Open the
Employee Numbers screen to enter or update each employee's international WhatsApp number.

Employee contacts are stored locally in SQLite under the current user's application-data
directory. Biometric rows are processed in memory and are not persisted.

No Waha OA server is used. The app reads the local WAHA API key from the macOS Keychain and
calls only `http://127.0.0.1:3000`. Each selected JPG/JPEG is Base64-encoded in the localhost
request to `POST /api/sendImage`; employee file paths and batch JSON manifests are not sent.

Single-recipient delivery starts immediately after confirmation. Multi-recipient delivery is
sequential: after each send, the app polls the returned message ID for a WhatsApp acknowledgement
for up to 10 seconds, records the result, and continues immediately. There is no fixed safety
pause between employees. The latest result for every selected employee is shown and recorded in
the local SQLite send history.

Docker lifecycle is managed lazily by the app. Opening the WhatsApp screen starts Docker Desktop
and the `waha-timesheet-gateway` container if required. Closing the app stops the WAHA container;
Docker Desktop is also stopped when no unrelated containers remain running. The named Docker
volume preserves WhatsApp pairing while the container and Docker Desktop are stopped.
