using System.Diagnostics;
using System.IO;
using System.Text.RegularExpressions;

namespace Mark33.Windows.App.Services;

internal static class PhoneScreenshotAdbProcessPolicy
{
    private static readonly Regex DeviceSerialPattern = new(
        @"^[A-Za-z0-9._:-]{1,128}$",
        RegexOptions.CultureInvariant | RegexOptions.Compiled);

    public static ProcessStartInfo CreateStartInfo(
        string adbPath,
        string workingDirectory,
        string serial)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(adbPath);
        ArgumentException.ThrowIfNullOrWhiteSpace(workingDirectory);

        if (!DeviceSerialPattern.IsMatch(serial))
        {
            throw new ArgumentException(
                "The selected device identifier is invalid.",
                nameof(serial));
        }

        var startInfo = new ProcessStartInfo
        {
            FileName = adbPath,
            WorkingDirectory = workingDirectory,
            UseShellExecute = false,
            CreateNoWindow = true,
            RedirectStandardOutput = true,
            RedirectStandardError = true
        };

        startInfo.ArgumentList.Add("-s");
        startInfo.ArgumentList.Add(serial);
        startInfo.ArgumentList.Add("exec-out");
        startInfo.ArgumentList.Add("screencap");
        startInfo.ArgumentList.Add("-p");
        return startInfo;
    }

    public static async Task<byte[]> ReadBoundedBinaryAsync(
        Stream stream,
        int maximumBytes,
        CancellationToken cancellationToken)
    {
        ArgumentNullException.ThrowIfNull(stream);
        ArgumentOutOfRangeException.ThrowIfNegativeOrZero(maximumBytes);

        using var output = new MemoryStream(capacity: Math.Min(maximumBytes, 256 * 1024));
        var buffer = new byte[64 * 1024];
        var exceededLimit = false;

        while (true)
        {
            var count = await stream.ReadAsync(buffer.AsMemory(), cancellationToken)
                .ConfigureAwait(false);
            if (count == 0)
            {
                break;
            }

            if (!exceededLimit && output.Length + count <= maximumBytes)
            {
                output.Write(buffer, 0, count);
            }
            else
            {
                // Keep draining the redirected pipe through EOF without retaining extra bytes.
                exceededLimit = true;
            }
        }

        if (exceededLimit)
        {
            throw new InvalidDataException(
                "The screenshot exceeded the configured binary output limit.");
        }

        return output.ToArray();
    }
}
