using System.Diagnostics;
using System.Text.RegularExpressions;

namespace Mark33.Windows.App.Services;

internal static class PhoneScrcpyProcessPolicy
{
    internal const string WindowTitle = "MARK 33 · Android screen";

    private static readonly Regex DeviceSerialPattern = new(
        "^[A-Za-z0-9._:-]{1,128}$",
        RegexOptions.CultureInvariant | RegexOptions.Compiled);

    public static ProcessStartInfo CreateStartInfo(
        string executablePath,
        string workingDirectory,
        string serial)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(executablePath);
        ArgumentException.ThrowIfNullOrWhiteSpace(workingDirectory);

        if (!DeviceSerialPattern.IsMatch(serial))
        {
            throw new ArgumentException(
                "The selected device identifier is invalid.",
                nameof(serial));
        }

        var startInfo = new ProcessStartInfo
        {
            FileName = executablePath,
            WorkingDirectory = workingDirectory,
            UseShellExecute = false,
            CreateNoWindow = true
        };

        startInfo.ArgumentList.Add("-s");
        startInfo.ArgumentList.Add(serial);
        startInfo.ArgumentList.Add("--no-audio");
        startInfo.ArgumentList.Add("--window-title");
        startInfo.ArgumentList.Add(WindowTitle);
        return startInfo;
    }
}
