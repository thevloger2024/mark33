using System.Globalization;
using System.Text.RegularExpressions;

namespace Mark33.Windows.App.Services;

internal static partial class PhoneDeviceStatusParser
{
    private static readonly Regex StorageRowPattern = new(
        @"^\s*(\S+)\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)%\s+(\S+)\s*$",
        RegexOptions.CultureInvariant | RegexOptions.Compiled);

    public static PhoneBatterySnapshot? ParseBattery(string output)
    {
        ArgumentNullException.ThrowIfNull(output);

        var fields = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
        foreach (var rawLine in output.Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries))
        {
            var separator = rawLine.IndexOf(':');
            if (separator <= 0 || separator == rawLine.Length - 1)
            {
                continue;
            }

            var key = rawLine[..separator].Trim();
            var value = rawLine[(separator + 1)..].Trim();
            if (key.Length > 0 && value.Length > 0
                && !PhoneDeviceStatusParsePolicy.TryAddConsistentField(fields, key, value))
            {
                // A duplicate field with a different value makes the battery snapshot ambiguous.
                return null;
            }
        }

        if (!TryGetInt(fields, "level", out var level)
            || level is < 0 or > 100)
        {
            return null;
        }

        var status = TryGetInt(fields, "status", out var statusCode)
            ? statusCode switch
            {
                1 => "Unknown",
                2 => "Charging",
                3 => "Discharging",
                4 => "Not charging",
                5 => "Full",
                _ => "Unknown"
            }
            : "Unknown";

        var chargerParts = new List<string>();
        if (TryGetBool(fields, "USB powered", out var usbPowered) && usbPowered)
        {
            chargerParts.Add("USB");
        }

        if (TryGetBool(fields, "AC powered", out var acPowered) && acPowered)
        {
            chargerParts.Add("AC");
        }

        if (TryGetBool(fields, "Wireless powered", out var wirelessPowered) && wirelessPowered)
        {
            chargerParts.Add("Wireless");
        }

        decimal? temperature = TryGetInt(fields, "temperature", out var rawTemperature)
            && rawTemperature is >= 0 and <= 1000
                ? decimal.Round(rawTemperature / 10m, 1, MidpointRounding.AwayFromZero)
                : null;

        int? voltage = TryGetInt(fields, "voltage", out var rawVoltage)
            && rawVoltage is > 0 and <= 100_000
                ? rawVoltage
                : null;

        var technology = fields.TryGetValue("technology", out var rawTechnology)
            && rawTechnology.Length <= 40
                ? rawTechnology
                : null;

        return new PhoneBatterySnapshot(
            level,
            status,
            chargerParts.Count == 0 ? "Not reported" : string.Join(" + ", chargerParts),
            temperature,
            voltage,
            technology);
    }

    public static PhoneStorageSnapshot? ParseStorage(string output)
    {
        ArgumentNullException.ThrowIfNull(output);

        var rows = new List<PhoneStorageSnapshot>();
        var seenMountPoints = new HashSet<string>(StringComparer.Ordinal);
        foreach (var rawLine in output.Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries))
        {
            var match = StorageRowPattern.Match(rawLine);
            if (!match.Success)
            {
                continue;
            }

            if (!long.TryParse(match.Groups[2].Value, NumberStyles.None, CultureInfo.InvariantCulture, out var totalKiB)
                || !long.TryParse(match.Groups[3].Value, NumberStyles.None, CultureInfo.InvariantCulture, out var usedKiB)
                || !long.TryParse(match.Groups[4].Value, NumberStyles.None, CultureInfo.InvariantCulture, out var freeKiB)
                || !int.TryParse(match.Groups[5].Value, NumberStyles.None, CultureInfo.InvariantCulture, out var usedPercent)
                || totalKiB <= 0
                || usedKiB < 0
                || freeKiB < 0
                || usedKiB > totalKiB
                || freeKiB > totalKiB
                || usedPercent is < 0 or > 100)
            {
                continue;
            }

            try
            {
                var totalBytes = checked(totalKiB * 1024);
                var usedBytes = checked(usedKiB * 1024);
                var freeBytes = checked(freeKiB * 1024);
                var mountPoint = match.Groups[6].Value;
                if (!PhoneDeviceStatusParsePolicy.TryAddUniqueMountPoint(seenMountPoints, mountPoint))
                {
                    // Duplicate mount entries cannot safely be resolved by input order or size.
                    return null;
                }

                rows.Add(new PhoneStorageSnapshot(
                    totalBytes,
                    usedBytes,
                    freeBytes,
                    usedPercent,
                    mountPoint));
            }
            catch (OverflowException)
            {
                // Ignore malformed or physically impossible filesystem rows.
            }
        }

        return rows
            .OrderByDescending(row => IsPrimarySharedStorage(row.MountPoint))
            .ThenByDescending(row => row.TotalBytes)
            .FirstOrDefault();
    }

    private static bool IsPrimarySharedStorage(string mountPoint) =>
        mountPoint.Equals("/storage/emulated", StringComparison.Ordinal)
        || mountPoint.Equals("/storage/emulated/0", StringComparison.Ordinal)
        || mountPoint.Equals("/sdcard", StringComparison.Ordinal);

    private static bool TryGetInt(
        IReadOnlyDictionary<string, string> fields,
        string key,
        out int value)
    {
        value = 0;
        return fields.TryGetValue(key, out var raw)
            && int.TryParse(raw, NumberStyles.Integer, CultureInfo.InvariantCulture, out value);
    }

    private static bool TryGetBool(
        IReadOnlyDictionary<string, string> fields,
        string key,
        out bool value)
    {
        value = false;
        return fields.TryGetValue(key, out var raw)
            && bool.TryParse(raw, out value);
    }
}
