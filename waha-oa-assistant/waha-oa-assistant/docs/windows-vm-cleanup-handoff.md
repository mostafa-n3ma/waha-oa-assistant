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
