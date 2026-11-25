# Windows Signed Capture Agent

Read-only .NET 8 proof of concept for opening a completed Waha OA application in Microsoft Edge IE Mode through Selenium IEDriver and capturing the real, onscreen Windows pixels after `DWebSignSeal` signatures render.

The program only accepts HTTPS URLs whose host is `oa.petroalwaha.com` and whose path is `/general/approve_center/list/print.php`. It performs no clicks, form writes, signing, submission, deletion, or workflow navigation.

## Prerequisites

- Interactive, unlocked Windows desktop with the existing working Edge IE Mode/Waha ActiveX configuration.
- .NET 8 SDK (x86-capable).
- 32-bit Selenium `IEDriverServer.exe` 4.x. The NuGet package restores a driver beside the build output; alternatively put a compatible driver on `PATH` or pass `--driver C:\path\IEDriverServer.exe`.
- Edge and IEDriver zoom/protected-mode settings compatible with the existing IE Mode installation.

## Build and run

```powershell
dotnet restore
dotnet build -c Release
dotnet run -c Release -- --driver C:\WebDriver\IEDriverServer.exe --output .\captures
```

Authentication regression checks (also run by the Windows installer build):

```powershell
dotnet run --project ../windows-signed-capture-agent-tests/WindowsSignedCaptureAgent.Tests.csproj -c Release
```

The supplied completed application (`RUN_ID=205623`) is the default URL. If OA rejects the imported session or redirects to login, complete login with the current password and CAPTCHA manually in Edge within three minutes. Capture resumes automatically; no console input is required for login. Once signatures are visibly rendered, leave Edge unobstructed and press Enter (unless `--auto` was supplied). The tool scrolls the document, captures each visible content viewport using Windows screen pixels, and stitches the captures into one PNG.

Signed Forms exports the live OA cookie jar after validating its session. The agent removes existing OA cookies before importing that session, so IE-mode cookies from an earlier login do not override it. It does not read or submit a saved password. Rebuild and distribute both Signed Forms and its bundled capture engine for these changes to take effect.

Capture output defaults to `%LOCALAPPDATA%\WahaSignedForms\captures`. When Signed Forms supplies `--output-file`, only that file's parent directory is created. The engine never needs to write into its installation folder under Program Files.

Options:

```text
--url URL                    Another OA read-only list/print.php URL
--output DIR                 PNG output directory
--driver PATH                Explicit IEDriverServer.exe path
--signature-timeout SECONDS  ActiveX/signature-data wait (default 90)
--scroll-delay MS            Settle time after each scroll (default 1200)
```

Because capture uses the interactive desktop, keep Edge in front, fully onscreen, and unobstructed until completion. Do not resize it during capture.

Signed Forms also supports individual and batch capture of swap applications (flow 178), using the same read-only print endpoint and screenshot-to-PDF export. Swap forms with no signature controls or data can be captured after a ten-second settling period; forms with signature indicators retain the normal rendering wait. Export names preserve the separate work and rest periods.
