using System.Globalization;

namespace Mark33.Windows.App.Services;

internal static class PhoneDeviceIdentityParser
{
    public static PhoneDeviceIdentitySnapshot? Parse(
        IReadOnlyDictionary<string, string> properties)
    {
        ArgumentNullException.ThrowIfNull(properties);

        var manufacturer = Clean(properties, "manufacturer", maximumLength: 60);
        var model = Clean(properties, "model", maximumLength: 80);
        var androidVersion = Clean(properties, "androidVersion", maximumLength: 32);

        if (manufacturer is null || model is null || androidVersion is null)
        {
            return null;
        }

        var apiLevel = Clean(properties, "apiLevel", maximumLength: 3);
        if (apiLevel is null
            || !int.TryParse(apiLevel, NumberStyles.None, CultureInfo.InvariantCulture, out var apiNumber)
            || apiNumber is < 1 or > 100)
        {
            apiLevel = "Not reported";
        }

        var securityPatch = Clean(properties, "securityPatch", maximumLength: 10);
        if (securityPatch is null
            || !DateOnly.TryParseExact(
                securityPatch,
                "yyyy-MM-dd",
                CultureInfo.InvariantCulture,
                DateTimeStyles.None,
                out _))
        {
            securityPatch = "Not reported";
        }

        return new PhoneDeviceIdentitySnapshot(
            manufacturer,
            model,
            androidVersion,
            apiLevel,
            securityPatch);
    }

    private static string? Clean(
        IReadOnlyDictionary<string, string> properties,
        string key,
        int maximumLength)
    {
        if (!properties.TryGetValue(key, out var value) || string.IsNullOrWhiteSpace(value))
        {
            return null;
        }

        var cleaned = new string(value
            .Where(character => !char.IsControl(character))
            .ToArray())
            .Trim();

        if (cleaned.Length == 0 || cleaned.Length > maximumLength)
        {
            return null;
        }

        return cleaned;
    }
}
