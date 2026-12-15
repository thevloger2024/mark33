using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneFileTransferPolicyTests
{
    public static Task ValidatesPhoneFileNames()
    {
        Assert(PhoneFileTransferPolicy.IsSafeFileName("notes.txt"), "Simple filename should be accepted.");
        Assert(PhoneFileTransferPolicy.IsSafeFileName("report-2026_12.pdf"), "Dashes and underscores should be accepted.");
        Assert(!PhoneFileTransferPolicy.IsSafeFileName("../secret.txt"), "Traversal must be rejected.");
        Assert(!PhoneFileTransferPolicy.IsSafeFileName("folder/file.txt"), "Path separators must be rejected.");
        Assert(!PhoneFileTransferPolicy.IsSafeFileName("bad;name.txt"), "Shell separators must be rejected.");
        Assert(!PhoneFileTransferPolicy.IsSafeFileName("file name.txt"), "Spaces are intentionally disallowed.");
        Assert(!PhoneFileTransferPolicy.IsSafeFileName("CON"), "Windows reserved names must be rejected.");
        Assert(!PhoneFileTransferPolicy.IsSafeFileName(".hidden"), "Leading-dot filenames must be rejected.");
        Assert(!PhoneFileTransferPolicy.IsSafeFileName(""), "Empty names must be rejected.");
        return Task.CompletedTask;
    }

    public static Task ParsesDownloadListingSafely()
    {
        const string output = """
            notes.txt
            report-2026_12.pdf
            Photos/
            shortcut@
            fifo|
            socket=
            package.apk*
            ../private.txt
            invalid;command.txt
            notes.txt
            ls: cannot access '/sdcard/Download/nope': No such file or directory
            """;

        var files = PhoneFileTransferPolicy.ParseDownloadListing(output);
        Assert(files.Count == 3, "Only unique regular direct files should be listed.");
        Assert(files[0].Name == "notes.txt"
            && files[1].Name == "report-2026_12.pdf"
            && files[2].Name == "package.apk",
            "The safe phone filenames changed unexpectedly.");
        return Task.CompletedTask;
    }

    public static Task CreatesPrivateTemporaryPhonePaths()
    {
        var first = PhoneFileTransferPolicy.BuildTemporaryRemotePath();
        var second = PhoneFileTransferPolicy.BuildTemporaryRemotePath();
        Assert(first.StartsWith($"{PhoneFileTransferPolicy.RemoteDownloadDirectory}/.mark33-", StringComparison.Ordinal),
            "Temporary path must remain in the fixed Downloads directory.");
        Assert(first.EndsWith(".part", StringComparison.Ordinal), "Temporary path extension mismatch.");
        Assert(first != second, "Temporary phone paths must be unique.");
        return Task.CompletedTask;
    }

    public static Task ParsesRemoteFileSizes()
    {
        Assert(PhoneFileTransferPolicy.TryParseRemoteFileSize("1024\r\n", out var size) && size == 1024,
            "A valid remote size should parse.");
        Assert(PhoneFileTransferPolicy.TryParseRemoteFileSize("0", out var emptySize) && emptySize == 0,
            "Zero-byte files should be supported.");
        Assert(!PhoneFileTransferPolicy.TryParseRemoteFileSize("-1", out _), "Negative size must be rejected.");
        Assert(!PhoneFileTransferPolicy.TryParseRemoteFileSize("not-a-size", out _), "Text size must be rejected.");
        Assert(!PhoneFileTransferPolicy.TryParseRemoteFileSize(
            (PhoneFileTransferPolicy.MaximumTransferBytes + 1).ToString(), out _),
            "Oversized remote file must be rejected before download.");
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
