using Mark33.Windows.App.Services;
using Xunit;

namespace Mark33.Windows.Tests;

public sealed class WindowsTelemetryTests
{
    public void NetworkRate_CalculatesReceiveAndSendBytesPerSecond()
    {
        var elapsed = TimeSpan.FromSeconds(2);

        Assert.Equal(512, WindowsTelemetryPolicy.CalculateBytesPerSecond(100, 1124, elapsed));
        Assert.Equal(256, WindowsTelemetryPolicy.CalculateBytesPerSecond(500, 1012, elapsed));
    }

    public void NetworkRate_RejectsMissingNegativeAndDecreasingCounters()
    {
        Assert.Null(WindowsTelemetryPolicy.CalculateBytesPerSecond(null, 10, TimeSpan.FromSeconds(1)));
        Assert.Null(WindowsTelemetryPolicy.CalculateBytesPerSecond(-1, 10, TimeSpan.FromSeconds(1)));
        Assert.Null(WindowsTelemetryPolicy.CalculateBytesPerSecond(10, 9, TimeSpan.FromSeconds(1)));
        Assert.Null(WindowsTelemetryPolicy.CalculateBytesPerSecond(10, 20, TimeSpan.Zero));
    }

    public void BatteryPercent_MapsValidFractionAndRejectsUnavailableSentinels()
    {
        Assert.Equal(75, WindowsTelemetryPolicy.ToBatteryPercent(0.75f));
        Assert.Equal(0, WindowsTelemetryPolicy.ToBatteryPercent(0f));
        Assert.Equal(100, WindowsTelemetryPolicy.ToBatteryPercent(1f));
        Assert.Null(WindowsTelemetryPolicy.ToBatteryPercent(255f));
        Assert.Null(WindowsTelemetryPolicy.ToBatteryPercent(float.NaN));
        Assert.Null(WindowsTelemetryPolicy.ToBatteryPercent(float.PositiveInfinity));
    }

    public void StorageSnapshot_RequiresNonNegativeCapacityAndFreeBytesWithinTotal()
    {
        Assert.True(WindowsTelemetryPolicy.IsValidStorageSnapshot(1000, 400));
        Assert.True(WindowsTelemetryPolicy.IsValidStorageSnapshot(0, 0));
        Assert.False(WindowsTelemetryPolicy.IsValidStorageSnapshot(-1, 0));
        Assert.False(WindowsTelemetryPolicy.IsValidStorageSnapshot(100, -1));
        Assert.False(WindowsTelemetryPolicy.IsValidStorageSnapshot(100, 101));
    }

    public void NetworkType_UsesCoarseLabelsAndNoAdapterIdentity()
    {
        Assert.Equal("Wi-Fi", WindowsTelemetryPolicy.GetNetworkType(
            System.Net.NetworkInformation.NetworkInterfaceType.Wireless80211));
        Assert.Equal("Ethernet", WindowsTelemetryPolicy.GetNetworkType(
            System.Net.NetworkInformation.NetworkInterfaceType.GigabitEthernet));
        Assert.Equal("Other", WindowsTelemetryPolicy.GetNetworkType(
            System.Net.NetworkInformation.NetworkInterfaceType.Ppp));
    }
}
