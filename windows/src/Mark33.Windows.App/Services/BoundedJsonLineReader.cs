using System.IO;
using System.Text;

namespace Mark33.Windows.App.Services;

/// <summary>
/// Reads bounded UTF-8 JSON Lines from a child-process stream.
/// The only growing allocation is capped at MaximumLineBytes plus one byte for CRLF handling.
/// </summary>
internal sealed class BoundedJsonLineReader
{
    internal const int MaximumLineBytes = 64 * 1024;

    private static readonly UTF8Encoding StrictUtf8 = new(
        encoderShouldEmitUTF8Identifier: false,
        throwOnInvalidBytes: true);

    private readonly Stream _stream;
    private readonly byte[] _readBuffer = new byte[4096];
    private int _readOffset;
    private int _readCount;

    internal BoundedJsonLineReader(Stream stream)
    {
        _stream = stream ?? throw new ArgumentNullException(nameof(stream));
        if (!stream.CanRead)
        {
            throw new ArgumentException("The IPC stream must be readable.", nameof(stream));
        }
    }

    internal async ValueTask<string?> ReadLineAsync(CancellationToken cancellationToken = default)
    {
        // The extra byte is reserved only for a CR immediately before LF.
        var lineBuffer = new byte[MaximumLineBytes + 1];
        var lineLength = 0;

        while (true)
        {
            if (_readOffset >= _readCount)
            {
                _readCount = await _stream.ReadAsync(_readBuffer.AsMemory(), cancellationToken)
                    .ConfigureAwait(false);
                _readOffset = 0;

                if (_readCount == 0)
                {
                    if (lineLength == 0)
                    {
                        return null;
                    }

                    return DecodeLine(lineBuffer, lineLength);
                }
            }

            var current = _readBuffer[_readOffset++];

            if (current == (byte)'\n')
            {
                if (lineLength > 0 && lineBuffer[lineLength - 1] == (byte)'\r')
                {
                    lineLength--;
                }

                return DecodeLine(lineBuffer, lineLength);
            }

            if (lineLength == MaximumLineBytes)
            {
                if (current == (byte)'\r')
                {
                    lineBuffer[lineLength++] = current;
                    continue;
                }

                throw new CoreProtocolException(
                    $"The core response exceeded the {MaximumLineBytes}-byte UTF-8 line limit.");
            }

            if (lineLength > MaximumLineBytes)
            {
                throw new CoreProtocolException(
                    $"The core response exceeded the {MaximumLineBytes}-byte UTF-8 line limit.");
            }

            lineBuffer[lineLength++] = current;
        }
    }

    private static string DecodeLine(byte[] bytes, int length)
    {
        if (length > MaximumLineBytes)
        {
            throw new CoreProtocolException(
                $"The core response exceeded the {MaximumLineBytes}-byte UTF-8 line limit.");
        }

        try
        {
            return StrictUtf8.GetString(bytes, 0, length);
        }
        catch (DecoderFallbackException exception)
        {
            throw new CoreProtocolException("The core response contained invalid UTF-8.", exception);
        }
    }
}

internal sealed class CoreProtocolException : IOException
{
    internal CoreProtocolException(string message) : base(message)
    {
    }

    internal CoreProtocolException(string message, Exception innerException) : base(message, innerException)
    {
    }
}
