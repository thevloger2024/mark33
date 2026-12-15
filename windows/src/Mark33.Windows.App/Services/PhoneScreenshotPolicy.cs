using System.Buffers.Binary;
using System.IO;
using System.Security.Cryptography;

namespace Mark33.Windows.App.Services;

internal static class PhoneScreenshotPolicy
{
    public const int MaximumPngBytes = 32 * 1024 * 1024;
    public const int MaximumDimension = 8192;
    public const long MaximumPixels = 64_000_000;

    private static readonly byte[] PngSignature =
        [137, 80, 78, 71, 13, 10, 26, 10];

    public static bool TryValidatePng(
        ReadOnlySpan<byte> bytes,
        out int width,
        out int height,
        out string message)
    {
        width = 0;
        height = 0;

        if (bytes.Length is < 45 or > MaximumPngBytes
            || !bytes[..PngSignature.Length].SequenceEqual(PngSignature))
        {
            message = "The screenshot is not a bounded PNG image.";
            return false;
        }

        var offset = PngSignature.Length;
        var sawHeader = false;
        var sawImageData = false;
        var sawEnd = false;

        while (offset < bytes.Length)
        {
            if (offset > bytes.Length - 12)
            {
                message = "The PNG contains a truncated chunk header.";
                return false;
            }

            var chunkLength = BinaryPrimitives.ReadUInt32BigEndian(bytes.Slice(offset, 4));
            if (chunkLength > MaximumPngBytes
                || chunkLength > int.MaxValue
                || offset + 12L + chunkLength > bytes.Length)
            {
                message = "The PNG contains an invalid or truncated chunk length.";
                return false;
            }

            var typeOffset = offset + 4;
            var dataOffset = offset + 8;
            var dataLength = (int)chunkLength;
            var crcOffset = dataOffset + dataLength;
            var chunkType = bytes.Slice(typeOffset, 4);
            var chunkData = bytes.Slice(dataOffset, dataLength);
            var expectedCrc = BinaryPrimitives.ReadUInt32BigEndian(bytes.Slice(crcOffset, 4));
            var actualCrc = ComputeChunkCrc(chunkType, chunkData);

            if (expectedCrc != actualCrc)
            {
                message = "The PNG failed its chunk integrity check.";
                return false;
            }

            if (!sawHeader)
            {
                if (!chunkType.SequenceEqual("IHDR"u8) || dataLength != 13)
                {
                    message = "The PNG header chunk is missing or invalid.";
                    return false;
                }

                var rawWidth = BinaryPrimitives.ReadUInt32BigEndian(chunkData[..4]);
                var rawHeight = BinaryPrimitives.ReadUInt32BigEndian(chunkData.Slice(4, 4));
                if (rawWidth is 0 or > MaximumDimension
                    || rawHeight is 0 or > MaximumDimension
                    || (long)rawWidth * rawHeight > MaximumPixels)
                {
                    message = "The PNG dimensions are outside the supported safety limits.";
                    return false;
                }

                width = (int)rawWidth;
                height = (int)rawHeight;
                sawHeader = true;
            }
            else if (chunkType.SequenceEqual("IHDR"u8))
            {
                message = "The PNG contains more than one header chunk.";
                return false;
            }

            if (chunkType.SequenceEqual("IDAT"u8))
            {
                sawImageData = true;
            }

            if (chunkType.SequenceEqual("IEND"u8))
            {
                if (dataLength != 0 || !sawImageData)
                {
                    message = "The PNG end chunk is invalid or image data is missing.";
                    return false;
                }

                sawEnd = true;
                offset = crcOffset + 4;
                break;
            }

            offset = crcOffset + 4;
        }

        if (!sawHeader || !sawImageData || !sawEnd || offset != bytes.Length)
        {
            width = 0;
            height = 0;
            message = "The PNG is incomplete or contains trailing data.";
            return false;
        }

        message = "PNG structure, dimensions and chunk checksums are valid.";
        return true;
    }

