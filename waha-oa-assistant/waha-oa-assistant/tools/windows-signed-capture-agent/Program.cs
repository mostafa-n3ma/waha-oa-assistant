using System.Diagnostics;
using System.Drawing;
using System.Drawing.Imaging;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Text.Json;
using OpenQA.Selenium;
using OpenQA.Selenium.IE;
using PdfSharp.Drawing;
using PdfSharp.Pdf;

namespace WindowsSignedCaptureAgent;

internal static class Program
{
    private const string DefaultUrl = "https://oa.petroalwaha.com/general/approve_center/list/print.php?RUN_ID=205623&FLOW_ID=127&FLOW_VIEW=1,2,4,3,9,10&READ_CONTENT=&PRCS_ID=1&FLOW_PRCS=1&PRCS_KEY_ID=27290436&archive_time=&CHILD_RUN=0&is_doc_attachment=0";

    [STAThread]
    private static int Main(string[] args)
    {
        Native.SetProcessDpiAwarenessContext(new IntPtr(-4));
        var settings = Settings.Parse(args, DefaultUrl);
        if (settings.ShowHelp) { Settings.PrintHelp(); return 0; }

        try
        {
            ValidateReadOnlyUrl(settings.Url);
            // With --output-file, do not create the unused default directory next
            // to the installed engine (Program Files is read-only for normal users).
            Directory.CreateDirectory(CaptureOutput.ResolveDirectory(settings.OutputFile, settings.OutputDirectory));
            Console.WriteLine("READ-ONLY CAPTURE: this tool never clicks, submits, signs, or changes form data.");
            Console.WriteLine($"Application: {settings.Url}");

            using var service = CreateService(settings.DriverPath);
            var options = new InternetExplorerOptions
            {
                AttachToEdgeChrome = true,
                EdgeExecutablePath = ResolveEdgePath(),
                IgnoreZoomLevel = true,
                IntroduceInstabilityByIgnoringProtectedModeSettings = true,
                EnsureCleanSession = false,
                InitialBrowserUrl = settings.CookieFile is null ? settings.Url.ToString() : "https://oa.petroalwaha.com/"
            };
            using var driver = new InternetExplorerDriver(service, options, TimeSpan.FromMinutes(3));
            driver.Manage().Timeouts().PageLoad = TimeSpan.FromMinutes(3);
            driver.Manage().Window.Maximize();
            if (settings.CookieFile is not null) AddProtectedCookies(driver, settings.CookieFile);
            driver.Navigate().GoToUrl(settings.Url);

            WaitForManualLoginIfNeeded(driver, settings.Url);
            WaitForDocument(driver);
            WaitForSignatures(driver, settings.SignatureTimeout, GetQueryValue(settings.Url, "FLOW_ID"));

            Console.WriteLine("Bring the OA Edge window fully onscreen and keep it unobstructed.");
            if (!settings.Automatic)
            {
                Console.WriteLine("If the visible seals are still settling, wait; then press Enter to capture.");
                Console.ReadLine();
            }

            var window = Native.FindLargestEdgeWindow();
            if (window == IntPtr.Zero) throw new InvalidOperationException("Could not locate a visible Microsoft Edge window.");
            Native.SetForegroundWindow(window);
            Thread.Sleep(750);

            var runId = GetQueryValue(settings.Url, "RUN_ID") ?? "application";
            var output = settings.OutputFile ?? Path.Combine(settings.OutputDirectory, $"oa-{runId}-signed-{DateTime.Now:yyyyMMdd-HHmmss}.png");
            Directory.CreateDirectory(Path.GetDirectoryName(Path.GetFullPath(output))!);
            var capturePath = output.EndsWith(".pdf", StringComparison.OrdinalIgnoreCase)
                ? Path.Combine(Path.GetTempPath(), $"waha-capture-{Guid.NewGuid():N}.png") : output;
            CaptureFullDocument(driver, window, capturePath, settings.ScrollDelay);
            if (!capturePath.Equals(output, StringComparison.OrdinalIgnoreCase))
            {
                WritePdf(capturePath, output);
                File.Delete(capturePath);
            }
            Console.WriteLine($"Saved: {Path.GetFullPath(output)}");
            return 0;
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"Capture failed: {ex.Message}");
            return 1;
        }
    }

    private static void AddProtectedCookies(IWebDriver driver, string cookieFile)
    {
        var bytes = File.ReadAllBytes(cookieFile);
        byte[] json;
        try { JsonDocument.Parse(bytes).Dispose(); json = bytes; }
        catch (JsonException) { json = ProtectedData.Unprotect(bytes, null, DataProtectionScope.CurrentUser); }
        var cookies = JsonSerializer.Deserialize<Dictionary<string, string>>(json)
            ?? throw new InvalidOperationException("The protected cookie file is empty.");
        if (cookies.Count == 0) throw new InvalidOperationException("Sign in to OA again before capturing; the session has no cookies.");
        // IE mode reuses WinINet cookies. Remove old OA cookies, including cookies
        // with a different path, before importing the freshly authenticated session.
        driver.Manage().Cookies.DeleteAllCookies();
        foreach (var item in cookies)
            driver.Manage().Cookies.AddCookie(new OpenQA.Selenium.Cookie(item.Key, item.Value, "oa.petroalwaha.com", "/", null));
    }

    private static void WritePdf(string png, string output)
    {
        using var source = new Bitmap(png);
        using var document = new PdfDocument();
        const double pageWidth = 595.0, pageHeight = 842.0;
        var scale = pageWidth / source.Width;
        var sourcePagePixels = Math.Max(1, (int)Math.Floor(pageHeight / scale));
        for (var sourceY = 0; sourceY < source.Height; sourceY += sourcePagePixels)
        {
            var slice = Math.Min(sourcePagePixels, source.Height - sourceY);
            using var sliceBitmap = new Bitmap(source.Width, slice);
            using (var sliceGraphics = Graphics.FromImage(sliceBitmap))
                sliceGraphics.DrawImage(source, new Rectangle(0, 0, source.Width, slice), new Rectangle(0, sourceY, source.Width, slice), GraphicsUnit.Pixel);
            using var stream = new MemoryStream();
            sliceBitmap.Save(stream, ImageFormat.Png); stream.Position = 0;
            using var image = XImage.FromStream(stream);
            var page = document.AddPage(); page.Width = XUnit.FromPoint(pageWidth); page.Height = XUnit.FromPoint(pageHeight);
            using var graphics = XGraphics.FromPdfPage(page);
            graphics.DrawImage(image, 0, 0, pageWidth, slice * scale);
        }
        document.Save(output);
    }

    private static string? GetQueryValue(Uri uri, string name)
    {
        foreach (var pair in uri.Query.TrimStart('?').Split('&', StringSplitOptions.RemoveEmptyEntries))
        {
            var parts = pair.Split('=', 2);
            if (Uri.UnescapeDataString(parts[0]).Equals(name, StringComparison.OrdinalIgnoreCase))
                return parts.Length > 1 ? Uri.UnescapeDataString(parts[1]) : "";
        }
        return null;
    }

    private static InternetExplorerDriverService CreateService(string? configuredPath)
    {
        if (!string.IsNullOrWhiteSpace(configuredPath))
        {
            var full = Path.GetFullPath(configuredPath);
            if (!File.Exists(full)) throw new FileNotFoundException("IEDriverServer.exe was not found", full);
            return InternetExplorerDriverService.CreateDefaultService(Path.GetDirectoryName(full)!, Path.GetFileName(full));
        }
        return InternetExplorerDriverService.CreateDefaultService();
    }

    private static string ResolveEdgePath()
    {
        var paths = new[] {
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Microsoft", "Edge", "Application", "msedge.exe"),
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "Microsoft", "Edge", "Application", "msedge.exe")
        };
        return paths.FirstOrDefault(File.Exists) ?? throw new FileNotFoundException("Microsoft Edge was not found.");
    }

    private static void ValidateReadOnlyUrl(Uri url)
    {
        if (url.Scheme != Uri.UriSchemeHttps || !url.Host.Equals("oa.petroalwaha.com", StringComparison.OrdinalIgnoreCase) ||
            !url.AbsolutePath.Equals("/general/approve_center/list/print.php", StringComparison.OrdinalIgnoreCase))
            throw new ArgumentException("Only the OA read-only /list/print.php endpoint is permitted.");
    }

    private static void WaitForManualLoginIfNeeded(IWebDriver driver, Uri target)
    {
        if (!IsAuthenticatedPrintPage(driver))
        {
            Console.WriteLine("Complete OA login/CAPTCHA manually in Edge. Capture will resume automatically (within 3 minutes).");
            // OA can return its "user not login" error at the print URL without
            // redirecting. Open the login entry point instead of leaving that error onscreen.
            driver.Navigate().GoToUrl(new Uri(target, "/"));
            // The desktop coordinator has no interactive console. Do not wait for
            // stdin, and do not repeatedly replay an expired session over the login.
            var until = DateTime.UtcNow.AddMinutes(3);
            while (DateTime.UtcNow < until)
            {
                Thread.Sleep(1000);
                var uri = new Uri(driver.Url);
                if (!uri.Host.Equals(target.Host, StringComparison.OrdinalIgnoreCase)) continue;
                var html = driver.PageSource;
                if (CaptureAuthentication.IsLoginPage(html)) continue;
                if (uri.AbsolutePath.StartsWith("/general/", StringComparison.OrdinalIgnoreCase) &&
                    !uri.AbsolutePath.Contains("login", StringComparison.OrdinalIgnoreCase))
                {
                    driver.Navigate().GoToUrl(target);
                    if (IsAuthenticatedPrintPage(driver)) return;
                }
            }
            throw new InvalidOperationException("OA did not accept the session. Sign in with your current password and CAPTCHA in the Edge IE-mode window, then retry capture.");
        }
    }

    private static bool IsAuthenticatedPrintPage(IWebDriver driver) =>
        CaptureAuthentication.IsAuthenticatedPrintPage(driver.Url, driver.PageSource);

    private static void WaitForDocument(IWebDriver driver)
    {
        var js = (IJavaScriptExecutor)driver;
        var until = DateTime.UtcNow.AddMinutes(3);
        while (DateTime.UtcNow < until)
        {
            if (Equals(js.ExecuteScript("return document.readyState"), "complete")) { Thread.Sleep(1500); return; }
            Thread.Sleep(500);
        }
        throw new TimeoutException("OA document did not finish loading.");
    }

    private static void WaitForSignatures(IWebDriver driver, TimeSpan timeout, string? flowId)
    {
        var js = (IJavaScriptExecutor)driver;
        var until = DateTime.UtcNow + timeout;
        var documentOnlyReadyAt = DateTime.UtcNow.AddSeconds(10);
        DateTime? activeXReadySince = null;
        Console.WriteLine("Waiting for DWebSignSeal and stored signature fields...");
        while (DateTime.UtcNow < until)
        {
            var state = js.ExecuteScript(@"
                var populated = 0;
                var inputs = document.getElementsByTagName('input');
                for (var i = 0; i < inputs.length; i++) {
                    var name = inputs[i].name || inputs[i].id || '';
                    if (name.indexOf('DATA_') === 0 && inputs[i].value && inputs[i].value.length > 20) populated++;
                }
                var all = document.getElementsByTagName('*');
                var positions = 0;
                for (var j = 0; j < all.length; j++) {
                    if (all[j].id && all[j].id.indexOf('SIGN_POS_DATA_') === 0) positions++;
                }
                return { activeX: document.getElementById('DWebSignSeal') !== null, populated: populated, positions: positions }; ")
                as Dictionary<string, object> ?? throw new InvalidOperationException("Unexpected signature-state response from Edge.");
            var activeX = (bool)state["activeX"];
            var populated = Convert.ToInt64(state["populated"]);
            var positions = Convert.ToInt64(state["positions"]);
            if (DateTime.UtcNow >= documentOnlyReadyAt &&
                CaptureReadiness.CanCaptureDocumentOnly(flowId, activeX, populated, positions))
            {
                Console.WriteLine("Swap form settled without signature controls; preparing document capture.");
                return;
            }
            if (activeX && populated > 0)
            {
                Console.WriteLine($"ActiveX object present; {state["populated"]} signature payload(s) and {state["positions"]} position(s) detected.");
                Thread.Sleep(2500);
                return;
            }
            if (activeX && positions > 0)
            {
                activeXReadySince ??= DateTime.UtcNow;
                if (DateTime.UtcNow - activeXReadySince >= TimeSpan.FromSeconds(10))
                {
                    Console.WriteLine($"ActiveX object and {positions} signature position(s) remained stable for 10 seconds.");
                    Thread.Sleep(2500);
                    return;
                }
            }
            else activeXReadySince = null;
            Thread.Sleep(1000);
        }
        throw new TimeoutException("DWebSignSeal/signature payloads were not detected before the timeout.");
    }

    private static void CaptureFullDocument(IWebDriver driver, IntPtr hwnd, string output, TimeSpan delay)
    {
        var js = (IJavaScriptExecutor)driver;
        var metrics = ReadMetrics(js);
        var rect = Native.GetRect(hwnd);
        var scaleX = rect.Width / metrics.OuterWidth;
        var scaleY = rect.Height / metrics.OuterHeight;
        var viewportLeft = rect.Left + (int)Math.Round((metrics.OuterWidth - metrics.InnerWidth) / 2 * scaleX);
        var viewportTop = rect.Top + (int)Math.Round((metrics.OuterHeight - metrics.InnerHeight) * scaleY);
        var viewportWidth = Math.Min((int)Math.Round(metrics.InnerWidth * scaleX), rect.Right - viewportLeft);
        var viewportHeight = Math.Min((int)Math.Round(metrics.InnerHeight * scaleY), rect.Bottom - viewportTop);
        if (viewportWidth < 100 || viewportHeight < 100) throw new InvalidOperationException("Calculated Edge content viewport is invalid.");

        var totalPixelHeight = (int)Math.Ceiling(metrics.DocumentHeight * scaleY);
        using var stitched = new Bitmap(viewportWidth, totalPixelHeight, PixelFormat.Format32bppArgb);
        using var canvas = Graphics.FromImage(stitched);
        canvas.Clear(Color.White);

        for (double y = 0; y < metrics.DocumentHeight; y += metrics.InnerHeight)
        {
            js.ExecuteScript("window.scrollTo(0, arguments[0]);", y);
            Thread.Sleep(delay);
            var actualY = Convert.ToDouble(js.ExecuteScript("return window.pageYOffset || document.documentElement.scrollTop || 0;"));
            using var shot = Native.CaptureScreen(viewportLeft, viewportTop, viewportWidth, viewportHeight);
            var destY = (int)Math.Round(actualY * scaleY);
            var remaining = totalPixelHeight - destY;
            if (remaining <= 0) break;
            var copyHeight = Math.Min(viewportHeight, remaining);
            canvas.DrawImage(shot, new Rectangle(0, destY, viewportWidth, copyHeight), new Rectangle(0, 0, viewportWidth, copyHeight), GraphicsUnit.Pixel);
            if (actualY + metrics.InnerHeight >= metrics.DocumentHeight - 1) break;
        }
        stitched.Save(output, ImageFormat.Png);
        js.ExecuteScript("window.scrollTo(0, 0);");
    }

    private static Metrics ReadMetrics(IJavaScriptExecutor js)
    {
        var values = js.ExecuteScript(@"return {
            iw: window.innerWidth, ih: window.innerHeight, ow: window.outerWidth, oh: window.outerHeight,
            dh: Math.max(document.body.scrollHeight,document.documentElement.scrollHeight,document.body.offsetHeight,document.documentElement.offsetHeight)
        };") as Dictionary<string, object> ?? throw new InvalidOperationException("Unexpected viewport response from Edge.");
        return new(Convert.ToDouble(values["iw"]), Convert.ToDouble(values["ih"]), Convert.ToDouble(values["ow"]), Convert.ToDouble(values["oh"]), Convert.ToDouble(values["dh"]));
    }

    private sealed record Metrics(double InnerWidth, double InnerHeight, double OuterWidth, double OuterHeight, double DocumentHeight);
}

