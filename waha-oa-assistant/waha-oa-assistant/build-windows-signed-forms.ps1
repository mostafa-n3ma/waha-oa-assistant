$ErrorActionPreference = "Stop"

$repository = $PSScriptRoot
$dotnet = Join-Path $env:LOCALAPPDATA "Microsoft\dotnet\dotnet.exe"
$javaHome = Join-Path $env:LOCALAPPDATA "AmazonCorretto\jdk21.0.11_10"
$packageResources = Join-Path $repository "tools\windows-signed-capture-agent\package-resources\windows\capture-engine"
$externalBuildRoot = Join-Path $env:LOCALAPPDATA "WahaOaBuild"

if (-not (Test-Path -LiteralPath $dotnet)) {
    throw ".NET 8 SDK was not found at $dotnet"
}
if (-not (Test-Path -LiteralPath $javaHome)) {
    throw "JDK 21 was not found at $javaHome"
}

New-Item -ItemType Directory -Force -Path $packageResources | Out-Null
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

$env:JAVA_HOME = $javaHome
$env:PATH = "$javaHome\bin;$env:PATH"
$env:WAHA_BUILD_ROOT = $externalBuildRoot
& (Join-Path $repository "gradlew.bat") :signedFormsDesktopApp:packageMsi
if ($LASTEXITCODE -ne 0) { throw "Windows MSI packaging failed." }

$msi = Get-ChildItem `
    (Join-Path $externalBuildRoot "signedFormsDesktopApp\compose\binaries\main\msi") `
    -Filter *.msi | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $msi) { throw "The MSI package was not produced." }

Write-Host "MSI ready: $($msi.FullName)"
