namespace WindowsSignedCaptureAgent;

internal static class CaptureReadiness
{
    // Swap forms can be ordinary print documents. If a signature is present,
    // retain the existing signature-rendering wait used by the other forms.
    public static bool CanCaptureDocumentOnly(string? flowId, bool activeX, long populated, long positions) =>
        flowId == "178" && !activeX && populated == 0 && positions == 0;
}
