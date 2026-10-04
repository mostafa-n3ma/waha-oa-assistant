# Windows Signed Forms release handoff

## Request and current state

The user wants a ready-to-install Windows package (`.msi` or `.exe`) that can be transferred to the Windows machine. They do not want to fetch source and run a full build manually on Windows. The Mac-side attempt to start the existing VMware Fusion Windows VM was stopped at the user's request. This handoff describes what to do when the user asks the Windows Codex chat to proceed.

The implementation is committed on `main` as `f8d2734` (`Add cross-device OA submission queue and planner updates`). This handoff and later cleanup commits are also on `main`. Before building, fetch the newest `origin/main` and verify that the working checkout contains the implementation and this handoff. Do not assume a local checkout is current merely because it has this file.

The Mac OA app was rebuilt with `./gradlew :desktopApp:packageDmg` and installed at `/Applications/WahaOAAssistance.app`. No Windows MSI or EXE has been built from the new source, and no live phone-to-Windows OA submission has been verified.

## Repository layout and build

### Required sequence for Windows Codex

1. Check the VM's power state. Preserve any existing Windows checkout changes; inspect `git status` before updating it.
2. Fetch the latest repository updates. If the Windows checkout is clean and on `main`, run `git fetch origin` followed by `git pull --ff-only origin main`. Verify that `git log -1` matches the remote head and that commit `f8d2734` is in history. If no checkout exists, clone the repository once from `https://github.com/mostafa-n3ma/waha-oa-assistant.git`.
3. Supply the ignored Supabase configuration described below; verify that both values are present without printing either value. Inspect the already installed Signed Forms version and choose a newer installer version if the current package version would prevent an upgrade.
4. Build the release MSI using the script below. Check that the package actually contains the updated Windows app, both agents, and `IEDriverServer.exe`.
5. **Install that exact MSI inside the Windows VM**, replacing/upgrading the old Signed Forms installation. Launch the installed app and verify basic startup, Supabase sign-in, read-only OA access/session import, and queue connection. Do not trigger a real OA submission without the user's chosen draft.
6. Copy the tested MSI to an easy-to-transfer location, then report its path, size, SHA-256 hash, installed app version, and what verification passed or remains untested. The user's goal is to transfer and run the installer on another Windows machine without building from source there.

From the repository root, the Windows application is in `waha-oa-assistant/waha-oa-assistant/signedFormsDesktopApp`. The packaging script is `waha-oa-assistant/waha-oa-assistant/build-windows-signed-forms.ps1`; run it in PowerShell from its own directory after the checkout and local configuration are ready:

```powershell
Set-Location .\waha-oa-assistant\waha-oa-assistant
.\build-windows-signed-forms.ps1
```

The script publishes two self-contained win-x86 .NET 8 agents, includes `IEDriverServer.exe`, then runs Gradle `:signedFormsDesktopApp:packageMsi`. It expects `.NET 8 SDK` at `%LOCALAPPDATA%\Microsoft\dotnet\dotnet.exe` and Amazon Corretto JDK 21 at `%LOCALAPPDATA%\AmazonCorretto\jdk21.0.11_10`. It prints the completed MSI path under `%LOCALAPPDATA%\WahaOaBuild\signedFormsDesktopApp\compose\binaries\main\msi`. This is a Windows-specific packaging path; the Mac has not produced that MSI.

The Windows guest is Windows 11 ARM. The project uses win-x86 agents for the existing IE Mode/ActiveX workflow. Preserve its working Edge profile, IE Mode configuration, ActiveX registration, certificates, and signing material. See `docs/windows-vm-cleanup-handoff.md` and `docs/windows-submit-agent.md`.

## Supabase configuration and runtime flow

`waha_duties_planner/supabase/planner.local.properties` is ignored by Git. It has both `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` on the Mac, but a fresh Windows checkout will need those values supplied from the existing Supabase project before building. Use `planner.local.properties.example` as the format. Never put service-role keys, OA cookies, passwords, or certificates into Git or the handoff.

The following SQL files must be applied to the same Supabase project as Car Daily Planner, in order, skipping those already applied:

1. `waha_duties_planner/supabase/migrations/202610040001_oa_session_sync.sql`
2. `waha_duties_planner/supabase/migrations/202610040002_oa_submission_queue.sql`
3. `waha_duties_planner/supabase/migrations/202610040003_oa_submission_status_details.sql`
4. `waha_duties_planner/supabase/migrations/202610040004_oa_submission_realtime.sql`

Their application to the live project has **not** been verified. The last migration enables Realtime notifications for the queue table.

Once built and installed, sign into the same Supabase account in OA assistance on phone, Mac, and Windows. The phone can publish an OA session after CAPTCHA login; Mac and Windows can import it if OA accepts those cookies on another device. The Windows Signed Forms app must remain open in an unlocked, logged-in desktop session. A phone/Mac draft's **Submit via Windows** action creates a queue row. Windows listens over Realtime, claims it, checks the live OA application, performs the IE Mode/ActiveX submission, and updates **Actions → Submission requests**. OA's refreshed application list remains authoritative. See `docs/oa-session-sync.md` and `docs/remote-submission-queue.md` for details and limitations.

## Delivery and verification

Produce a single MSI (or a small archive containing that MSI) for the user to transfer by email or another channel. Report its path, size, and SHA-256 hash. Do not email or upload it without the user's specific destination and authorization. The user should only need to run the installer on Windows; explain any one-time runtime or app-login steps.

Verify that the MSI contains the updated Signed Forms app plus both .NET agents and `IEDriverServer.exe`. A successful compile/package does not prove that an OA submission works. After installation, test Supabase sign-in and read-only OA session import first. Perform a real submission only for a draft the user explicitly chooses to submit; monitor queue status and verify the resulting state in OA.

## VMware note

The existing VM bundle is `/Users/mostafanema/Virtual Machines.localized/Windows 11 64-bit Arm.vmwarevm`. A command-line `vmrun start` failed because the VM is encrypted and requested its password. Starting from VMware Fusion's UI proceeded to a “moved or copied” dialog; **I Moved It** was selected to preserve identity. Fusion then displayed a warning that its configured Windows ISO path was missing and the virtual CD-ROM would start disconnected. The user immediately said “wait stop”, and no further VM action was taken. Its current power state should be checked before doing anything else; do not assume it is off or on.
