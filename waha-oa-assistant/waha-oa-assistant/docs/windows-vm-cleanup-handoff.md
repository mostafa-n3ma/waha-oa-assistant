# Windows VM Cleanup Handoff

## Purpose

Prepare the existing Windows 11 ARM VMware Fusion virtual machine to become a
small, dedicated Waha OA workstation. The cleaned VM will continue to work in
VMware Fusion and a copy will later be converted and tested in UTM on a
dedicated iPhone.

Reliability and preservation of the working Waha submission environment take
priority over maximum disk-space savings.

## Known VM configuration

The Mac-side inspection on 2026-07-28 found:

- VMware display name: `Windows 11 64-bit Arm`
- Guest architecture: Windows 11 ARM64
- Firmware: UEFI
- Virtual TPM: present
- Guest memory: 4 GB
- Virtual CPUs: 2
- Virtual disk controller: NVMe
- Virtual disk format: split, growable VMDK
- VMware bundle size on the Mac: approximately 64 GB
- Snapshot chain: none detected
- Networking: VMware NAT using `vmxnet3`
- The VM configuration contains VMware encryption metadata required by its
  virtual TPM.

Do not edit the VMX, VMDK, NVRAM, virtual TPM, firmware, or encryption settings
from inside Windows. Disk conversion and compaction are Mac-side tasks that
will be performed only after Windows cleanup and Waha verification.

## Required outcome

The VM should retain everything required to:

1. Start Windows reliably.
2. Connect to the OA network.
3. Run the Waha desktop/signed-forms application.
4. Open Microsoft Edge in Internet Explorer Mode.
5. Load the genuine OA ActiveX signing control.
6. Log in, open a TODO application, upload or access a PDF, sign, and submit.
7. Run the x86 Windows submit agent and Internet Explorer Driver.

The repository's detailed signing dependency and submission design are in
[`windows-submit-agent.md`](windows-submit-agent.md).

## Components that must be preserved

Do not uninstall, disable, reset, or aggressively clean any of the following:

- Microsoft Edge and Edge Update components
- Edge Internet Explorer Mode policies, site lists, and user/profile settings
- Internet Explorer compatibility components
- MSHTML, Trident, ActiveX, COM, OLE, and related Windows optional features
- Internet Options, security zones, Trusted Sites, and compatibility settings
- The OA ActiveX signing control, including its DLL and COM registration
- User and machine certificates, certificate stores, private keys, and signing
  material
- Waha desktop, signed-forms, capture, or submit applications
- `WahaOaSubmitAgent.exe`, `IEDriverServer.exe`, or their runtime files
- .NET Framework components
- Installed .NET runtimes until their consumers have been positively identified
- Microsoft Visual C++ redistributables, including x86 packages
- Windows on ARM x86/x64 application-emulation components
- VMware Tools, VMware drivers, and `vmxnet3` networking
- Windows networking, TLS, cryptography, authentication, printing-to-PDF, and
  file-picker components
- PowerShell, Windows Installer, servicing stack, Windows Update infrastructure,
  Microsoft Defender, or Windows recovery components
- Any unknown item whose relationship to Waha has not been established

Do not clear Edge browsing data, cookies, saved sessions, site permissions,
compatibility data, or the Edge profile during the first cleanup pass. The OA
session may be replaceable, but the complete working profile is more valuable
than the small amount of space it consumes.

## Safety rules

- Start with a read-only inventory and report before deleting or uninstalling.
- Show the user the proposed removals and estimated recoverable space first.
- Treat unknown applications and Windows components as required until proven
  otherwise.
- Never use registry cleaners, driver cleaners, debloat scripts, component-store
  deletion scripts, or third-party cleanup utilities.
- Do not manually delete files under `C:\Windows\WinSxS`, `C:\Windows\Installer`,
  `C:\Program Files`, `C:\Program Files (x86)`, `C:\ProgramData`, or certificate
  and cryptographic directories.
- Do not disable security services merely to reduce RAM or disk use.
- Do not run `sysprep`, reset Windows, change the Windows edition, or remove the
  current Windows user profile.
- Do not enable CompactOS, NTFS compression, or filesystem deduplication in the
  first pass.
- Do not remove recovery partitions or change partitions from Windows.
- Do not expose or commit credentials, cookies, private keys, certificate
  contents, employee information, OA form contents, or personal filenames.
- Prefer reversible application uninstallation and supported Windows cleanup
  mechanisms over manual deletion.
- Keep a before/after record of free space on `C:`.

## Phase 1: read-only inventory

Before changing anything, inspect and report:

- Windows edition, version, build, architecture, activation status, and uptime
- Total, used, and free space for every volume
- Largest top-level directories and largest user-profile directories
- Installed applications with publisher, version, architecture where known,
  and estimated size
- Installed .NET SDKs and runtimes
- Development tools, IDEs, Android tooling, SDKs, build caches, package caches,
  and source checkouts
