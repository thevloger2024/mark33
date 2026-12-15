using System.IO;
using System.Security.Cryptography;
using System.Text.Json;
using System.Text.RegularExpressions;

namespace Mark33.Windows.App.Services;

internal sealed record VerifiedPhoneToolBundle(
    string DirectoryPath,
    string AdbPath,
    string ScrcpyPath);

internal static class PhoneToolManifestPolicy
{
    public const string PinnedVersion = "5.1";
    public const string PinnedArchiveUrl =
        "https://github.com/Genymobile/scrcpy/releases/download/v5.1/scrcpy-win64-v5.1.zip";
    public const string PinnedArchiveSha256 =
        "c605b06a5875f54dcceecc499dcee0eca0e3102ecfacf738660c12dbcbdc78d4";
    public const int MaximumManifestFiles = 128;
    private const string ManifestFileName = "tool-manifest.json";

    private static readonly Regex Sha256Pattern = new(
        "^[A-Fa-f0-9]{64}$",
        RegexOptions.CultureInvariant | RegexOptions.Compiled);

    public static async Task<VerifiedPhoneToolBundle> VerifyAsync(
        string directoryPath,
        CancellationToken cancellationToken = default)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(directoryPath);
        cancellationToken.ThrowIfCancellationRequested();

        var directory = Path.GetFullPath(directoryPath);
        if (!Directory.Exists(directory))
        {
            throw new DirectoryNotFoundException(
                "The verified ADB/scrcpy package directory is missing.");
        }

        var rootAttributes = File.GetAttributes(directory);
        if ((rootAttributes & FileAttributes.ReparsePoint) != 0)
        {
            throw new InvalidDataException("The tool package directory cannot be a reparse point.");
        }

        var rootPrefix = Path.TrimEndingDirectorySeparator(directory) + Path.DirectorySeparatorChar;
        var manifestPath = Path.Combine(directory, ManifestFileName);
        var manifestAttributes = File.GetAttributes(manifestPath);
        if ((manifestAttributes & (FileAttributes.Directory | FileAttributes.ReparsePoint)) != 0)
        {
            throw new InvalidDataException("The tool manifest must be a regular package file.");
        }

        await using var manifestStream = new FileStream(
            manifestPath,
            FileMode.Open,
            FileAccess.Read,
            FileShare.Read,
            bufferSize: 16 * 1024,
            options: FileOptions.Asynchronous | FileOptions.SequentialScan);
        using var manifest = await JsonDocument.ParseAsync(
            manifestStream,
            new JsonDocumentOptions { MaxDepth = 12 },
            cancellationToken).ConfigureAwait(false);

        var root = manifest.RootElement;
        var version = ReadRequiredString(root, "version");
        var archiveUrl = ReadRequiredString(root, "archiveUrl");
        var archiveHash = ReadRequiredSha256(root, "archiveSha256");
        var adbHash = ReadRequiredSha256(root, "adbSha256");
        var scrcpyHash = ReadRequiredSha256(root, "scrcpySha256");

        if (!string.Equals(version, PinnedVersion, StringComparison.Ordinal)
            || !string.Equals(archiveUrl, PinnedArchiveUrl, StringComparison.Ordinal)
            || !string.Equals(archiveHash, PinnedArchiveSha256, StringComparison.OrdinalIgnoreCase))
        {
            throw new InvalidDataException(
                "The bundled tool manifest does not match the pinned official release.");
        }

        if (!root.TryGetProperty("files", out var fileList)
            || fileList.ValueKind != JsonValueKind.Array
            || fileList.GetArrayLength() is < 2 or > MaximumManifestFiles)
        {
            throw new InvalidDataException(
                "The bundled file-integrity list is missing or outside its bounds.");
        }

