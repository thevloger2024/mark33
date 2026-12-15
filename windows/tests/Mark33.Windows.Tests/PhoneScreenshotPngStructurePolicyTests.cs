using System.Buffers.Binary;
using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneScreenshotPngStructurePolicyTests
{
    public static Task AcceptsSupportedIhdrCombinations()
    {
        var combinations = new (byte BitDepth, byte ColorType)[]
        {
            (1, 0), (2, 0), (4, 0), (8, 0), (16, 0),
            (8, 2), (16, 2),
            (1, 3), (2, 3), (4, 3), (8, 3),
            (8, 4), (16, 4),
            (8, 6), (16, 6)
        };

        foreach (var (bitDepth, colorType) in combinations)
        {
            var header = BuildHeader(bitDepth: bitDepth, colorType: colorType);
            Assert(PhoneScreenshotPngChunkPolicy.TryValidateHeader(
                    header, 8192, 64_000_000, out var width, out var height,
                    out _, out _, out var message),
                $"Supported IHDR combination {bitDepth}/{colorType} rejected: {message}");
            Assert(width == 1 && height == 1, "The PNG dimensions were not retained.");
        }

        return Task.CompletedTask;
    }

    public static Task RejectsInvalidIhdrFieldsAndDimensions()
    {
        Assert(!TryHeader(bitDepth: 4, colorType: 2), "Truecolor bit depth 4 must be rejected.");
        Assert(!TryHeader(bitDepth: 16, colorType: 3), "Indexed bit depth 16 must be rejected.");
        Assert(!TryHeader(compression: 1), "Unknown compression methods must be rejected.");
        Assert(!TryHeader(filter: 1), "Unknown filter methods must be rejected.");
        Assert(!TryHeader(interlace: 2), "Unknown interlace methods must be rejected.");
        Assert(!TryHeader(width: 0), "Zero width must be rejected.");
        Assert(!TryHeader(width: 8193), "Over-limit dimensions must be rejected.");
        Assert(!TryHeader(width: 8192, height: 8192), "More than 64 million pixels must be rejected.");
        return Task.CompletedTask;
    }

    public static Task ValidatesChunkTypeNamesAndCriticalChunks()
    {
        Assert(PhoneScreenshotPngChunkPolicy.IsValidChunkType("IHDR"u8),
            "The IHDR chunk name should be valid.");
        Assert(PhoneScreenshotPngChunkPolicy.IsValidChunkType("tEXt"u8),
            "A valid ancillary chunk name should be accepted.");
        Assert(!PhoneScreenshotPngChunkPolicy.IsValidChunkType("tExT"u8),
            "The reserved third chunk-name character must be uppercase.");
        Assert(!PhoneScreenshotPngChunkPolicy.IsValidChunkType("t@xT"u8),
            "Non-letter chunk-name characters must be rejected.");
        Assert(PhoneScreenshotPngChunkPolicy.IsCriticalChunk("ABCD"u8)
            && !PhoneScreenshotPngChunkPolicy.IsKnownCriticalChunk("ABCD"u8),
            "Unknown uppercase critical chunks must be identified for rejection.");
        Assert(!PhoneScreenshotPngChunkPolicy.IsCriticalChunk("vpAg"u8),
            "Ancillary chunk names must not be classified as critical.");
        return Task.CompletedTask;
    }

    public static Task ValidatesPaletteRules()
    {
        var indexedHeader = BuildHeader(bitDepth: 2, colorType: 3);
        Assert(PhoneScreenshotPngChunkPolicy.TryValidateHeader(
            indexedHeader, 8192, 64_000_000, out _, out _, out var depth, out var color, out _),
            "Valid indexed-color header should parse.");

        Assert(PhoneScreenshotPngChunkPolicy.TryValidatePalette(
            new byte[12], depth, color, out _),
            "A four-entry palette should fit a 2-bit indexed image.");
        Assert(!PhoneScreenshotPngChunkPolicy.TryValidatePalette(
            new byte[15], depth, color, out _),
            "A fifth palette entry must exceed a 2-bit indexed image.");

        Assert(!PhoneScreenshotPngChunkPolicy.TryValidatePalette(
            new byte[3], 8, 0, out _),
            "Grayscale PNGs must not contain PLTE.");
        Assert(!PhoneScreenshotPngChunkPolicy.TryValidatePalette(
            new byte[4], 8, 2, out _),
            "Palette data must contain complete RGB triples.");
        return Task.CompletedTask;
    }

    public static Task EnforcesPaletteAndIdatOrdering()
    {
        var indexedWithoutPalette = new PhoneScreenshotPngChunkSequence();
        Assert(indexedWithoutPalette.TryAcceptChunk(
            "IHDR"u8, BuildHeader(bitDepth: 2, colorType: 3), 8192, 64_000_000, out _),
            "Valid indexed IHDR was rejected.");
        Assert(!indexedWithoutPalette.TryAcceptChunk(
            "IDAT"u8, [1], 8192, 64_000_000, out _),
            "Indexed image data without a preceding PLTE must be rejected.");

        var interruptedIdat = new PhoneScreenshotPngChunkSequence();
        Assert(interruptedIdat.TryAcceptChunk(
            "IHDR"u8, BuildHeader(colorType: 6), 8192, 64_000_000, out _),
            "Valid RGBA IHDR was rejected.");
        Assert(interruptedIdat.TryAcceptChunk("IDAT"u8, [1], 8192, 64_000_000, out _),
            "First IDAT should be accepted.");
        Assert(interruptedIdat.TryAcceptChunk("tEXt"u8, [1], 8192, 64_000_000, out _),
            "A bounded ancillary chunk after IDAT should be accepted.");
        Assert(!interruptedIdat.TryAcceptChunk("IDAT"u8, [1], 8192, 64_000_000, out _),
            "IDAT must not resume after another chunk.");

        var unknownCritical = new PhoneScreenshotPngChunkSequence();
        Assert(unknownCritical.TryAcceptChunk(
            "IHDR"u8, BuildHeader(colorType: 6), 8192, 64_000_000, out _),
            "Valid RGBA IHDR was rejected.");
        Assert(!unknownCritical.TryAcceptChunk(
            "ABCD"u8, [1], 8192, 64_000_000, out _),
            "Unknown critical chunks must be rejected.");

        return Task.CompletedTask;
    }

    private static bool TryHeader(
        byte bitDepth = 8,
        byte colorType = 6,
        byte compression = 0,
        byte filter = 0,
        byte interlace = 0,
        int width = 1,
        int height = 1)
    {
        var header = BuildHeader(bitDepth, colorType, compression, filter, interlace, width, height);
        return PhoneScreenshotPngChunkPolicy.TryValidateHeader(
            header, 8192, 64_000_000, out _, out _, out _, out _, out _);
    }

    private static byte[] BuildHeader(
        byte bitDepth = 8,
        byte colorType = 6,
        byte compression = 0,
        byte filter = 0,
        byte interlace = 0,
        int width = 1,
        int height = 1)
    {
        var header = new byte[13];
        BinaryPrimitives.WriteUInt32BigEndian(header.AsSpan(0, 4), checked((uint)width));
        BinaryPrimitives.WriteUInt32BigEndian(header.AsSpan(4, 4), checked((uint)height));
        header[8] = bitDepth;
        header[9] = colorType;
        header[10] = compression;
        header[11] = filter;
        header[12] = interlace;
        return header;
    }

    private static void Assert(bool condition, string message)
    {
        if (!condition)
        {
            throw new InvalidOperationException(message);
        }
    }
}
