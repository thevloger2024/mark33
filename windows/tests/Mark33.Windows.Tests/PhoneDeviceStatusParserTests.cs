using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneDeviceStatusParserTests
{
    public static Task ParsesBatteryStatus()
    {
        const string output = """
            Current Battery Service state:
              AC powered: false
              USB powered: true
              Wireless powered: false
              status: 2
              health: 2
              level: 73
              voltage: 3987
              temperature: 315
              technology: Li-ion
            """;

        var battery = PhoneDeviceStatusParser.ParseBattery(output);
        Assert(battery is not null, "Valid battery dump should parse.");
        Assert(battery.LevelPercent == 73, "Battery level mismatch.");
        Assert(battery.Status == "Charging", "Charging state mismatch.");
        Assert(battery.Charger == "USB", "Charger source mismatch.");
        Assert(battery.TemperatureCelsius == 31.5m, "Battery temperature mismatch.");
        Assert(battery.VoltageMillivolts == 3987, "Battery voltage mismatch.");
        Assert(battery.Technology == "Li-ion", "Battery technology mismatch.");
        return Task.CompletedTask;
    }

    public static Task RejectsInvalidBatteryLevelAndHandlesUnknownState()
    {
        Assert(PhoneDeviceStatusParser.ParseBattery("level: 130\nstatus: 2") is null,
            "Out-of-range battery level must be rejected.");
        var excessiveTemperature = PhoneDeviceStatusParser.ParseBattery("level: 50\\ntemperature: 1200");
        Assert(excessiveTemperature is not null && excessiveTemperature.TemperatureCelsius is null,
            "An impossible battery temperature should be omitted.");
        Assert(PhoneDeviceStatusParser.ParseBattery("temperature: 300") is null,
            "Battery data without a valid level must be rejected.");

        var unknown = PhoneDeviceStatusParser.ParseBattery("level: 0\nstatus: 99\nUSB powered: false");
        Assert(unknown is not null && unknown.LevelPercent == 0,
            "A legitimate zero battery level must be retained.");
        Assert(unknown.Status == "Unknown", "Unknown status values must not be guessed.");
        Assert(unknown.TemperatureCelsius is null, "Missing temperature should remain unavailable.");
        return Task.CompletedTask;
    }

    public static Task ParsesSharedStorage()
    {
        const string output = """
            Filesystem      1K-blocks      Used Available Use% Mounted on
            /dev/block/dm-1  50000000  12000000  38000000  24% /data
            /dev/fuse        64000000  45000000  19000000  71% /storage/emulated
            """;

        var storage = PhoneDeviceStatusParser.ParseStorage(output);
        Assert(storage is not null, "Valid df output should parse.");
        Assert(storage.MountPoint == "/storage/emulated", "Shared storage should be preferred.");
        Assert(storage.TotalBytes == 64_000_000L * 1024, "Total storage bytes mismatch.");
        Assert(storage.UsedBytes == 45_000_000L * 1024, "Used storage bytes mismatch.");
        Assert(storage.FreeBytes == 19_000_000L * 1024, "Free storage bytes mismatch.");
        Assert(storage.UsedPercent == 71, "Used percentage mismatch.");
        return Task.CompletedTask;
    }

    public static Task RejectsMalformedStorageRows()
    {
        const string output = """
            Filesystem 1K-blocks Used Available Use% Mounted on
            /dev/fuse nope 20 80 20% /storage/emulated
            /dev/fuse 100 120 0 120% /storage/emulated
            """;
        Assert(PhoneDeviceStatusParser.ParseStorage(output) is null,
            "Malformed or impossible filesystem rows must not be returned.");
        return Task.CompletedTask;
    }

    private static void Assert(bool condition, string message)
    {
        if (!condition)
        {
            throw new InvalidOperationException(message);
        }
    }
}
