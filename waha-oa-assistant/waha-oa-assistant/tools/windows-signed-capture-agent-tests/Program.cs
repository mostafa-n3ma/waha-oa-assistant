using WindowsSignedCaptureAgent;

const string print = "https://oa.petroalwaha.com/general/approve_center/list/print.php?RUN_ID=123";
var cases = new (string Url, string Html, bool Expected)[]
{
    (print, "<html>Completed form with signatures</html>", true),
    (print, "<title>USER NOT LOGIN</title>", false),
    (print, "<form action='/logincheck.php'>", false),
    (print, "<img src='/inc/authimg_waha.php'>", false),
    (print, "<input name=\"VERIFICATION\">", false),
    (print, "<input name='VERIFICATION'>", false),
    ("https://oa.petroalwaha.com/", "Login", false),
    ("https://oa.petroalwaha.com/general/index.php", "Home", false),
    ("https://example.com/general/approve_center/list/print.php", "Form", false),
    ("http://oa.petroalwaha.com/general/approve_center/list/print.php", "Form", false),
    ("not a URL", "Form", false),
};
foreach (var (url, html, expected) in cases)
    if (CaptureAuthentication.IsAuthenticatedPrintPage(url, html) != expected)
        throw new Exception($"Authentication regression: {url}, {html}");
Console.WriteLine($"Passed {cases.Length} capture authentication checks.");
