using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneScrcpyProcessPolicyTests
{
    public static Task BuildsOnlyTheApprovedScrcpyArguments()
    {
        const string serial = "ZX8-1:device_02";
        var startInfo = PhoneScrcpyProcessPolicy.CreateStartInfo(
            @"C:\tools\scrcpy.exe",
            @"C:\tools",
            serial);

        Assert(startInfo.FileName == @"C:\tools\scrcpy.exe",
            "The official bundled scrcpy executable path changed.");
        Assert(startInfo.WorkingDirectory == @"C:\tools",
            "scrcpy must run from the verified tool directory.");
        Assert(!startInfo.UseShellExecute,
            "scrcpy must not launch through a shell.");
        Assert(startInfo.CreateNoWindow,
            "scrcpy must not create a separate console window.");

        var expected = new[]
        {
            "-s",
            serial,
            "--no-audio",
            "--window-title",
            PhoneScrcpyProcessPolicy.WindowTitle
        };
        Assert(startInfo.ArgumentList.SequenceEqual(expected),
            "scrcpy must receive only the selected device, audio-off flag and fixed window title.");
        return Task.CompletedTask;
    }

    public static Task RejectsUnsafeDeviceSerials()
    {
        var invalid = new[]
        {
            string.Empty,
            "serial with spaces",
            "serial;arbitrary",
            "bad\nserial",
            new string('A', 129)
        };

        foreach (var serial in invalid)
        {
            var rejected = false;
            try
            {
                _ = PhoneScrcpyProcessPolicy.CreateStartInfo(
                    @"C:\tools\scrcpy.exe", @"C:\tools", serial);
            }
            catch (ArgumentException)
            {
                rejected = true;
            }

            Assert(rejected, "An invalid device serial must be rejected before process creation.");
        }

        return Task.CompletedTask;
    }

    public static Task RejectsMissingExecutablePath()
    {
        var rejected = false;
        try
        {
            _ = PhoneScrcpyProcessPolicy.CreateStartInfo(
                " ", @"C:\tools", "USB123");
        }
        catch (ArgumentException)
        {
            rejected = true;
        }

        Assert(rejected, "An empty scrcpy executable path must be rejected.");
        return Task.CompletedTask;
    }

    public static Task RejectsMissingWorkingDirectory()
    {
        var rejected = false;
        try
        {
            _ = PhoneScrcpyProcessPolicy.CreateStartInfo(
                @"C:\tools\scrcpy.exe", " ", "USB123");
        }
        catch (ArgumentException)
        {
            rejected = true;
        }

        Assert(rejected, "An empty verified tools working directory must be rejected.");
        return Task.CompletedTask;
    }

    public static Task KeepsAudioDisabledAndWindowTitleFixed()
    {
        var startInfo = PhoneScrcpyProcessPolicy.CreateStartInfo(
            @"C:\tools\scrcpy.exe", @"C:\tools", "USB123");

        Assert(startInfo.ArgumentList.Contains("--no-audio"),
            "Audio forwarding must remain disabled.");
        Assert(startInfo.ArgumentList.Contains("--window-title"),
            "The fixed MARK 33 window title must be supplied.");
        Assert(startInfo.ArgumentList.Count == 5,
            "Unexpected extra scrcpy options must not be included.");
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
