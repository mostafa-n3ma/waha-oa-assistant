using System.Security.Cryptography;
using System.Text.Json;
using OpenQA.Selenium;
using OpenQA.Selenium.IE;

namespace WahaOaSubmitAgent;

internal static class Program
{
    private static readonly Uri CookieBootstrapUrl = new("https://oa.petroalwaha.com/favicon.ico");

    [STAThread]
    private static int Main(string[] args)
    {
        try
        {
            var job = Job.Parse(args);
            Console.WriteLine($"Preparing OA TODO application {job.RunId} in Edge IE Mode…");
            using var service = CreateService(job.DriverPath);
            var options = new InternetExplorerOptions
            {
                AttachToEdgeChrome = true,
                EdgeExecutablePath = ResolveEdgePath(),
                IgnoreZoomLevel = true,
                IntroduceInstabilityByIgnoringProtectedModeSettings = true,
                EnsureCleanSession = false,
                InitialBrowserUrl = CookieBootstrapUrl.AbsoluteUri,
            };
            using var driver = new InternetExplorerDriver(service, options, TimeSpan.FromMinutes(3));
            driver.Manage().Timeouts().PageLoad = TimeSpan.FromMinutes(3);
            driver.Manage().Window.Maximize();
            AddProtectedCookies(driver, job.CookieFile);
            driver.Navigate().GoToUrl(job.WorkflowPageUrl);
            WaitForDocument(driver);
            RejectLoginPage(driver);
            RejectReadOnlyPage(driver);
            SwitchToWorkFormFrame(driver, TimeSpan.FromMinutes(2));
            WaitForMatchingApplication(driver, job);
            WaitForActiveX(driver);
            driver.SwitchTo().DefaultContent();
            Console.WriteLine("ActiveX is ready and the OA form identifiers match. Applying signature…");

            var submit = FindSingleVisible(driver, By.CssSelector("#onekey_next"));
            if (submit is null)
                throw new InvalidOperationException("OA did not expose the confirmed workflow Submit control #onekey_next.");
            submit.Click();
            AcceptAlertIfPresent(driver);

            Console.WriteLine("Signed form saved. Waiting for the OA workflow-turn confirmation…");
            WaitForSubmissionResult(driver, job.RunId, TimeSpan.FromMinutes(2));
            Console.WriteLine($"Submitted: OA application {job.RunId}");
            return 0;
        }
        catch (Exception error)
        {
            Console.Error.WriteLine($"Submission stopped: {error.Message}");
            return 1;
        }
    }

    private static void SwitchToWorkFormFrame(IWebDriver driver, TimeSpan timeout)
    {
        var until = DateTime.UtcNow + timeout;
        while (DateTime.UtcNow < until)
        {
            driver.SwitchTo().DefaultContent();
            var workForm = driver.FindElements(By.CssSelector("iframe,frame")).FirstOrDefault(frame =>
                string.Equals(frame.GetAttribute("id"), "work_form_data", StringComparison.OrdinalIgnoreCase) ||
                string.Equals(frame.GetAttribute("name"), "work_form_data", StringComparison.OrdinalIgnoreCase) ||
                (frame.GetAttribute("src") ?? "").Contains("work_handle.php", StringComparison.OrdinalIgnoreCase));
            if (workForm is not null)
            {
                driver.SwitchTo().Frame(workForm);
                WaitForDocument(driver, TimeSpan.FromSeconds(30));
                return;
            }
            Thread.Sleep(500);
        }
        throw new TimeoutException("OA workflow page did not expose its work_form_data iframe.");
    }

    private static void WaitForMatchingApplication(IWebDriver driver, Job job)
    {
        var until = DateTime.UtcNow.AddMinutes(2);
        while (DateTime.UtcNow < until)
        {
            var values = ReadIdentifiers(driver);
            if (values is not null)
            {
                if (values[0] != job.RunId || values[1] != job.FlowId || values[2] != job.ProcessKeyId)
                    throw new InvalidOperationException("The opened OA form identifiers do not match the selected TODO application.");
                return;
            }
            Thread.Sleep(500);
        }
        throw new TimeoutException("The selected editable OA form did not load.");
    }

