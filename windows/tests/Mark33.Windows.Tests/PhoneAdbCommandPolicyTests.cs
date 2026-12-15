using System.IO;
using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneAdbCommandPolicyTests
{
    public static Task AllowsFixedDiscoveryAndReadOnlyCommands()
    {
        AssertAllowed(["devices", "-l"]);
        AssertAllowed(["shell", "dumpsys", "battery"]);
        AssertAllowed(["shell", "df", "-k", "/sdcard"]);
        AssertAllowed(["shell", "getprop", "ro.product.manufacturer"]);
        AssertAllowed(["shell", "getprop", "ro.product.model"]);
        AssertAllowed(["shell", "getprop", "ro.build.version.release"]);
        AssertAllowed(["shell", "getprop", "ro.build.version.sdk"]);
        AssertAllowed(["shell", "getprop", "ro.build.version.security_patch"]);
        AssertAllowed(["exec-out", "screencap", "-p"]);
        return Task.CompletedTask;
    }

    public static Task AllowsFixedDownloadsListingAndMetadata()
    {
        var remote = PhoneFileTransferPolicy.BuildRemotePath("report.pdf");
        var temporary = PhoneFileTransferPolicy.BuildTemporaryRemotePath();

        AssertAllowed(["shell", "ls", "-1F", PhoneFileTransferPolicy.RemoteDownloadDirectory]);
        AssertAllowed(["shell", "stat", "-c", "%F", remote]);
        AssertAllowed(["shell", "stat", "-c", "%s", remote]);
        AssertAllowed(["shell", "stat", "-c", "%s", temporary]);
        return Task.CompletedTask;
    }

    public static Task AllowsChecksumsAndSafeStagingOperations()
    {
        var remote = PhoneFileTransferPolicy.BuildRemotePath("report.pdf");
        var temporary = PhoneFileTransferPolicy.BuildTemporaryRemotePath();

        AssertAllowed(["shell", "sha256sum", remote]);
        AssertAllowed(["shell", "sha256sum", temporary]);
        AssertAllowed(["shell", "mv", "-n", temporary, remote]);
        AssertAllowed(["shell", "rm", "-f", temporary]);
        return Task.CompletedTask;
    }

    public static Task AllowsOnlyValidatedPushAndPullVectors()
    {
        var source = Path.GetFullPath(Path.Combine(Path.GetTempPath(), "source-file.pdf"));
        var localStage = Path.GetFullPath(Path.Combine(
            Path.GetTempPath(), $".mark33-{Guid.NewGuid():N}.part"));
        var remoteStage = PhoneFileTransferPolicy.BuildTemporaryRemotePath();
        var remoteFile = PhoneFileTransferPolicy.BuildRemotePath("source-file.pdf");

        AssertAllowed(["push", source, remoteStage]);
        AssertAllowed(["pull", remoteFile, localStage]);
        return Task.CompletedTask;
    }

    public static Task RejectsArbitraryShellAndSystemCommands()
    {
        var remote = PhoneFileTransferPolicy.BuildRemotePath("report.pdf");
        AssertDenied(["shell", "rm", "-rf", PhoneFileTransferPolicy.RemoteDownloadDirectory]);
        AssertDenied(["shell", "cat", "/data/system/users/0.xml"]);
        AssertDenied(["shell", "getprop", "ro.serialno"]);
        AssertDenied(["shell", "getprop"]);
        AssertDenied(["shell", "stat", "-c", "%n", remote]);
        AssertDenied(["install", "unknown.apk"]);
        return Task.CompletedTask;
    }

    public static Task RejectsUnsafePathsAndAdditionalArguments()
    {
        var source = Path.GetFullPath(Path.Combine(Path.GetTempPath(), "source.pdf"));
        var remote = PhoneFileTransferPolicy.BuildRemotePath("report.pdf");
        var remoteStage = PhoneFileTransferPolicy.BuildTemporaryRemotePath();
        var localStage = Path.GetFullPath(Path.Combine(Path.GetTempPath(), "not-a-stage-name.part"));

        AssertDenied(["push", source, "/sdcard/Download/user-file.pdf"]);
        AssertDenied(["push", source, "/sdcard/Download/../outside.part"]);
        AssertDenied(["pull", "/sdcard/Download/../outside.pdf", localStage]);
        AssertDenied(["pull", remote, localStage]);
        AssertDenied(["shell", "mv", "-n", remote, remote]);
        AssertDenied(["shell", "rm", "-f", remote]);
        AssertDenied(["shell", "sha256sum", "/sdcard/private/file.txt"]);
        AssertDenied(["shell", "sha256sum", remote, "extra"]);
        AssertDenied(["devices", "-l", "extra"]);
        AssertDenied(["exec-out", "screencap", "-p", "extra"]);
        AssertDenied([]);
        AssertDenied(null);
        _ = remoteStage;
        return Task.CompletedTask;
    }

    private static void AssertAllowed(IReadOnlyList<string> arguments)
    {
        if (!PhoneAdbCommandPolicy.IsAllowed(arguments))
        {
            throw new InvalidOperationException(
                $"Expected fixed ADB vector to be allowed: {string.Join(' ', arguments)}");
        }
    }

    private static void AssertDenied(IReadOnlyList<string>? arguments)
    {
        if (PhoneAdbCommandPolicy.IsAllowed(arguments))
        {
            throw new InvalidOperationException("An unapproved ADB argument vector was accepted.");
        }
    }
}
