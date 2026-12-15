using System.IO;
using System.Text.RegularExpressions;

namespace Mark33.Windows.App.Services;

internal static class PhoneAdbDeviceListParser
{
    public const int MaximumOutputCharacters = 64 * 1024;
    private const int MaximumLineCharacters = 2048;

    private static readonly Regex DeviceSerialPattern = new(
        "^[A-Za-z0-9._:-]{1,128}$",
        RegexOptions.CultureInvariant | RegexOptions.Compiled);

    public static IReadOnlyList<AndroidDeviceInfo> Parse(string output)
    {
        ArgumentNullException.ThrowIfNull(output);
        if (output.Length > MaximumOutputCharacters)
        {
            throw new InvalidDataException("ADB device-list output exceeded its configured limit.");
        }

        var devices = new List<AndroidDeviceInfo>();
        var seen = new HashSet<string>(StringComparer.Ordinal);
        var ambiguous = new HashSet<string>(StringComparer.Ordinal);

        foreach (var rawLine in output.Split(
                     new[] { '\r', '\n' },
                     StringSplitOptions.RemoveEmptyEntries))
        {
            if (rawLine.Length > MaximumLineCharacters)
            {
                continue;
            }

            var line = rawLine.Trim();
            if (line.Length == 0
                || line.StartsWith("List of devices attached", StringComparison.OrdinalIgnoreCase)
                || line.StartsWith("*", StringComparison.Ordinal))
            {
                continue;
            }

            var parts = line.Split((char[]?)null, StringSplitOptions.RemoveEmptyEntries);
            if (parts.Length < 2
                || !DeviceSerialPattern.IsMatch(parts[0])
                || parts.Any(part => part.Any(char.IsControl)))
            {
                continue;
            }

            var serial = parts[0];
            if (ambiguous.Contains(serial))
            {
                continue;
            }

            if (!seen.Add(serial))
            {
                // A duplicate serial is ambiguous regardless of whether its rows agree.
                // Never let the first row win if another row reports a different state.
                devices.RemoveAll(device =>
                    string.Equals(device.Serial, serial, StringComparison.Ordinal));
                ambiguous.Add(serial);
                continue;
            }

            var state = parts[1];
            var detailsStart = 2;
            if (string.Equals(state, "no", StringComparison.OrdinalIgnoreCase)
                && parts.Length > 2
                && string.Equals(parts[2], "permissions", StringComparison.OrdinalIgnoreCase))
            {
                state = "no permissions";
                detailsStart = 3;
            }

            if (state.Length > 32)
            {
                continue;
            }

            var details = detailsStart < parts.Length
                ? string.Join(' ', parts.Skip(detailsStart))
                : string.Empty;
            devices.Add(new AndroidDeviceInfo(serial, state, details));
        }

        return devices;
    }
}