    private static string[]? ReadIdentifiers(IWebDriver driver)
    {
        try
        {
            var result = ((IJavaScriptExecutor)driver).ExecuteScript(@"
                function value(name) {
                    var nodes = document.getElementsByName(name);
                    return nodes.length ? String(nodes[0].value || '') : '';
                }
                var run = value('RUN_ID'), flow = value('FLOW_ID'), key = value('PRCS_KEY_ID');
                return run && flow && key ? [run, flow, key] : null;
            ") as IReadOnlyCollection<object>;
            return result?.Select(value => value?.ToString() ?? "").ToArray();
        }
        catch (WebDriverException) { return null; }
    }

    private static void WaitForActiveX(IWebDriver driver)
    {
        var until = DateTime.UtcNow.AddMinutes(3);
        while (DateTime.UtcNow < until)
        {
            try
            {
                var ready = ((IJavaScriptExecutor)driver).ExecuteScript(@"
                    try {
                        var seal = document.getElementById('DWebSignSeal');
                        return !!window.ActiveXObject && !!seal;
                    } catch (e) { return false; }
                ");
                if (ready is true) { Thread.Sleep(1500); return; }
            }
            catch (WebDriverException) { }
            Thread.Sleep(500);
        }
        throw new TimeoutException("DWebSignSeal ActiveX was not ready before the timeout.");
    }

    private static void WaitForSubmissionResult(IWebDriver driver, string runId, TimeSpan timeout)
    {
        var until = DateTime.UtcNow + timeout;
        while (DateTime.UtcNow < until)
        {
            AcceptAlertIfPresent(driver);
            try
            {
                var text = driver.FindElement(By.TagName("body")).Text;
                if (text.Contains("success", StringComparison.OrdinalIgnoreCase) ||
                    text.Contains("submitted", StringComparison.OrdinalIgnoreCase) ||
                    text.Contains("successfully", StringComparison.OrdinalIgnoreCase)) return;
                if (!driver.PageSource.Contains(runId, StringComparison.Ordinal)) return;
                var submitStillAvailable = driver.FindElements(By.CssSelector("#onekey_next"))
                    .Any(element => element.Displayed && element.Enabled);
                if (!submitStillAvailable) return;
            }
            catch (NoSuchWindowException) { return; }
            catch (WebDriverException) { }
            Thread.Sleep(750);
        }
        throw new TimeoutException("OA did not provide a verifiable submission result. Check the visible Edge window before retrying.");
    }

    private static IWebElement? FindSingleVisible(IWebDriver driver, By by)
    {
        var matches = driver.FindElements(by).Where(element => element.Displayed && element.Enabled).ToList();
        if (matches.Count > 1) throw new InvalidOperationException("OA exposed multiple matching Submit controls; refusing to guess.");
        return matches.SingleOrDefault();
    }

    private static void WaitForDocument(IWebDriver driver, TimeSpan? timeout = null)
    {
        var until = DateTime.UtcNow + (timeout ?? TimeSpan.FromMinutes(3));
        while (DateTime.UtcNow < until)
        {
            try
            {
                if (Equals(((IJavaScriptExecutor)driver).ExecuteScript("return document.readyState"), "complete")) return;
            }
            catch (WebDriverException) { }
            Thread.Sleep(300);
        }
        throw new TimeoutException("The OA page did not finish loading.");
    }

    private static void RejectLoginPage(IWebDriver driver)
    {
        if (driver.Url.Contains("login", StringComparison.OrdinalIgnoreCase) ||
            driver.PageSource.Contains("name=\"VERIFICATION\"", StringComparison.OrdinalIgnoreCase))
            throw new InvalidOperationException("The OA cookie session expired. Sign in again in the desktop app.");
    }

    private static void RejectReadOnlyPage(IWebDriver driver)
    {
        var path = new Uri(driver.Url).AbsolutePath;
        if (path.EndsWith("/print.php", StringComparison.OrdinalIgnoreCase))
            throw new InvalidOperationException(
                "OA opened the read-only print form instead of the editable TODO workflow. Nothing was clicked.");
    }

    private static void AcceptAlertIfPresent(IWebDriver driver)
    {
        try { driver.SwitchTo().Alert().Accept(); }
        catch (NoAlertPresentException) { }
    }

    private static void AddProtectedCookies(IWebDriver driver, string cookieFile)
    {
        var bytes = File.ReadAllBytes(cookieFile);
        byte[] json;
        try { JsonDocument.Parse(bytes).Dispose(); json = bytes; }
        catch (JsonException) { json = ProtectedData.Unprotect(bytes, null, DataProtectionScope.CurrentUser); }
        var cookies = JsonSerializer.Deserialize<Dictionary<string, string>>(json)
            ?? throw new InvalidOperationException("The cookie file is empty.");
        foreach (var item in cookies)
            driver.Manage().Cookies.AddCookie(new Cookie(item.Key, item.Value, "oa.petroalwaha.com", "/", null));
    }

    private static InternetExplorerDriverService CreateService(string driverPath)
    {
        var full = Path.GetFullPath(driverPath);
        if (!File.Exists(full)) throw new FileNotFoundException("IEDriverServer.exe was not found", full);
        return InternetExplorerDriverService.CreateDefaultService(Path.GetDirectoryName(full)!, Path.GetFileName(full));
    }

    private static string ResolveEdgePath()
    {
        var paths = new[] {
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Microsoft", "Edge", "Application", "msedge.exe"),
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "Microsoft", "Edge", "Application", "msedge.exe"),
        };
        return paths.FirstOrDefault(File.Exists) ?? throw new FileNotFoundException("Microsoft Edge was not found.");
    }

    private sealed record Job(
        string DriverPath,
        string CookieFile,
        string RunId,
        string ProcessKeyId,
        string FlowId,
        string ProcessId,
        string FlowProcess)
    {
        public string WorkflowPageUrl =>
            "https://oa.petroalwaha.com/general/approve_center/list/input_form/" +
            $"?MENU_FLAG=&RUN_ID={RunId}&FLOW_ID={FlowId}&PRCS_ID={ProcessId}" +
            $"&FLOW_PRCS={FlowProcess}&AUTO_NEW=2&PRCS_KEY_ID=&AUTOMATIC_FLAG=1" +
            "&from=affairs&AUTO_NEW=1&from=affairs";

        public static Job Parse(string[] args)
        {
            var values = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
            for (var index = 0; index < args.Length; index += 2)
            {
                if (index + 1 >= args.Length || !args[index].StartsWith("--"))
                    throw new ArgumentException("Invalid submit-agent arguments.");
                values[args[index]] = args[index + 1];
            }
            string Required(string name) => values.TryGetValue(name, out var value) && !string.IsNullOrWhiteSpace(value)
                ? value : throw new ArgumentException($"Missing {name}.");
            var runId = Required("--run-id");
            if (Required("--confirmed-run-id") != runId)
                throw new InvalidOperationException("The explicit submission confirmation does not match RUN_ID.");
            if (new[] { runId, Required("--process-key-id"), Required("--flow-id"), Required("--process-id"), Required("--flow-process") }
                .Any(value => !value.All(char.IsDigit)))
                throw new ArgumentException("OA application identifiers must contain digits only.");
            return new Job(
                Required("--driver"),
                Required("--cookie-file"),
                runId,
                Required("--process-key-id"),
                Required("--flow-id"),
                Required("--process-id"),
                Required("--flow-process"));
        }
    }
}