    public static bool TryValidateDestination(
        string? path,
        out string fullPath,
        out string message)
    {
        fullPath = string.Empty;
        if (string.IsNullOrWhiteSpace(path))
        {
            message = "Choose a screenshot filename first.";
            return false;
        }

        try
        {
            fullPath = Path.GetFullPath(path);
            var folder = Path.GetDirectoryName(fullPath);
            if (string.IsNullOrWhiteSpace(folder) || !Directory.Exists(folder))
            {
                message = "The screenshot destination folder does not exist.";
                return false;
            }

            if (!string.Equals(Path.GetExtension(fullPath), ".png", StringComparison.OrdinalIgnoreCase))
            {
                message = "Screenshots must be saved with a .png extension.";
                return false;
            }

            if (File.Exists(fullPath) || Directory.Exists(fullPath))
            {
                message = "That destination already exists. Choose another name; MARK 33 will not overwrite it.";
                return false;
            }

            message = "Screenshot destination is ready.";
            return true;
        }
        catch (Exception exception) when (
            exception is IOException or UnauthorizedAccessException or ArgumentException
                or NotSupportedException or System.Security.SecurityException)
        {
            message = "The screenshot destination path could not be validated.";
            return false;
        }
    }

    public static async Task<PhoneScreenshotSaveResult> SaveWithoutOverwriteAsync(
        ReadOnlyMemory<byte> pngBytes,
        string destinationPath,
        CancellationToken cancellationToken = default)
    {
        if (!TryValidatePng(pngBytes.Span, out _, out _, out var pngMessage))
        {
            return new PhoneScreenshotSaveResult(false, pngMessage);
        }

        if (!TryValidateDestination(destinationPath, out var fullPath, out var pathMessage))
        {
            return new PhoneScreenshotSaveResult(false, pathMessage);
        }

        var folder = Path.GetDirectoryName(fullPath)!;
        var temporaryPath = Path.Combine(folder, $".mark33-{Guid.NewGuid():N}.part");
        try
        {
            await using (var stream = new FileStream(
                temporaryPath,
                FileMode.CreateNew,
                FileAccess.Write,
                FileShare.None,
                bufferSize: 64 * 1024,
                options: FileOptions.Asynchronous | FileOptions.WriteThrough))
            {
                await stream.WriteAsync(pngBytes, cancellationToken).ConfigureAwait(false);
                await stream.FlushAsync(cancellationToken).ConfigureAwait(false);
            }

            try
            {
                File.Move(temporaryPath, fullPath);
            }
            catch (IOException)
            {
                return new PhoneScreenshotSaveResult(
                    false,
                    "The destination became unavailable or already exists. Existing files are never overwritten.");
            }

            return new PhoneScreenshotSaveResult(
                true,
                $"Screenshot saved locally ({pngBytes.Length:N0} bytes).",
                pngBytes.Length);
        }
        catch (Exception exception) when (
            exception is IOException or UnauthorizedAccessException or OperationCanceledException
                or System.Security.SecurityException)
        {
            if (exception is OperationCanceledException)
            {
                throw;
            }

            return new PhoneScreenshotSaveResult(
                false,
                "Windows could not save the screenshot to the selected folder.");
        }
        finally
        {
            try
            {
                if (File.Exists(temporaryPath))
                {
                    File.Delete(temporaryPath);
                }
            }
            catch (IOException)
            {
                // The temporary capture stays private in the selected local folder if cleanup fails.
            }
            catch (UnauthorizedAccessException)
            {
                // Windows may deny cleanup after an abrupt filesystem error.
            }
        }
    }

    private static uint ComputeChunkCrc(ReadOnlySpan<byte> type, ReadOnlySpan<byte> data)
    {
        var crc = 0xFFFFFFFFu;
        foreach (var value in type)
        {
            crc = UpdateCrc(crc, value);
        }

        foreach (var value in data)
        {
            crc = UpdateCrc(crc, value);
        }

        return ~crc;
    }

    private static uint UpdateCrc(uint crc, byte value)
    {
        crc ^= value;
        for (var bit = 0; bit < 8; bit++)
        {
            crc = (crc & 1) != 0
                ? (crc >> 1) ^ 0xEDB88320u
                : crc >> 1;
        }

        return crc;
    }
}
