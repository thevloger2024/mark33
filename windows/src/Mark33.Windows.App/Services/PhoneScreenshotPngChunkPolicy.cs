using System.Buffers.Binary;

namespace Mark33.Windows.App.Services;

internal static class PhoneScreenshotPngChunkPolicy
{
    public static bool IsValidChunkType(ReadOnlySpan<byte> chunkType)
    {
        if (chunkType.Length != 4)
        {
            return false;
        }

        for (var index = 0; index < chunkType.Length; index++)
        {
            var value = chunkType[index];
            var isLetter = value is >= (byte)'A' and <= (byte)'Z'
                or >= (byte)'a' and <= (byte)'z';
            if (!isLetter)
            {
                return false;
            }
        }

        // The reserved third character must be uppercase under the PNG specification.
        return chunkType[2] is >= (byte)'A' and <= (byte)'Z';
    }

    public static bool IsKnownCriticalChunk(ReadOnlySpan<byte> chunkType) =>
        chunkType.SequenceEqual("IHDR"u8)
        || chunkType.SequenceEqual("PLTE"u8)
        || chunkType.SequenceEqual("IDAT"u8)
        || chunkType.SequenceEqual("IEND"u8);

    public static bool IsCriticalChunk(ReadOnlySpan<byte> chunkType) =>
        chunkType.Length == 4 && (chunkType[0] & 0x20) == 0;

    public static bool TryValidateHeader(
        ReadOnlySpan<byte> headerData,
        int maximumDimension,
        long maximumPixels,
        out int width,
        out int height,
        out byte bitDepth,
        out byte colorType,
        out string message)
    {
        width = 0;
        height = 0;
        bitDepth = 0;
        colorType = 0;

        if (headerData.Length != 13)
        {
            message = "The PNG IHDR chunk must contain exactly 13 bytes.";
            return false;
        }

        var rawWidth = BinaryPrimitives.ReadUInt32BigEndian(headerData[..4]);
        var rawHeight = BinaryPrimitives.ReadUInt32BigEndian(headerData.Slice(4, 4));
        bitDepth = headerData[8];
        colorType = headerData[9];
        var compressionMethod = headerData[10];
        var filterMethod = headerData[11];
        var interlaceMethod = headerData[12];

        if (rawWidth is 0 || rawHeight is 0
            || rawWidth > maximumDimension
            || rawHeight > maximumDimension
            || (ulong)rawWidth * rawHeight > (ulong)maximumPixels)
        {
            message = "The PNG dimensions are outside the supported safety limits.";
            return false;
        }

        if (!IsSupportedBitDepth(bitDepth, colorType))
        {
            message = "The PNG color type and bit depth combination is invalid.";
            return false;
        }

        if (compressionMethod != 0 || filterMethod != 0 || interlaceMethod > 1)
        {
            message = "The PNG uses an unsupported compression, filter or interlace method.";
            return false;
        }

        width = (int)rawWidth;
        height = (int)rawHeight;
        message = "PNG header fields are valid.";
        return true;
    }

    public static bool TryValidatePalette(
        ReadOnlySpan<byte> paletteData,
        byte bitDepth,
        byte colorType,
        out string message)
    {
        if (colorType is not (2 or 3 or 6))
        {
            message = "PLTE is not permitted for this PNG color type.";
            return false;
        }

        if (paletteData.Length is < 3 or > 768 || paletteData.Length % 3 != 0)
        {
            message = "The PNG palette length must contain 1 to 256 RGB entries.";
            return false;
        }

        var entries = paletteData.Length / 3;
        if (colorType == 3 && entries > (1 << bitDepth))
        {
            message = "The indexed PNG palette contains more entries than its bit depth allows.";
            return false;
        }

        message = "PNG palette is valid.";
        return true;
    }

    private static bool IsSupportedBitDepth(byte bitDepth, byte colorType) =>
        colorType switch
        {
            0 => bitDepth is 1 or 2 or 4 or 8 or 16,
            2 => bitDepth is 8 or 16,
            3 => bitDepth is 1 or 2 or 4 or 8,
            4 => bitDepth is 8 or 16,
            6 => bitDepth is 8 or 16,
            _ => false
        };
}

internal sealed class PhoneScreenshotPngChunkSequence
{
    private bool _hasHeader;
    private bool _hasPalette;
    private bool _hasImageData;
    private bool _imageDataSequenceClosed;
    private bool _hasEnd;
    private byte _bitDepth;
    private byte _colorType;

    public int Width { get; private set; }

    public int Height { get; private set; }

    public bool IsComplete => _hasHeader && _hasImageData && _hasEnd;

    public bool TryAcceptChunk(
        ReadOnlySpan<byte> chunkType,
        ReadOnlySpan<byte> chunkData,
        int maximumDimension,
        long maximumPixels,
        out string message)
    {
        if (!PhoneScreenshotPngChunkPolicy.IsValidChunkType(chunkType))
        {
            message = "The PNG contains an invalid chunk type.";
            return false;
        }

        if (_hasEnd)
        {
            message = "The PNG contains data after its IEND chunk.";
            return false;
        }

        if (!_hasHeader)
        {
            if (!chunkType.SequenceEqual("IHDR"u8))
            {
                message = "The PNG IHDR chunk must be first.";
                return false;
            }

            if (!PhoneScreenshotPngChunkPolicy.TryValidateHeader(
                    chunkData,
                    maximumDimension,
                    maximumPixels,
                    out var width,
                    out var height,
                    out var bitDepth,
                    out var colorType,
                    out message))
            {
                return false;
            }

            Width = width;
            Height = height;
            _bitDepth = bitDepth;
            _colorType = colorType;
            _hasHeader = true;
            return true;
        }

        if (chunkType.SequenceEqual("IHDR"u8))
        {
            message = "The PNG contains more than one IHDR chunk.";
            return false;
        }

        if (chunkType.SequenceEqual("PLTE"u8))
        {
            if (_hasPalette || _hasImageData)
            {
                message = "The PNG palette is duplicated or appears after image data.";
                return false;
            }

            if (!PhoneScreenshotPngChunkPolicy.TryValidatePalette(
                    chunkData, _bitDepth, _colorType, out message))
            {
                return false;
            }

            _hasPalette = true;
            return true;
        }

        if (chunkType.SequenceEqual("IDAT"u8))
        {
            if (_imageDataSequenceClosed)
            {
                message = "PNG IDAT chunks must appear in one consecutive sequence.";
                return false;
            }

            if (_colorType == 3 && !_hasPalette)
            {
                message = "An indexed-color PNG must contain PLTE before its IDAT chunks.";
                return false;
            }

            _hasImageData = true;
            message = "PNG image-data chunk order is valid.";
            return true;
        }

        if (chunkType.SequenceEqual("IEND"u8))
        {
            _imageDataSequenceClosed = true;
            if (chunkData.Length != 0 || !_hasImageData)
            {
                message = "The PNG IEND chunk is invalid or image data is missing.";
                return false;
            }

            _hasEnd = true;
            message = "PNG end chunk is valid.";
            return true;
        }

        if (PhoneScreenshotPngChunkPolicy.IsCriticalChunk(chunkType)
            && !PhoneScreenshotPngChunkPolicy.IsKnownCriticalChunk(chunkType))
        {
            message = "The PNG contains an unsupported critical chunk.";
            return false;
        }

        if (_hasImageData)
        {
            _imageDataSequenceClosed = true;
        }

        message = "PNG ancillary chunk order is valid.";
        return true;
    }
}