internal sealed record Settings(Uri Url, string OutputDirectory, string? OutputFile, string? DriverPath, string? CookieFile, TimeSpan SignatureTimeout, TimeSpan ScrollDelay, bool Automatic, bool ShowHelp)
{
    public static Settings Parse(string[] args, string defaultUrl)
    {
        string? url = null, output = null, outputFile = null, driver = null, cookieFile = null; var help = false; var automatic = false; var timeout = 90; var delay = 1200;
        for (var i = 0; i < args.Length; i++)
        {
            string Next() => ++i < args.Length ? args[i] : throw new ArgumentException($"Missing value after {args[i - 1]}");
            switch (args[i]) { case "--url": url = Next(); break; case "--output": output = Next(); break; case "--output-file": outputFile = Next(); break; case "--driver": driver = Next(); break; case "--cookie-file": cookieFile = Next(); break; case "--auto": automatic = true; break; case "--signature-timeout": timeout = int.Parse(Next()); break; case "--scroll-delay": delay = int.Parse(Next()); break; case "-h": case "--help": help = true; break; default: throw new ArgumentException($"Unknown option: {args[i]}"); }
        }
        return new(new Uri(url ?? defaultUrl), output ?? CaptureOutput.DefaultDirectory, outputFile, driver, cookieFile, TimeSpan.FromSeconds(timeout), TimeSpan.FromMilliseconds(delay), automatic, help);
    }
    public static void PrintHelp() => Console.WriteLine("windows-signed-capture-agent [--driver PATH] [--output DIR|--output-file PNG] [--url READ_ONLY_PRINT_URL] [--cookie-file DPAPI_FILE] [--auto] [--signature-timeout SECONDS] [--scroll-delay MS]");
}

