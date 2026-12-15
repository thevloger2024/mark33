using System.Diagnostics;
using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneAdbProcessStartPolicyTests
{
    public static Task BuildsFixedDiscoveryWithoutDeviceSerial()
    {
        var startInfo = PhoneAdbProcessStartPolicy.CreateStartInfo(
            @"C:\tools\adb.exe",
            @"C:\tools",
            serial: null,
            ["devices", "-l"]);

        Assert(startInfo.ArgumentList.SequenceEqual(["devices", "-l"]),
            "ADB discovery must not carry a selected-device serial.");
        Assert(startInfo.FileName == @"C:\tools\adb.exe",
            "ADB executable path changed.");
        return Task.CompletedTask;
    }

    public static Task BuildsSelectedDeviceArgumentsInExactOrder()
    {
        var startInfo = PhoneAdbProcessStartPolicy.CreateStartInfo(
            @"C:\tools\adb.exe",
            @"C:\tools",
            "POCO123",
            ["shell", "getprop", "ro.product.model"]);

        var expected = new[] { "-s", "POCO123", "shell", "getprop", "ro.product.model" };
        Assert(startInfo.ArgumentList.SequenceEqual(expected),
            "The selected serial must precede the exact allowed ADB argument vector.");
        return Task.CompletedTask;
    }

    public static Task UsesNoShellBoundedConsoleAndUtf8Configuration()
    {
        var startInfo = PhoneAdbProcessStartPolicy.CreateStartInfo(
            @"C:\tools\adb.exe",
            @"C:\tools",
            "POCO123",
            ["shell", "dumpsys", "battery"]);

        Assert(!startInfo.UseShellExecute, "ADB must not run through a shell.");
        Assert(startInfo.CreateNoWindow, "ADB must not create a console window.");
        Assert(startInfo.RedirectStandardOutput && startInfo.RedirectStandardError,
            "ADB stdout and stderr must both be redirected.");
        Assert(startInfo.StandardOutputEncoding.CodePage == System.Text.Encoding.UTF8.CodePage,
            "ADB stdout must use UTF-8.");
        Assert(startInfo.StandardErrorEncoding.CodePage == System.Text.Encoding.UTF8.CodePage,
            "ADB stderr must use UTF-8.");
        Assert(!startInfo.StandardOutputEncoding.GetPreamble().Any(),
            "ADB stdout must not emit a UTF-8 BOM.");
        Assert(!startInfo.StandardErrorEncoding.GetPreamble().Any(),
            "ADB stderr must not emit a UTF-8 BOM.");
        return Task.CompletedTask;
    }

    public static Task RejectsNonAllowlistedCommandsAndInvalidSerials()
    {
        AssertThrows<ArgumentException>(() =>
            PhoneAdbProcessStartPolicy.CreateStartInfo(
                @"C:\tools\adb.exe", @"C:\tools", "POCO123",
                ["shell", "cat", "/data/system/users/0.xml"]));

        AssertThrows<ArgumentException>(() =>
            PhoneAdbProcessStartPolicy.CreateStartInfo(
                @"C:\tools\adb.exe", @"C:\tools", "serial;id",
                ["shell", "dumpsys", "battery"]));

        AssertThrows<ArgumentException>(() =>
            PhoneAdbProcessStartPolicy.CreateStartInfo(
                @"C:\tools\adb.exe", @"C:\tools", serial: null,
                ["shell", "dumpsys", "battery"]));
        return Task.CompletedTask;
    }

    public static Task RejectsRelativeOrMissingToolPaths()
    {
        AssertThrows<ArgumentException>(() =>
            PhoneAdbProcessStartPolicy.CreateStartInfo(
                "adb.exe", @"C:\tools", null, ["devices", "-l"]));

        AssertThrows<ArgumentException>(() =>
            PhoneAdbProcessStartPolicy.CreateStartInfo(
                @"C:\tools\adb.exe", "tools", null, ["devices", "-l"]));

        AssertThrows<ArgumentException>(() =>
            PhoneAdbProcessStartPolicy.CreateStartInfo(
                " ", @"C:\tools", null, ["devices", "-l"]));
        return Task.CompletedTask;
    }

    private static void AssertThrows<TException>(Action action)
        where TException : Exception
    {
        try
        {
            action();
        }
        catch (TException)
        {
            return;
        }

        throw new InvalidOperationException(
            $"Expected exception type {typeof(TException).Name} was not thrown.");
    }

    private static void Assert(bool condition, string message)
    {
        if (!condition)
        {
            throw new InvalidOperationException(message);
        }
    }
}
