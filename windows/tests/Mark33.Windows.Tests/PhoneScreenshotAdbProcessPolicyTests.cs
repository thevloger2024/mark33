using System.IO;
using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneScreenshotAdbProcessPolicyTests
{
    public static Task BuildsExactAdbScreenshotInvocation()
    {
        const string serial = "ZX8-1:device_02";
        var startInfo = PhoneScreenshotAdbProcessPolicy.CreateStartInfo(
            @"C:\tools\adb.exe",
            @"C:\tools",
            serial);

        Assert(startInfo.FileName == @"C:\tools\adb.exe", "ADB executable path changed.");
        Assert(startInfo.WorkingDirectory == @"C:\tools", "Verified tools directory changed.");
        Assert(!startInfo.UseShellExecute, "Shell execution must remain disabled.");
        Assert(startInfo.CreateNoWindow, "ADB screenshot process must not open a window.");
        Assert(startInfo.RedirectStandardOutput, "PNG stdout must be redirected.");
        Assert(startInfo.RedirectStandardError, "ADB stderr must be redirected.");
        Assert(!startInfo.RedirectStandardInput, "ADB stdin must not be exposed.");

        var expected = new[] { "-s", serial, "exec-out", "screencap", "-p" };
        Assert(startInfo.ArgumentList.SequenceEqual(expected),
            "The ADB screenshot argument vector must remain exact.");
        return Task.CompletedTask;
    }

    public static Task RejectsUnsafeDeviceSerials()
    {
        foreach (var serial in new[] { "serial;whoami", "serial with spaces", "bad\nserial", string.Empty })
        {
            var rejected = false;
            try
            {
                _ = PhoneScreenshotAdbProcessPolicy.CreateStartInfo(
                    @"C:\tools\adb.exe", @"C:\tools", serial);
            }
            catch (ArgumentException)
            {
                rejected = true;
            }

            Assert(rejected, $"Unsafe serial should be rejected: {serial}");
        }

        return Task.CompletedTask;
    }

    public static async Task ReadsMultiChunkDataAtExactLimit()
    {
        var expected = Enumerable.Range(0, 140_000)
            .Select(index => (byte)(index % 251))
            .ToArray();
        using var stream = new ChunkedMemoryStream(expected, maximumChunkSize: 7919);

        var actual = await PhoneScreenshotAdbProcessPolicy.ReadBoundedBinaryAsync(
            stream, expected.Length, CancellationToken.None);

        Assert(actual.SequenceEqual(expected), "Bounded multi-chunk output changed its bytes.");
        Assert(stream.Position == expected.Length, "The full stream was not read.");
    }

    public static async Task DrainsAndRejectsOversizedOutput()
    {
        var input = Enumerable.Range(0, 513)
            .Select(index => (byte)(index % 239))
            .ToArray();
        using var stream = new ChunkedMemoryStream(input, maximumChunkSize: 17);

        var rejected = false;
        try
        {
            _ = await PhoneScreenshotAdbProcessPolicy.ReadBoundedBinaryAsync(
                stream, maximumBytes: 90, CancellationToken.None);
        }
        catch (InvalidDataException)
        {
            rejected = true;
        }

        Assert(rejected, "Oversized binary output must be rejected.");
        Assert(stream.Position == input.Length,
            "The oversized redirected stream must be drained through EOF.");
    }

    public static async Task HonorsCancellationAndValidatesLimit()
    {
        using var stream = new ChunkedMemoryStream(new byte[] { 1, 2, 3 }, maximumChunkSize: 2);
        using var cancellation = new CancellationTokenSource();
        cancellation.Cancel();

        var cancelled = false;
        try
        {
            _ = await PhoneScreenshotAdbProcessPolicy.ReadBoundedBinaryAsync(
                stream, maximumBytes: 3, cancellation.Token);
        }
        catch (OperationCanceledException)
        {
            cancelled = true;
        }

        Assert(cancelled, "A pre-cancelled binary read must propagate cancellation.");

        var invalidLimitRejected = false;
        try
        {
            _ = await PhoneScreenshotAdbProcessPolicy.ReadBoundedBinaryAsync(
                new MemoryStream(), maximumBytes: 0, CancellationToken.None);
        }
        catch (ArgumentOutOfRangeException)
        {
            invalidLimitRejected = true;
        }

        Assert(invalidLimitRejected, "A non-positive byte limit must be rejected.");
    }

    private static void Assert(bool condition, string message)
    {
        if (!condition)
        {
            throw new InvalidOperationException(message);
        }
    }

    private sealed class ChunkedMemoryStream : MemoryStream
    {
        private readonly int _maximumChunkSize;

        public ChunkedMemoryStream(byte[] bytes, int maximumChunkSize)
            : base(bytes, writable: false)
        {
            _maximumChunkSize = maximumChunkSize;
        }

        public override ValueTask<int> ReadAsync(
            Memory<byte> buffer,
            CancellationToken cancellationToken = default)
        {
            var boundedBuffer = buffer[..Math.Min(buffer.Length, _maximumChunkSize)];
            return base.ReadAsync(boundedBuffer, cancellationToken);
        }
    }
}
