using System.IO;
using System.Text.RegularExpressions;

namespace Mark33.Windows.App.Services;

internal static class PhoneFileTransferPolicy
{
    public const string RemoteDownloadDirectory = "/sdcard/Download";
    public const long MaximumTransferBytes = 512L * 1024 * 1024;
    public const int MaximumListedFiles = 500;

    private static readonly Regex SafeFileNamePattern = new(
        "^[A-Za-z0-9][A-Za-z0-9._-]{0,119}$",
        RegexOptions.CultureInvariant | RegexOptions.Compiled);

    private static readonly HashSet<string> WindowsReservedNames = new(
        ["CON", "PRN", "AUX", "NUL", "COM1", "COM2", "COM3", "COM4", "COM5",
         "COM6", "COM7", "COM8", "COM9", "LPT1", "LPT2", "LPT3", "LPT4",
         "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"],
        StringComparer.OrdinalIgnoreCase);

    public static bool IsSafeFileName(string? fileName)
    {
        if (string.IsNullOrWhiteSpace(fileName)
            || !SafeFileNamePattern.IsMatch(fileName)
            || fileName is "." or ".."
            || fileName.EndsWith(".", StringComparison.Ordinal)
            || fileName.EndsWith(" ", StringComparison.Ordinal))
        {
            return false;
        }

        var stem = fileName.Split('.')[0];
        return !WindowsReservedNames.Contains(stem)
            && string.Equals(Path.GetFileName(fileName), fileName, StringComparison.Ordinal);
    }

    public static string BuildTemporaryRemotePath() =>
        $"{RemoteDownloadDirectory}/.mark33-{Guid.NewGuid():N}.part";

    public static string BuildRemotePath(string fileName)
    {
        if (!IsSafeFileName(fileName))
        {
            throw new ArgumentException("The phone filename is not allowed.", nameof(fileName));
        }

        return $"{RemoteDownloadDirectory}/{fileName}";
    }

    public static IReadOnlyList<PhoneDownloadFile> ParseDownloadListing(string output)
    {
        ArgumentNullException.ThrowIfNull(output);
        var files = new List<PhoneDownloadFile>();
        var seen = new HashSet<string>(StringComparer.Ordinal);

        foreach (var rawLine in output.Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries))
        {
            var entry = rawLine.Trim();
            if (entry.Length == 0 || entry.StartsWith("ls:", StringComparison.OrdinalIgnoreCase))
            {
                continue;
            }

            // Toybox ls -F marks directories, symlinks, FIFOs and sockets. Only plain
            // files are offered; executable regular files use a trailing '*' marker.
            if (entry.EndsWith("/", StringComparison.Ordinal)
                || entry.EndsWith("@", StringComparison.Ordinal)
                || entry.EndsWith("|", StringComparison.Ordinal)
                || entry.EndsWith("=", StringComparison.Ordinal))
            {
                continue;
            }

            if (entry.EndsWith("*", StringComparison.Ordinal))
            {
                entry = entry[..^1];
            }

            if (!IsSafeFileName(entry) || !seen.Add(entry))
            {
                continue;
            }

            files.Add(new PhoneDownloadFile(entry));
            if (files.Count >= MaximumListedFiles)
            {
                break;
            }
        }

        return files;
    }

    public static bool TryParseRemoteFileSize(string? output, out long size)
    {
        size = 0;
        if (string.IsNullOrWhiteSpace(output))
        {
            return false;
        }

        var candidate = output.Trim();
        return long.TryParse(candidate, System.Globalization.NumberStyles.None,
            System.Globalization.CultureInfo.InvariantCulture, out size)
            && size >= 0
            && size <= MaximumTransferBytes;
    }

    public static bool TryValidateLocalSource(
        string? path,
        out string fullPath,
        out long length,
        out string message)
    {
        fullPath = string.Empty;
        length = 0;
        if (string.IsNullOrWhiteSpace(path))
        {
            message = "Choose a file first.";
            return false;
        }

        try
        {
            fullPath = Path.GetFullPath(path);
            var info = new FileInfo(fullPath);
            if (!info.Exists || (info.Attributes & FileAttributes.Directory) != 0)
            {
                message = "The selected file does not exist or is not a regular file.";
                return false;
            }

            if (info.Length > MaximumTransferBytes)
            {
                message = "Files larger than 512 MiB are not allowed in this transfer.";
                return false;
            }

            length = info.Length;
            message = "File is ready to transfer.";
            return true;
        }
        catch (Exception exception) when (
            exception is IOException or UnauthorizedAccessException or ArgumentException
                or NotSupportedException or System.Security.SecurityException)
        {
            message = "The selected local file path could not be validated.";
            return false;
        }
    }

    public static bool TryValidateDestination(
        string? path,
        out string fullPath,
        out string message)
    {
        fullPath = string.Empty;
        if (string.IsNullOrWhiteSpace(path))
        {
            message = "Choose a destination filename first.";
            return false;
        }

        try
        {
            fullPath = Path.GetFullPath(path);
            var directory = Path.GetDirectoryName(fullPath);
            if (string.IsNullOrWhiteSpace(directory) || !Directory.Exists(directory))
            {
                message = "The destination folder does not exist.";
                return false;
            }

            if (File.Exists(fullPath) || Directory.Exists(fullPath))
            {
                message = "The destination already exists. MARK 33 will not overwrite it.";
                return false;
            }

            var destinationName = Path.GetFileName(fullPath);
            if (!IsSafeFileName(destinationName))
            {
                message = "Choose a simple filename using letters, numbers, dot, dash or underscore.";
                return false;
            }

            message = "Destination is ready.";
            return true;
        }
        catch (Exception exception) when (
            exception is IOException or UnauthorizedAccessException or ArgumentException
                or NotSupportedException or System.Security.SecurityException)
        {
            message = "The destination path could not be validated.";
            return false;
        }
    }
}