internal static class Native
{
    [StructLayout(LayoutKind.Sequential)] internal struct RECT { public int Left, Top, Right, Bottom; public int Width => Right - Left; public int Height => Bottom - Top; }
    internal delegate bool EnumWindowsProc(IntPtr hwnd, IntPtr lParam);
    [DllImport("user32.dll")] internal static extern bool SetProcessDpiAwarenessContext(IntPtr value);
    [DllImport("user32.dll")] private static extern bool EnumWindows(EnumWindowsProc callback, IntPtr lParam);
    [DllImport("user32.dll")] private static extern bool IsWindowVisible(IntPtr hwnd);
    [DllImport("user32.dll")] private static extern bool GetWindowRect(IntPtr hwnd, out RECT rect);
    [DllImport("user32.dll")] private static extern uint GetWindowThreadProcessId(IntPtr hwnd, out uint processId);
    [DllImport("user32.dll")] internal static extern bool SetForegroundWindow(IntPtr hwnd);

    internal static RECT GetRect(IntPtr hwnd) { if (!GetWindowRect(hwnd, out var rect)) throw new InvalidOperationException("GetWindowRect failed."); return rect; }
    internal static IntPtr FindLargestEdgeWindow()
    {
        var best = IntPtr.Zero; long bestArea = 0;
        EnumWindows((hwnd, _) => {
            if (!IsWindowVisible(hwnd) || !GetWindowRect(hwnd, out var r)) return true;
            GetWindowThreadProcessId(hwnd, out var pid);
            try { if (!Process.GetProcessById((int)pid).ProcessName.Equals("msedge", StringComparison.OrdinalIgnoreCase)) return true; } catch { return true; }
            var area = (long)r.Width * r.Height; if (area > bestArea) { bestArea = area; best = hwnd; }
            return true;
        }, IntPtr.Zero);
        return best;
    }
    internal static Bitmap CaptureScreen(int x, int y, int width, int height)
    {
        var bitmap = new Bitmap(width, height, PixelFormat.Format32bppArgb);
        using var graphics = Graphics.FromImage(bitmap);
        graphics.CopyFromScreen(x, y, 0, 0, new Size(width, height), CopyPixelOperation.SourceCopy);
        return bitmap;
    }
}
