using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Net.NetworkInformation;
using System.Windows.Forms;

namespace Mark33.Windows.App.Services;

/// <summary>
/// Collects local Windows telemetry only when the user presses Refresh.
/// It does not query SSID/BSSID, IP addresses, location, device identifiers or
/// browsing activity, and it does not run a background polling loop.
/// </summary>
internal sealed class WindowsTelemetryService
{
    private sealed record NetworkCounterSample(
        string InterfaceId,
        NetworkInterfaceType InterfaceType,
        long BytesReceived,
        long BytesSent);

    internal async Task<WindowsTelemetrySnapshot> RefreshAsync(
        CancellationToken cancellationToken = default)
    {
        cancellationToken.ThrowIfCancellationRequested();

        var startSample = CaptureBestNetworkSample();
        var startedAt = Stopwatch.GetTimestamp();

        // A single bounded sample interval gives an approximate current rate.
        // This is user-initiated work, not a continuous background timer.
        await Task.Delay(TimeSpan.FromSeconds(1), cancellationToken).ConfigureAwait(false);

        var elapsed = Stopwatch.GetElapsedTime(startedAt);
        var endSample = startSample is null
            ? null
            : CaptureNetworkSample(startSample.InterfaceId);

        var powerStatus = SystemInformation.PowerStatus;
        var batteryPercent = WindowsTelemetryPolicy.ToBatteryPercent(
            powerStatus.BatteryLifePercent);

        var (driveName, totalBytes, freeBytes) = CaptureSystemDrive();
        var sameNetwork = startSample is not null
            && endSample is not null
            && string.Equals(
                startSample.InterfaceId,
                endSample.InterfaceId,
                StringComparison.Ordinal);

        return new WindowsTelemetrySnapshot(
            CapturedAtUtc: DateTimeOffset.UtcNow,
            PowerLineStatus: powerStatus.PowerLineStatus.ToString(),
            BatteryChargeStatus: powerStatus.BatteryChargeStatus.ToString(),
            BatteryPercent: batteryPercent,
            SystemDrive: driveName,
            SystemDriveTotalBytes: totalBytes,
            SystemDriveFreeBytes: freeBytes,
            NetworkStatus: sameNetwork ? "Connected" : startSample is null ? "Disconnected or unavailable" : "Connection changed during sample",
            NetworkType: startSample is null
                ? "Unavailable"
                : WindowsTelemetryPolicy.GetNetworkType(startSample.InterfaceType),
            DownloadBytesPerSecond: sameNetwork
                ? WindowsTelemetryPolicy.CalculateBytesPerSecond(
                    startSample!.BytesReceived,
                    endSample!.BytesReceived,
                    elapsed)
                : null,
            UploadBytesPerSecond: sameNetwork
                ? WindowsTelemetryPolicy.CalculateBytesPerSecond(
                    startSample!.BytesSent,
                    endSample!.BytesSent,
                    elapsed)
                : null,
            WifiSignalStatus: "Unsupported by the current Windows telemetry adapter",
            DisplayBrightnessStatus: "Unsupported by the current Windows telemetry adapter");
    }

    private static NetworkCounterSample? CaptureBestNetworkSample()
    {
        try
        {
            var interfaces = NetworkInterface.GetAllNetworkInterfaces()
                .Where(item =>
                    item.OperationalStatus == OperationalStatus.Up
                    && item.NetworkInterfaceType is not NetworkInterfaceType.Loopback
                        and not NetworkInterfaceType.Tunnel
                        and not NetworkInterfaceType.Unknown)
                .OrderBy(item => item.NetworkInterfaceType == NetworkInterfaceType.Wireless80211 ? 0 : 1);

            foreach (var networkInterface in interfaces)
            {
                var sample = CaptureNetworkSample(networkInterface.Id);
                if (sample is not null)
                {
                    return sample;
                }
            }
        }
        catch (NetworkInformationException)
        {
            // Network telemetry is optional; report it unavailable rather than failing the card.
        }

        return null;
    }

    private static NetworkCounterSample? CaptureNetworkSample(string interfaceId)
    {
        try
        {
            var networkInterface = NetworkInterface.GetAllNetworkInterfaces()
                .FirstOrDefault(item =>
                    string.Equals(item.Id, interfaceId, StringComparison.Ordinal)
                    && item.OperationalStatus == OperationalStatus.Up);

            if (networkInterface is null)
            {
                return null;
            }

            var statistics = networkInterface.GetIPStatistics();
            if (statistics.BytesReceived < 0 || statistics.BytesSent < 0)
            {
                return null;
            }

            return new NetworkCounterSample(
                networkInterface.Id,
                networkInterface.NetworkInterfaceType,
                statistics.BytesReceived,
                statistics.BytesSent);
        }
        catch (NetworkInformationException)
        {
            return null;
        }
        catch (InvalidOperationException)
        {
            return null;
        }
    }

    private static (string DriveName, long? TotalBytes, long? FreeBytes) CaptureSystemDrive()
    {
        try
        {
            var systemRoot = Path.GetPathRoot(Environment.SystemDirectory);
            if (string.IsNullOrWhiteSpace(systemRoot))
            {
                return ("Unavailable", null, null);
            }

            var drive = new DriveInfo(systemRoot);
            if (!drive.IsReady)
            {
                return (systemRoot, null, null);
            }

            var totalBytes = drive.TotalSize;
            var freeBytes = drive.AvailableFreeSpace;
            return WindowsTelemetryPolicy.IsValidStorageSnapshot(totalBytes, freeBytes)
                ? (drive.Name, totalBytes, freeBytes)
                : (drive.Name, null, null);
        }
        catch (Exception exception) when (
            exception is IOException
                or UnauthorizedAccessException
                or System.Security.SecurityException)
        {
            return ("Unavailable", null, null);
        }
    }
}
