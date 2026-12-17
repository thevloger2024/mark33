namespace Mark33.Windows.App.Services;

internal static class WindowsTelemetryPolicy
{
    internal static double? CalculateBytesPerSecond(
        long? startBytes,
        long? endBytes,
        TimeSpan elapsed)
    {
        if (startBytes is null
            || endBytes is null
            || startBytes < 0
            || endBytes < startBytes
            || elapsed <= TimeSpan.Zero)
        {
            return null;
        }

        var rate = (endBytes.Value - startBytes.Value) / elapsed.TotalSeconds;
        return double.IsFinite(rate) && rate >= 0 ? rate : null;
    }

    internal static int? ToBatteryPercent(float batteryLifePercent)
    {
        if (!float.IsFinite(batteryLifePercent)
            || batteryLifePercent < 0
            || batteryLifePercent > 1)
        {
            return null;
        }

        return (int)Math.Round(
            batteryLifePercent * 100,
            MidpointRounding.AwayFromZero);
    }

    internal static bool IsValidStorageSnapshot(long totalBytes, long freeBytes) =>
        totalBytes >= 0
        && freeBytes >= 0
        && freeBytes <= totalBytes;

    internal static string GetNetworkType(System.Net.NetworkInformation.NetworkInterfaceType type) =>
        type switch
        {
            System.Net.NetworkInformation.NetworkInterfaceType.Wireless80211 => "Wi-Fi",
            System.Net.NetworkInformation.NetworkInterfaceType.Ethernet
                or System.Net.NetworkInformation.NetworkInterfaceType.GigabitEthernet => "Ethernet",
            System.Net.NetworkInformation.NetworkInterfaceType.Loopback => "Loopback",
            System.Net.NetworkInformation.NetworkInterfaceType.Tunnel => "Tunnel",
            System.Net.NetworkInformation.NetworkInterfaceType.Unknown => "Unknown",
            _ => "Other"
        };
}
