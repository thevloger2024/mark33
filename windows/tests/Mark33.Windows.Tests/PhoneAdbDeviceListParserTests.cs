using System.IO;
using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneAdbDeviceListParserTests
{
    public static Task ParsesAuthorizedUsbAndNetworkDevices()
    {
        const string output = """
            List of devices attached
            POCO123 device product:topaz model:POCO_M6_5G transport_id:1 usb:1-2
            192.168.1.20:5555 device product:remote model:Android
            """;

        var devices = PhoneAdbDeviceListParser.Parse(output);
        Assert(devices.Count == 2, "Expected one USB and one network device.");
        Assert(devices[0].CanOpenScreen && devices[0].IsUsb,
            "An authorized USB device should be eligible for screen mirroring.");
        Assert(!devices[1].CanOpenScreen && !devices[1].IsUsb,
            "A network ADB device must not be treated as USB.");
        return Task.CompletedTask;
    }

    public static Task ParsesUnauthorizedOfflineAndNoPermissionStates()
    {
        const string output = """
            POCO_UNAUTH unauthorized usb:1-3
            POCO_OFFLINE offline usb:1-4
            POCO_NOPERM no permissions usb:1-5
            """;

        var devices = PhoneAdbDeviceListParser.Parse(output);
        Assert(devices.Count == 3, "All three valid states should be represented.");
        Assert(devices.All(device => !device.CanOpenScreen),
            "Unauthorized, offline and no-permission states must not be eligible.");
        Assert(devices[2].State == "no permissions",
            "The two-token no permissions state should be preserved.");
        return Task.CompletedTask;
    }

    public static Task DropsConflictingDuplicateSerials()
    {
        const string output = """
            POCO123 unauthorized usb:1-1
            POCO456 device usb:1-2
            POCO123 device usb:1-3
            """;

        var devices = PhoneAdbDeviceListParser.Parse(output);
        Assert(devices.Count == 1, "A serial reported twice must be excluded as ambiguous.");
        Assert(devices[0].Serial == "POCO456",
            "The unrelated unique device should remain available.");
        return Task.CompletedTask;
    }

    public static Task DropsIdenticalDuplicateSerialsAndMalformedRows()
    {
        const string output = """
            List of devices attached
            * daemon not running; starting now at tcp:5037
            BAD;SHELL device usb:1-2
            POCO123 device usb:1-2
            POCO123 device usb:1-2
            SHORT
            """;

        var devices = PhoneAdbDeviceListParser.Parse(output);
        Assert(devices.Count == 0,
            "Duplicate serials and malformed rows must not produce a selectable device.");
        return Task.CompletedTask;
    }

    public static Task IgnoresOversizedRowsAndControlCharacters()
    {
        var oversized = "POCO123 " + new string('x', 2100) + " usb:1-2";
        var injected = "POCO456 device usb:1-3\u0001injected";
        var devices = PhoneAdbDeviceListParser.Parse(oversized + "\n" + injected);
        Assert(devices.Count == 0,
            "Overlong rows and control-character tokens must be discarded.");
        return Task.CompletedTask;
    }

    public static Task RejectsOversizedDeviceListOutput()
    {
        var rejected = false;
        try
        {
            _ = PhoneAdbDeviceListParser.Parse(
                new string('x', PhoneAdbDeviceListParser.MaximumOutputCharacters + 1));
        }
        catch (InvalidDataException)
        {
            rejected = true;
        }

        Assert(rejected, "Oversized ADB device-list output must fail closed.");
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
