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

var tempOutput = Path.Combine(Path.GetTempPath(), "waha-output-check", "form.pdf");
var unusedDirectory = Path.Combine(AppContext.BaseDirectory, "captures");
if (CaptureOutput.ResolveDirectory(tempOutput, unusedDirectory) != Path.GetDirectoryName(tempOutput))
    throw new Exception("Explicit output file must override the unused installation directory.");
var explicitDirectory = Path.Combine(Path.GetTempPath(), "waha-explicit-output");
if (CaptureOutput.ResolveDirectory(null, explicitDirectory) != explicitDirectory)
    throw new Exception("Explicit output directory was ignored.");
var expectedDefault = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "WahaSignedForms", "captures");
if (CaptureOutput.DefaultDirectory != expectedDefault)
    throw new Exception("Default output must use the current user's writable app-data folder.");
Console.WriteLine("Passed 3 capture output-directory checks.");

if (!CaptureReadiness.CanCaptureDocumentOnly("178", false, 0, 0))
    throw new Exception("Plain swap print forms must allow document capture.");
foreach (var flow in new string?[] { "114", "127", null })
    if (CaptureReadiness.CanCaptureDocumentOnly(flow, false, 0, 0))
        throw new Exception("Document-only swap handling must not bypass other forms' signature checks.");
if (CaptureReadiness.CanCaptureDocumentOnly("178", true, 0, 0) ||
    CaptureReadiness.CanCaptureDocumentOnly("178", false, 1, 0) ||
    CaptureReadiness.CanCaptureDocumentOnly("178", false, 0, 1))
    throw new Exception("Swap forms with signature controls or data must wait for signature rendering.");
Console.WriteLine("Passed swap capture readiness checks.");
