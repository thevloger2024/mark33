using System.IO;
using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneScreenshotPolicyTests
{
    private const string OnePixelPngBase64 =
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAAAAAA6fptVAAAACklEQVR4nGNgAAAAAgABSK+kcQAAAABJRU5ErkJggg==";

    public static Task ValidatesPngStructureAndDimensions()
    {
        var png = Convert.FromBase64String(OnePixelPngBase64);
        Assert(PhoneScreenshotPolicy.TryValidatePng(png, out var width, out var height, out var message),
            $"Known one-pixel PNG should validate: {message}");
        Assert(width == 1 && height == 1, "PNG dimensions mismatch.");
        return Task.CompletedTask;
    }

    public static Task RejectsMalformedOrOversizedPng()
    {
        var invalidSignature = Convert.FromBase64String(OnePixelPngBase64);
        invalidSignature[0] = 0;

        Assert(!PhoneScreenshotPolicy.TryValidatePng(invalidSignature, out _, out _, out _),
            "Invalid PNG signature must be rejected.");

        var corruptCrc = Convert.FromBase64String(OnePixelPngBase64);
        corruptCrc[29] ^= 0xFF;
        Assert(!PhoneScreenshotPolicy.TryValidatePng(corruptCrc, out _, out _, out _),
            "Corrupted chunk CRC must be rejected.");

        Assert(!PhoneScreenshotPolicy.TryValidatePng(
            new byte[PhoneScreenshotPolicy.MaximumPngBytes + 1], out _, out _, out _),
            "Oversized capture must be rejected.");

        return Task.CompletedTask;
    }

    public static async Task SavesPngWithoutOverwriting()
    {
        var directory = Path.Combine(Path.GetTempPath(), $"mark33-screenshot-test-{Guid.NewGuid():N}");
        Directory.CreateDirectory(directory);
        var png = Convert.FromBase64String(OnePixelPngBase64);
        var destination = Path.Combine(directory, "phone.png");
        var existing = Path.Combine(directory, "existing.png");

        try
        {
            var saved = await PhoneScreenshotPolicy.SaveWithoutOverwriteAsync(png, destination);
            Assert(saved.Succeeded && File.Exists(destination), "A new PNG should be saved locally.");
            Assert(File.ReadAllBytes(destination).SequenceEqual(png), "The saved screenshot bytes changed.");

            File.WriteAllText(existing, "keep");
            var refused = await PhoneScreenshotPolicy.SaveWithoutOverwriteAsync(png, existing);
            Assert(!refused.Succeeded, "Existing files must never be overwritten.");
            Assert(File.ReadAllText(existing) == "keep", "The existing file was modified.");

            Assert(!PhoneScreenshotPolicy.TryValidateDestination(
                Path.Combine(directory, "not-an-image.txt"), out _, out _),
                "Non-PNG destinations must be rejected.");
        }
        finally
        {
            Directory.Delete(directory, recursive: true);
        }
    }

    private static void Assert(bool condition, string message)
    {
        if (!condition)
        {
            throw new InvalidOperationException(message);
        }
    }
}
