namespace Mark33.Windows.App.Services;

internal static class PhoneDeviceStatusParsePolicy
{
    public static bool TryAddConsistentField(
        IDictionary<string, string> fields,
        string key,
        string value)
    {
        ArgumentNullException.ThrowIfNull(fields);
        ArgumentException.ThrowIfNullOrWhiteSpace(key);
        ArgumentNullException.ThrowIfNull(value);

        if (fields.TryGetValue(key, out var existing))
        {
            return string.Equals(existing, value, StringComparison.Ordinal);
        }

        fields.Add(key, value);
        return true;
    }

    public static bool TryAddUniqueMountPoint(
        ISet<string> seenMountPoints,
        string mountPoint)
    {
        ArgumentNullException.ThrowIfNull(seenMountPoints);
        ArgumentException.ThrowIfNullOrWhiteSpace(mountPoint);
        return seenMountPoints.Add(mountPoint);
    }
}
