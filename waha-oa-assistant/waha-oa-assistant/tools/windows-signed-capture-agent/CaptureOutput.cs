namespace WindowsSignedCaptureAgent;

internal static class CaptureOutput
{
    public static string DefaultDirectory => Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
        "WahaSignedForms", "captures");

    public static string ResolveDirectory(string? outputFile, string outputDirectory) =>
        outputFile is null ? Path.GetFullPath(outputDirectory) :
            Path.GetDirectoryName(Path.GetFullPath(outputFile))!;
}