- Windows optional features relevant to IE, legacy components, .NET, and PDF
- Startup applications, scheduled third-party tasks, and non-Microsoft services
- Contents and sizes of Desktop, Downloads, Documents, Videos, Pictures, and
  Recycle Bin, without including sensitive file contents in the report
- Windows temporary storage categories
- Windows Update/download cache and Delivery Optimization cache size
- Component store analysis using supported DISM analysis
- Crash dumps, memory dumps, error-reporting queues, and diagnostic log sizes
- Browser cache sizes without opening or exporting browser-profile data
- Restore points, reserved storage, hibernation status, and page-file size
- Whether BitLocker or device encryption is enabled
- Exact installed Waha applications and the locations of the ActiveX signing
  DLL, `WahaOaSubmitAgent.exe`, and `IEDriverServer.exe`
- Registration details for ActiveX CLSID
  `{77709A87-71F9-41AE-904F-886976F99E3E}`, without exporting secrets

Produce a proposed-removal table containing the item, location/application,
reason, estimated saving, risk level, and rollback method. Stop for user review
before Phase 2.

## Phase 2: conservative cleanup

After the user approves the proposed-removal table, the normally safe first pass
may include:

- Windows temporary files using supported Windows cleanup mechanisms
- Recycle Bin contents after listing them
- Old crash dumps and Windows Error Reporting queues
- Windows Update download cache after confirming no update is pending
- Delivery Optimization cache
- Supported DISM component-store cleanup, but never `ResetBase` in the first pass
- Clearly disposable application caches that are unrelated to Waha or Edge
- Old installers and ISO files that the user explicitly approves
- User-approved files from Desktop and Downloads
- User-approved development repositories, build outputs, Gradle caches, NuGet
  caches, Android SDKs, IDE caches, and obsolete development tools
- User-approved applications such as games, trial software, Teams, Xbox
  components, or unrelated utilities

Potentially removable applications must be handled individually. Do not bulk
remove Windows provisioned applications or use a generic Windows debloat list.

## Items requiring separate approval

Do not change these merely because they consume significant space:

- Hibernation and `hiberfil.sys`
- Page file and virtual-memory settings
- System Restore and restore points
- Windows reserved storage
- OneDrive or cloud-file synchronization
- Windows language packs
- Printer, scanner, camera, smart-card, or security-device software
- VPN clients, company security agents, endpoint protection, and certificates
- Any .NET SDK/runtime or Visual C++ redistributable
- Any VMware component
- Any application published by the OA/Waha vendor or an unknown publisher

## Phase 3: verification inside Windows

After cleanup, restart Windows and verify all of the following before declaring
the Windows work complete:

- Windows starts without repair prompts or new device errors.
- VMware Tools, networking, keyboard, mouse, display, and time synchronization
  work.
- Edge starts with the existing profile.
- The OA site opens in Edge IE Mode.
- `window.ActiveXObject` and `DWebSignSeal` are available on the editable form.
- The OA login/session flow works.
- The Waha application opens and can list or open applications.
- A PDF can be selected or uploaded.
- The Windows submit agent can locate Edge and `IEDriverServer.exe`.
- A controlled test submission succeeds exactly once, with explicit user
  confirmation, if an appropriate test item is available.
- Event Viewer contains no new recurring critical error attributable to cleanup.

If Waha or ActiveX fails, stop. Record what changed and restore or reinstall the
most recent related removal before doing further cleanup.

## Windows-side completion report

Windows Codex should give the user a concise final report containing:

- Free space before cleanup
- Free space after cleanup
- Total logical space recovered inside Windows
- Applications uninstalled
- Major file/cache categories removed
- Items deliberately preserved because they were uncertain or Waha-related
- Restart and Waha verification results
- Any remaining recommended cleanup that was not performed

The report must be sanitized. Do not commit usernames, credentials, cookies,
certificate data, employee information, OA application contents, or lists of
personal files. A sanitized report may later be added to this documentation if
the user requests it.

## Mac-side follow-up

When Windows cleanup and Waha verification are complete:

1. Shut Windows down fully; do not suspend it.
2. Return to Mac Codex with the before/after Windows free-space figures.
3. Mac Codex will verify that the VM is stopped and inspect the disk chain.
4. Mac Codex will make the appropriate safety copy before migration work.
5. Mac Codex will reclaim/compact unused VMDK space using supported VMware
   tooling.
6. Mac Codex will measure the VMware bundle again.
7. Only a migration copy will be converted and tested in UTM.

Never use the only working VMware VM for destructive conversion experiments.

## Windows cleanup status — 2026-07-28

Phase 1 inventory and the user-approved conservative cleanup were completed on
the existing VMware guest. The cleanup did not modify the VMX, virtual disks,
UEFI firmware, virtual TPM, VMware encryption metadata, partitions, Edge
profile, IE Mode configuration, certificates, ActiveX registration, or Waha
application data.

### Space result

- `C:` capacity: approximately 63.0 GiB
- Free before cleanup: approximately 13.2 GiB
- Free after cleanup: approximately 23.3 GiB
- Logical space recovered inside Windows: approximately 10.0 GiB

