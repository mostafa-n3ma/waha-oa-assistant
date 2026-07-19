using System.Security.Cryptography;
using System.Text.Json;
using System.Text.RegularExpressions;
using OpenQA.Selenium;
using OpenQA.Selenium.IE;

namespace WahaOaSubmitAgent;

internal static class Program
{
    private static readonly Uri TodoUrl = new("https://oa.petroalwaha.com/general/approve_center/list/todo.php");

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
                InitialBrowserUrl = "https://oa.petroalwaha.com/",
            };
            using var driver = new InternetExplorerDriver(service, options, TimeSpan.FromMinutes(3));
            driver.Manage().Timeouts().PageLoad = TimeSpan.FromMinutes(3);
            driver.Manage().Window.Maximize();
            AddProtectedCookies(driver, job.CookieFile);
            driver.Navigate().GoToUrl(TodoUrl);
            WaitForDocument(driver);
            RejectLoginPage(driver);

            Console.WriteLine("Waiting for the matching OA TODO row…");
            var todoControl = WaitForMatchingTodoControl(driver, job, TimeSpan.FromMinutes(2));
            var handlesBefore = driver.WindowHandles.ToHashSet();
            todoControl.Click();
            SwitchToWorkWindow(driver, handlesBefore);
            WaitForDocument(driver);
            RejectLoginPage(driver);
            RejectReadOnlyPage(driver);
            WaitForMatchingApplication(driver, job);
            WaitForActiveX(driver);
            Console.WriteLine("ActiveX is ready and the OA form identifiers match. Applying signature…");

            var submit = FindSingleVisible(driver, By.XPath(
                "//*[@onclick and contains(translate(@onclick,'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'LV_SUBMIT')]"));
            if (submit is null)
            {
                submit = FindSingleVisible(driver, By.XPath(
                    "//input[(@type='button' or @type='submit') and " +
                    "contains(translate(@value,'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'SUBMIT')] | " +
                    "//button[contains(translate(normalize-space(.),'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'SUBMIT')]"));
            }
            if (submit is null) throw new InvalidOperationException("OA did not expose one unambiguous form Submit control.");
            submit.Click();
            AcceptAlertIfPresent(driver);

            Console.WriteLine("Signed form saved. Waiting for the OA workflow-turn confirmation…");
            var turnSubmit = WaitForTurnSubmit(driver, TimeSpan.FromMinutes(2));
            turnSubmit.Click();
            AcceptAlertIfPresent(driver);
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

    private static IWebElement WaitForMatchingTodoControl(IWebDriver driver, Job job, TimeSpan timeout)
    {
        var until = DateTime.UtcNow + timeout;
        while (DateTime.UtcNow < until)
        {
            try
            {
                var matches = driver.FindElements(By.XPath(
                        "//*[@onclick and contains(translate(@onclick,'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'VIEW_WORK')]") )
                    .Where(element => element.Displayed && element.Enabled)
                    .Where(element => TodoHandlerMatches(element.GetAttribute("onclick"), job))
                    .ToList();
                if (matches.Count > 1)
                    throw new InvalidOperationException("OA exposed multiple TODO controls for the selected application; refusing to guess.");
                if (matches.Count == 1) return matches[0];
            }
            catch (StaleElementReferenceException) { }
            Thread.Sleep(500);
        }
        throw new TimeoutException(
            "The selected application was not found in the signed-in account's live OA TODO list. Refresh the app and verify the account owner.");
    }

    private static bool TodoHandlerMatches(string? handler, Job job)
    {
        if (string.IsNullOrWhiteSpace(handler)) return false;
        var match = Regex.Match(
            handler,
            @"view_work\([^,]*,\s*['""]?(\d+)['""]?,\s*['""]?(\d*)['""]?,\s*['""]?(\d+)['""]?,\s*['""]?(\d+)['""]?,\s*['""]?(\d+)['""]?",
            RegexOptions.IgnoreCase);
        return match.Success &&
               match.Groups[1].Value == job.RunId &&
               match.Groups[2].Value == job.ProcessKeyId &&
               match.Groups[3].Value == job.FlowId &&
               match.Groups[4].Value == job.ProcessId &&
               match.Groups[5].Value == job.FlowProcess;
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

    private static IWebElement WaitForTurnSubmit(IWebDriver driver, TimeSpan timeout)
    {
        var until = DateTime.UtcNow + timeout;
        while (DateTime.UtcNow < until)
        {
            AcceptAlertIfPresent(driver);
            foreach (var handle in driver.WindowHandles.Reverse())
            {
                try
                {
                    driver.SwitchTo().Window(handle);
                    WaitForDocument(driver, TimeSpan.FromSeconds(10));
                    var button = FindSingleVisible(driver, By.XPath(
                        "//form[contains(translate(@action,'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'turn_submit.php')]" +
                        "//*[self::input or self::button][@type='submit' or contains(translate(@value,'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'SUBMIT')]"));
                    if (button is not null) return button;
                }
                catch (WebDriverException) { }
            }
            Thread.Sleep(500);
        }
        throw new TimeoutException("OA did not expose one unambiguous workflow-turn Submit control. Nothing further was clicked.");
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

    private static void SwitchToWorkWindow(IWebDriver driver, HashSet<string> handlesBefore)
    {
        var until = DateTime.UtcNow.AddSeconds(20);
        while (DateTime.UtcNow < until)
        {
            var created = driver.WindowHandles.FirstOrDefault(handle => !handlesBefore.Contains(handle));
            if (created is not null) { driver.SwitchTo().Window(created); return; }
            if (!new Uri(driver.Url).AbsolutePath.EndsWith("todo.php", StringComparison.OrdinalIgnoreCase)) return;
            Thread.Sleep(250);
        }
        throw new TimeoutException("OA view_work did not open the editable application window.");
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
