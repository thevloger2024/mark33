using System.IO;
using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneFileTransferServiceTests
{
    public static Task ValidatesLocalSourceAndSize()
    {
        var directory = Path.Combine(Path.GetTempPath(), $"mark33-transfer-test-{Guid.NewGuid():N}");
        Directory.CreateDirectory(directory);
        var file = Path.Combine(directory, "sample.bin");
        try
        {
            File.WriteAllBytes(file, [1, 2, 3, 4]);
            Assert(PhoneFileTransferPolicy.TryValidateLocalSource(
                file, out var validatedPath, out var length, out _),
                "An existing regular file should be accepted.");
            Assert(validatedPath == Path.GetFullPath(file) && length == 4,
                "Validated file path or size mismatch.");
            Assert(!PhoneFileTransferPolicy.TryValidateLocalSource(
                Path.Combine(directory, "missing.bin"), out _, out _, out _),
                "A missing file must be rejected.");
            Assert(!PhoneFileTransferPolicy.TryValidateLocalSource(
                directory, out _, out _, out _),
                "A directory must not be sent as a file.");
        }
        finally
        {
            Directory.Delete(directory, recursive: true);
        }

        return Task.CompletedTask;
    }

    public static Task RefusesExistingOrUnsafeDestinations()
    {
        var directory = Path.Combine(Path.GetTempPath(), $"mark33-destination-test-{Guid.NewGuid():N}");
        Directory.CreateDirectory(directory);
        var existing = Path.Combine(directory, "already.txt");
        var unsafeName = Path.Combine(directory, "bad name.txt");
        try
        {
            File.WriteAllText(existing, "keep");
            Assert(!PhoneFileTransferPolicy.TryValidateDestination(existing, out _, out var existingMessage)
                && existingMessage.Contains("not overwrite", StringComparison.OrdinalIgnoreCase),
                "An existing destination must never be overwritten.");
            Assert(!PhoneFileTransferPolicy.TryValidateDestination(unsafeName, out _, out _),
                "Unsafe destination filename must be rejected.");
            var valid = Path.Combine(directory, "received.bin");
            Assert(PhoneFileTransferPolicy.TryValidateDestination(valid, out var fullPath, out _)
                && fullPath == Path.GetFullPath(valid),
                "A new safe destination in an existing folder should be accepted.");
        }
        finally
        {
            Directory.Delete(directory, recursive: true);
        }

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