The OneDrive tree reports a much larger logical size, but almost all of it is
cloud-placeholder data. It was preserved and must not be counted as equivalent
physical space inside the VMDK.

### Removed items

- Microsoft 365
- Microsoft Copilot
- Google Chrome and its updater components
- GitHub Desktop (portable MinGit was preserved)
- User temporary files
- An old Windows kernel memory dump
- Chrome caches and GitHub Desktop remnants
- Windows Error Reporting archives
- Superseded Windows components through supported
  `DISM /Online /Cleanup-Image /StartComponentCleanup`

`ResetBase`, registry cleaners, debloat scripts, manual component-store
deletion, CompactOS, NTFS compression, and partition changes were not used.

### Deliberately preserved items

- Microsoft Edge, Edge WebView2, Edge Update, the Edge profile, and all IE Mode
  and Internet security-zone settings
- Internet Explorer compatibility, MSHTML/Trident, ActiveX, COM, and OLE
- ActiveX CLSID `{77709A87-71F9-41AE-904F-886976F99E3E}`
- `C:\Windows\Downloaded Program Files\WebSign_trial.dll`
- Waha Signed Forms and its cached application/session data
- `WahaOaSubmitAgent.exe`, `WindowsSignedCaptureAgent.exe`, and
  `IEDriverServer.exe` 4.14.0
- Codex, portable MinGit, the Git repository, Corretto/JVM tooling, and NuGet
  caches because Waha development and refactoring will continue
- .NET Framework 4.8 and all x86, x64, and ARM64 Visual C++ runtimes
- VMware Tools and VMware network/display/input drivers
- MeadCo ScriptX and security/biometric components because their relationship
  to the OA environment is uncertain
- OneDrive and all user data
- Defender, Windows servicing/update/recovery infrastructure, PowerShell,
  printing-to-PDF, file pickers, TLS, cryptography, certificates, and Windows
  on ARM x86/x64 emulation
- Hibernation, page file, System Restore, reserved storage, language packs, and
  recovery settings

### Post-cleanup verification completed

- The Waha Signed Forms desktop application launches successfully.
- Microsoft Edge and Edge WebView2 binaries remain installed.
- The ActiveX DLL remains present.
- The ActiveX CLSID remains registered under the 32-bit
  `WOW6432Node\CLSID` registry view with Apartment threading.
- The installed Waha capture agent, submit agent, and IEDriver remain present.
- The development repository is clean and synchronized with `origin/main`.

A Windows restart followed by one controlled Waha login/open/sign/submit test is
still recommended before treating the cleaned guest as the migration source.
Do not submit a real application solely for testing unless the user has an
appropriate draft and explicitly confirms the operation.

## Mac migration handoff

The preferred migration source is a copy of this cleaned, working Windows VM,
not a new Windows installation. It already contains the difficult-to-reproduce
IE Mode, ActiveX, COM, security-zone, Edge-profile, and Waha configuration.

Mac Codex should guide the user through the following sequence:

1. Complete the Windows restart and controlled Waha verification described
   above.
2. Shut Windows down fully. Do not suspend the guest and do not leave a saved
   VMware state.
3. Confirm on the Mac that VMware Fusion has released the VM and that there is
   no active snapshot chain or lock file indicating a running guest.
4. Preserve the original `.vmwarevm` bundle as the known-good working VM.
5. Create a separate full safety copy of the bundle before conversion work.
6. Create another separate migration copy. All disk conversion, virtual
   hardware changes, VMware Tools removal, and UTM experiments must be performed
   only on this migration copy.
7. Use supported VMware tooling to reclaim/compact unused blocks where
   compatible with this encrypted, split, growable VMDK. Never experiment on
   the only working copy.
8. Measure and record the bundle size after compaction.
9. Determine how the VMware virtual TPM and VM encryption affect disk export.
   Do not delete TPM or encryption metadata from the original or safety copy.
10. Convert only the migration disk to a format supported by UTM, preserving an
    untouched copy of the converted source disk before first boot.
11. Configure an ARM64 UTM guest with UEFI and storage/network devices that
    Windows can boot with. Avoid changing the storage controller until the
    required guest driver is known to be installed.
12. Expect Windows to detect different virtual hardware and potentially request
    activation again.
13. Install or change guest drivers only inside the migration copy.
14. Verify Windows boot, networking, Edge IE Mode, ActiveX, Waha login, PDF
    access, signature rendering, capture, and exactly one explicitly confirmed
    submission.

### iPhone/UTM performance warning

UTM SE on a normal iPhone does not provide hardware virtualization or JIT. A
Windows 11 ARM guest therefore runs through slower CPU emulation and may not be
practical even if it boots correctly. The existing cleaned VM should be tested
first because it preserves the validated environment. If performance is not
usable, the fallback is a new minimal legitimate Windows ARM installation in a
separate VM, followed by careful reproduction of every preserved Waha/Edge/
ActiveX dependency documented here. The working VMware VM must remain available
throughout that experiment.
