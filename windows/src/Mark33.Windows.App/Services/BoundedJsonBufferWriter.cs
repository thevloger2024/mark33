using System.Buffers;

namespace Mark33.Windows.App.Services;

/// <summary>
/// A fixed-capacity IBufferWriter for JSON serialization. A small fixed scratch
/// allowance satisfies serializer size hints; WrittenMemory enforces the exact
/// on-wire limit before the bytes can be written to the child process.
/// </summary>
internal sealed class BoundedJsonBufferWriter : IBufferWriter<byte>
{
    private const int SerializerScratchBytes = 4096;

    private readonly byte[] _buffer;
    private readonly int _maximumCapacity;
    private int _written;

    internal BoundedJsonBufferWriter(int maximumCapacity)
    {
        if (maximumCapacity <= 0)
        {
            throw new ArgumentOutOfRangeException(nameof(maximumCapacity));
        }

        _maximumCapacity = maximumCapacity;
        _buffer = new byte[checked(maximumCapacity + SerializerScratchBytes)];
    }

    internal ReadOnlyMemory<byte> WrittenMemory
    {
        get
        {
            if (_written > _maximumCapacity)
            {
                throw new CoreProtocolException(
                    $"The IPC request exceeded the {_maximumCapacity}-byte UTF-8 limit.");
            }

            return _buffer.AsMemory(0, _written);
        }
    }

    public void Advance(int count)
    {
        if (count < 0 || count > _buffer.Length - _written)
        {
            throw new CoreProtocolException("The IPC request exceeded its fixed serialization buffer.");
        }

        _written += count;
    }

    public Memory<byte> GetMemory(int sizeHint = 0)
    {
        EnsureCapacity(sizeHint);
        return _buffer.AsMemory(_written);
    }

    public Span<byte> GetSpan(int sizeHint = 0)
    {
        EnsureCapacity(sizeHint);
        return _buffer.AsSpan(_written);
    }

    private void EnsureCapacity(int sizeHint)
    {
        if (sizeHint < 0)
        {
            throw new ArgumentOutOfRangeException(nameof(sizeHint));
        }

        var requested = Math.Max(sizeHint, 1);
        if (requested > _buffer.Length - _written)
        {
            throw new CoreProtocolException(
                "The IPC request exceeded the fixed serialization buffer.");
        }
    }
}