        var expectedFiles = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var expectedHashes = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);

        foreach (var file in fileList.EnumerateArray())
        {
            cancellationToken.ThrowIfCancellationRequested();
            var relativePath = ReadRequiredString(file, "path");
            var expectedHash = ReadRequiredSha256(file, "sha256");
            ValidateRelativePath(relativePath);

            if (!expectedFiles.Add(relativePath))
            {
                throw new InvalidDataException(
                    "The tool manifest contains a duplicate file path.");
            }

            var fullPath = Path.GetFullPath(Path.Combine(
                directory,
                relativePath.Replace('/', Path.DirectorySeparatorChar)));
            if (!fullPath.StartsWith(rootPrefix, StringComparison.OrdinalIgnoreCase))
            {
                throw new InvalidDataException(
                    "A bundled tool file resolves outside its package directory.");
            }

            var attributes = File.GetAttributes(fullPath);
            if ((attributes & (FileAttributes.Directory | FileAttributes.ReparsePoint)) != 0)
            {
                throw new InvalidDataException(
                    "Every tool manifest entry must identify a regular file.");
            }

            var actualHash = await ComputeSha256Async(fullPath, cancellationToken)
                .ConfigureAwait(false);
            if (!string.Equals(actualHash, expectedHash, StringComparison.OrdinalIgnoreCase))
            {
                throw new InvalidDataException(
                    "A bundled tool dependency failed its integrity check.");
            }

            expectedHashes.Add(relativePath, actualHash);
        }

        if (!expectedHashes.TryGetValue("adb.exe", out var verifiedAdbHash)
            || !expectedHashes.TryGetValue("scrcpy.exe", out var verifiedScrcpyHash)
            || !string.Equals(verifiedAdbHash, adbHash, StringComparison.OrdinalIgnoreCase)
            || !string.Equals(verifiedScrcpyHash, scrcpyHash, StringComparison.OrdinalIgnoreCase))
        {
            throw new InvalidDataException(
                "The integrity list does not correctly cover both required executables.");
        }

        var actualFiles = EnumeratePackageFiles(directory, rootPrefix, cancellationToken);
        if (!expectedFiles.SetEquals(actualFiles))
        {
            throw new InvalidDataException(
                "The package contains missing or unlisted files outside the verified manifest.");
        }

        return new VerifiedPhoneToolBundle(
            directory,
            Path.Combine(directory, "adb.exe"),
            Path.Combine(directory, "scrcpy.exe"));
    }

    private static HashSet<string> EnumeratePackageFiles(
        string directory,
        string rootPrefix,
        CancellationToken cancellationToken)
    {
        var files = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var pendingDirectories = new Stack<string>();
        pendingDirectories.Push(directory);

        while (pendingDirectories.Count > 0)
        {
            cancellationToken.ThrowIfCancellationRequested();
            var currentDirectory = pendingDirectories.Pop();

            foreach (var entry in Directory.EnumerateFileSystemEntries(currentDirectory))
            {
                cancellationToken.ThrowIfCancellationRequested();
                var attributes = File.GetAttributes(entry);
                if ((attributes & FileAttributes.ReparsePoint) != 0)
                {
                    throw new InvalidDataException(
                        "Reparse points are not allowed inside the verified tool package.");
                }

                if ((attributes & FileAttributes.Directory) != 0)
                {
                    pendingDirectories.Push(entry);
                    continue;
                }

                var relativePath = Path.GetRelativePath(directory, entry)
                    .Replace(Path.DirectorySeparatorChar, '/');
                if (string.Equals(relativePath, ManifestFileName, StringComparison.OrdinalIgnoreCase))
                {
                    continue;
                }

                if (!entry.StartsWith(rootPrefix, StringComparison.OrdinalIgnoreCase)
                    || !files.Add(relativePath)
                    || files.Count > MaximumManifestFiles)
                {
                    throw new InvalidDataException(
                        "The tool package file inventory is unsafe, duplicated or too large.");
                }
            }
        }

        return files;
    }

    private static void ValidateRelativePath(string relativePath)
    {
        if (relativePath.Length is 0 or > 240
            || Path.IsPathRooted(relativePath)
            || relativePath.Contains('\\')
            || relativePath.Contains(':')
            || relativePath.StartsWith("/", StringComparison.Ordinal)
            || relativePath.EndsWith("/", StringComparison.Ordinal))
        {
            throw new InvalidDataException(
                "The tool manifest contains an invalid relative file path.");
        }

        var segments = relativePath.Split('/');
        if (segments.Any(segment =>
                segment.Length == 0
                || segment is "." or ".."
                || segment.IndexOfAny(Path.GetInvalidFileNameChars()) >= 0))
        {
            throw new InvalidDataException(
                "The tool manifest contains an unsafe relative path segment.");
        }
    }

    private static string ReadRequiredString(JsonElement root, string name)
    {
        if (root.ValueKind != JsonValueKind.Object
            || !root.TryGetProperty(name, out var value)
            || value.ValueKind != JsonValueKind.String
            || string.IsNullOrWhiteSpace(value.GetString()))
        {
            throw new InvalidDataException(
                "The bundled tool manifest is incomplete.");
        }

        return value.GetString()!;
    }

    private static string ReadRequiredSha256(JsonElement root, string name)
    {
        var value = ReadRequiredString(root, name);
        if (!Sha256Pattern.IsMatch(value))
        {
            throw new InvalidDataException(
                "The bundled tool manifest contains an invalid SHA-256 value.");
        }

        return value;
    }

    private static async Task<string> ComputeSha256Async(
        string path,
        CancellationToken cancellationToken)
    {
        await using var stream = new FileStream(
            path,
            FileMode.Open,
            FileAccess.Read,
            FileShare.Read,
            bufferSize: 64 * 1024,
            options: FileOptions.Asynchronous | FileOptions.SequentialScan);
        var digest = await SHA256.HashDataAsync(stream, cancellationToken).ConfigureAwait(false);
        return Convert.ToHexString(digest);
    }
}
