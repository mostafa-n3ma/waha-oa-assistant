namespace WindowsSignedCaptureAgent;

internal static class CaptureAuthentication
{
    public static bool IsAuthenticatedPrintPage(string url, string html) =>
        Uri.TryCreate(url, UriKind.Absolute, out var uri) &&
        uri.Scheme == Uri.UriSchemeHttps &&
        uri.Host.Equals("oa.petroalwaha.com", StringComparison.OrdinalIgnoreCase) &&
        uri.AbsolutePath.Equals("/general/approve_center/list/print.php", StringComparison.OrdinalIgnoreCase) &&
        !IsLoginPage(html);

    public static bool IsLoginPage(string html) =>
        html.Contains("user not login", StringComparison.OrdinalIgnoreCase) ||
        html.Contains("logincheck.php", StringComparison.OrdinalIgnoreCase) ||
        html.Contains("authimg_waha.php", StringComparison.OrdinalIgnoreCase) ||
        html.Contains("name=\"VERIFICATION\"", StringComparison.OrdinalIgnoreCase) ||
        html.Contains("name='VERIFICATION'", StringComparison.OrdinalIgnoreCase);
}
