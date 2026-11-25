param(
    [string]$Version = "1.0.1",
    [string]$OutputDirectory = "",
    [string]$BuildRoot = ""
)

$ErrorActionPreference = "Stop"
if ($env:OS -ne "Windows_NT") { throw "Build this installer on Windows." }
if ($Version -notmatch '^\d{1,3}\.\d{1,3}\.\d{1,5}$') {
    throw "Version must use MSI format: major.minor.build."
}
$versionParts = $Version.Split('.') | ForEach-Object { [int]$_ }
if ($versionParts[0] -gt 255 -or $versionParts[1] -gt 255 -or $versionParts[2] -gt 65535) {
    throw "MSI version exceeds 255.255.65535."
}

$repository = $PSScriptRoot
$dotnetCommand = Get-Command dotnet -ErrorAction SilentlyContinue
$dotnet = if ($dotnetCommand) { $dotnetCommand.Source } else {
    Join-Path $env:LOCALAPPDATA "Microsoft\dotnet\dotnet.exe"
}
$javaHome = $env:JAVA_HOME
if (-not $javaHome) { $javaHome = Join-Path $env:LOCALAPPDATA "AmazonCorretto\jdk21.0.11_10" }
$packageResources = Join-Path $repository "tools\windows-signed-capture-agent\package-resources\windows\capture-engine"
$externalBuildRoot = if ($BuildRoot) { $BuildRoot } else { Join-Path $env:LOCALAPPDATA "WahaOaBuild" }
if (-not $OutputDirectory) { $OutputDirectory = Join-Path $repository "dist\windows" }
$OutputDirectory = [IO.Path]::GetFullPath($OutputDirectory)

if (-not (Test-Path -LiteralPath $dotnet)) {
    throw ".NET 8 SDK was not found at $dotnet"
}
if (-not (Test-Path -LiteralPath (Join-Path $javaHome "bin\jpackage.exe"))) {
    throw "Set JAVA_HOME to a Windows x64 JDK 21 installation containing jpackage.exe."
}
$javaSettings = (& (Join-Path $javaHome "bin\java.exe") -XshowSettings:properties -version 2>&1) | Out-String
if ($LASTEXITCODE -ne 0 -or $javaSettings -notmatch 'os.arch\s*=\s*amd64') {
    throw "This installer requires an x64 JDK, including when building on Windows ARM."
}

New-Item -ItemType Directory -Force -Path $packageResources, $OutputDirectory | Out-Null
& $dotnet run --project `
    (Join-Path $repository "tools\windows-signed-capture-agent-tests\WindowsSignedCaptureAgent.Tests.csproj") `
    -c Release
if ($LASTEXITCODE -ne 0) { throw "Capture authentication regression checks failed." }

& $dotnet publish `
    (Join-Path $repository "tools\windows-signed-capture-agent\WindowsSignedCaptureAgent.csproj") `
    -c Release `
    -r win-x86 `
    --self-contained true `
    -o $packageResources
if ($LASTEXITCODE -ne 0) { throw "Capture engine publish failed." }

& $dotnet publish `
    (Join-Path $repository "tools\windows-submit-agent\WahaOaSubmitAgent.csproj") `
    -c Release `
    -r win-x86 `
    --self-contained true `
    -o $packageResources
if ($LASTEXITCODE -ne 0) { throw "Submit engine publish failed." }

$ieDriver = Join-Path $repository `
    "tools\windows-signed-capture-agent\bin\Release\net8.0-windows\win-x86\IEDriverServer.exe"
if (-not (Test-Path -LiteralPath $ieDriver)) {
    throw "IEDriverServer.exe was not produced at $ieDriver"
}
Copy-Item -LiteralPath $ieDriver -Destination $packageResources -Force
foreach ($binary in @("WindowsSignedCaptureAgent.exe", "WahaOaSubmitAgent.exe", "IEDriverServer.exe")) {
    if (-not (Test-Path -LiteralPath (Join-Path $packageResources $binary))) {
        throw "Required release component is missing: $binary"
    }
}

$env:JAVA_HOME = $javaHome
$env:PATH = "$javaHome\bin;$env:PATH"
$env:WAHA_BUILD_ROOT = $externalBuildRoot
Push-Location $repository
try {
    & .\gradlew.bat :shared:jvmTest :signedFormsDesktopApp:packageMsi :desktopApp:packageMsi `
        "-PsignedFormsVersion=$Version" "-PoaDesktopVersion=$Version" --no-daemon --stacktrace
    if ($LASTEXITCODE -ne 0) { throw "Tests or Windows MSI packaging failed." }
} finally { Pop-Location }

$msi = Get-ChildItem `
    (Join-Path $externalBuildRoot "signedFormsDesktopApp\compose\binaries\main\msi") `
    -Filter "*$Version*.msi" | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $msi) { throw "The MSI package was not produced." }

$destination = Join-Path $OutputDirectory "WahaSignedForms-$Version-windows-x64.msi"
Copy-Item -LiteralPath $msi.FullName -Destination $destination -Force
$checksum = (Get-FileHash -LiteralPath $destination -Algorithm SHA256).Hash.ToLowerInvariant()
"$checksum  $([IO.Path]::GetFileName($destination))" |
    Set-Content -LiteralPath "$destination.sha256" -Encoding ascii
Write-Host "MSI ready: $destination"
Write-Host "SHA-256: $checksum"

$oaMsi = Get-ChildItem (Join-Path $externalBuildRoot "desktopApp\compose\binaries\main\msi") `
    -Filter "*$Version*.msi" | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $oaMsi) { throw "The OA Assistant MSI package was not produced." }
$oaDestination = Join-Path $OutputDirectory "WahaOAAssistant-$Version-windows-x64.msi"
Copy-Item -LiteralPath $oaMsi.FullName -Destination $oaDestination -Force
$oaChecksum = (Get-FileHash -LiteralPath $oaDestination -Algorithm SHA256).Hash.ToLowerInvariant()
"$oaChecksum  $([IO.Path]::GetFileName($oaDestination))" |
    Set-Content -LiteralPath "$oaDestination.sha256" -Encoding ascii
Write-Host "OA Assistant MSI ready: $oaDestination"
