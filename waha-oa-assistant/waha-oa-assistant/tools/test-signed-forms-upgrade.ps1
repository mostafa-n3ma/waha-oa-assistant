param(
    [Parameter(Mandatory)][string]$PreviousMsi,
    [Parameter(Mandatory)][string]$NewMsi,
    [Parameter(Mandatory)][string]$Version
)
$ErrorActionPreference = 'Stop'
if ($env:GITHUB_ACTIONS -ne 'true') { throw 'Run this installation test only on a disposable GitHub Actions runner.' }
$PreviousMsi = (Resolve-Path $PreviousMsi).Path
$NewMsi = (Resolve-Path $NewMsi).Path

function Read-MsiProperty([string]$Path, [string]$Name) {
    $installer = New-Object -ComObject WindowsInstaller.Installer
    $db = $installer.OpenDatabase($Path, 0)
    $view = $db.OpenView("SELECT ``Value`` FROM ``Property`` WHERE ``Property``='$Name'")
    $null = $view.Execute()
    $record = $view.Fetch()
    if (-not $record) { throw "Missing MSI property $Name" }
    [string]$value = $record.StringData(1)
    $null = $view.Close()
    return $value
}

function Install-Msi([string]$Path, [string]$Label) {
    $log = Join-Path $env:RUNNER_TEMP "signed-forms-$Label.log"
    $process = Start-Process msiexec.exe -ArgumentList "/i `"$Path`" /qn /norestart /L*v `"$log`"" -Wait -PassThru
    if ($process.ExitCode -notin @(0, 3010)) {
        Get-Content $log -Tail 80
        throw "$Label installation failed: $($process.ExitCode)"
    }
}

$previousUpgradeCode = Read-MsiProperty $PreviousMsi 'UpgradeCode'
$newUpgradeCode = Read-MsiProperty $NewMsi 'UpgradeCode'
if ($previousUpgradeCode -ne $newUpgradeCode) { throw "UpgradeCode changed: $previousUpgradeCode -> $newUpgradeCode" }
if ((Read-MsiProperty $NewMsi 'ProductVersion') -ne $Version) { throw 'Unexpected MSI version.' }

Install-Msi $PreviousMsi 'previous'
Install-Msi $NewMsi 'upgrade'

$entries = @(Get-ItemProperty 'HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*',
    'HKLM:\Software\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall\*' -ErrorAction SilentlyContinue |
    Where-Object { $_.DisplayName -eq 'WahaSignedForms' })
if ($entries.Count -ne 1 -or $entries[0].DisplayVersion -ne $Version) {
    throw 'Upgrade did not replace the old version with exactly one current installation.'
}

$app = Join-Path $env:ProgramFiles 'WahaSignedForms'
$exe = Join-Path $app 'WahaSignedForms.exe'
if (-not (Test-Path $exe)) { throw 'Installed launcher is missing.' }
$config = Get-Content (Join-Path $app 'app\WahaSignedForms.cfg') -Raw
if (-not $config.Contains("-Dwaha.app.version=$Version")) { throw 'Installed launcher has the old version configuration.' }
$start = Join-Path $env:ProgramData 'Microsoft\Windows\Start Menu\Programs\WAHA\WahaSignedForms.lnk'
$desktop = Join-Path ([Environment]::GetFolderPath('CommonDesktopDirectory')) 'WahaSignedForms.lnk'
$shell = New-Object -ComObject WScript.Shell
foreach ($link in @($start, $desktop)) {
    if (-not (Test-Path $link)) { throw "Missing installed shortcut: $link" }
    if ($shell.CreateShortcut($link).TargetPath -ne $exe) { throw "Shortcut points to the wrong executable: $link" }
}
Write-Host "Verified upgrade from 1.1.2 to $Version, one installation, current launcher config, Start menu and desktop shortcuts."
