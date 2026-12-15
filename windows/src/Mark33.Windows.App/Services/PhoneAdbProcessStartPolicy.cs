using System.Diagnostics;
using System.IO;
using System.Text;
using System.Text.RegularExpressions;

namespace Mark33.Windows.App.Services;

internal static class PhoneAdbProcessStartPolicy
{
    private static readonly Regex DeviceSerialPattern = new(
        "^[A-Za-z0-9._:-]{1,128}$",
        RegexOptions.CultureInvariant | RegexOptions.Compiled);

    public static ProcessStartInfo CreateStartInfo(
        string adbPath,
        string workingDirectory,
        string? serial,
        IReadOnlyList<string> arguments)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(adbPath);
        ArgumentException.ThrowIfNullOrWhiteSpace(workingDirectory);
        ArgumentNullException.ThrowIfNull(arguments);

        if (!Path.IsPathFullyQualified(adbPath)
            || !Path.IsPathFullyQualified(workingDirectory))
        {
            throw new ArgumentException(
                "ADB executable and working directory must be fully qualified paths.");
        }

        if (!PhoneAdbCommandPolicy.IsAllowed(arguments))
        {
            throw new ArgumentException(
                "The requested ADB operation is not in the fixed command allowlist.",
                nameof(arguments));
        }

        var isDiscovery = arguments.SequenceEqual(
            ["devices", "-l"], StringComparer.Ordinal);

        if (serial is null && !isDiscovery)
        {
            throw new ArgumentException(
                "Only fixed device discovery may start ADB without a selected serial.",
                nameof(serial));
        }

        if (serial is not null
            && (!DeviceSerialPattern.IsMatch(serial) || isDiscovery))
        {
            throw new ArgumentException(
                "The selected ADB device identifier is invalid for this operation.",
                nameof(serial));
        }

        var startInfo = new ProcessStartInfo
        {
            FileName = adbPath,
            WorkingDirectory = workingDirectory,
            UseShellExecute = false,
            CreateNoWindow = true,
            RedirectStandardOutput = true,
            RedirectStandardError = true,
            StandardOutputEncoding = new UTF8Encoding(encoderShouldEmitUTF8Identifier: false),
            StandardErrorEncoding = new UTF8Encoding(encoderShouldEmitUTF8Identifier: false)
        };

        if (serial is not null)
        {
            startInfo.ArgumentList.Add("-s");
            startInfo.ArgumentList.Add(serial);
        }

        foreach (var argument in arguments)
        {
            startInfo.ArgumentList.Add(argument);
        }

        return startInfo;
    }
}
