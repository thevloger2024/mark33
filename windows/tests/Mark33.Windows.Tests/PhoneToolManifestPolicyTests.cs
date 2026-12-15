using System.IO;
using System.Security.Cryptography;
using System.Text.Json;
using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneToolManifestPolicyTests
{
    public static async Task AcceptsCompletePinnedPackageInventory()
    {
        using var fixture = await PackageFixture.CreateAsync();
        var verified = await PhoneToolManifestPolicy.VerifyAsync(fixture.DirectoryPath);
        Assert(verified.DirectoryPath == Path.GetFullPath(fixture.DirectoryPath),
            "Verified package directory changed.");
        Assert(File.Exists(verified.AdbPath) && File.Exists(verified.ScrcpyPath),
            "Verified package must expose both pinned executables.");
    }

    public static async Task RejectsUnexpectedUnlistedFiles()
    {
        using var fixture = await PackageFixture.CreateAsync();
        await File.WriteAllTextAsync(Path.Combine(fixture.DirectoryPath, "unlisted.dll"), "not in manifest");
        await AssertThrowsAsync<InvalidDataException>(
            () => PhoneToolManifestPolicy.VerifyAsync(fixture.DirectoryPath),
            "A package file not covered by the manifest must be rejected.");
    }

    public static async Task RejectsMissingFilesAndChangedHashes()
    {
        using var missing = await PackageFixture.CreateAsync();
        File.Delete(Path.Combine(missing.DirectoryPath, "readme.txt"));
        await AssertThrowsAsync<FileNotFoundException>(
            () => PhoneToolManifestPolicy.VerifyAsync(missing.DirectoryPath),
            "A manifest file that is missing from disk must be rejected.");

        using var tampered = await PackageFixture.CreateAsync();
        await File.WriteAllTextAsync(Path.Combine(tampered.DirectoryPath, "readme.txt"), "modified");
        await AssertThrowsAsync<InvalidDataException>(
            () => PhoneToolManifestPolicy.VerifyAsync(tampered.DirectoryPath),
            "A file whose bytes no longer match its manifest hash must be rejected.");
    }

    public static async Task RejectsTraversalAndDuplicatePaths()
    {
        using var traversal = await PackageFixture.CreateAsync();
        await traversal.WriteManifestAsync("../escape.txt", traversal.ReadmeHash);
        await AssertThrowsAsync<InvalidDataException>(
            () => PhoneToolManifestPolicy.VerifyAsync(traversal.DirectoryPath),
            "Parent traversal paths must be rejected.");

        using var duplicate = await PackageFixture.CreateAsync();
        await duplicate.WriteDuplicateManifestAsync();
        await AssertThrowsAsync<InvalidDataException>(
            () => PhoneToolManifestPolicy.VerifyAsync(duplicate.DirectoryPath),
            "Duplicate inventory entries must be rejected.");
    }

    public static async Task RejectsUnpinnedArchiveAndInvalidHashes()
    {
        using var wrongArchive = await PackageFixture.CreateAsync();
        await wrongArchive.WriteManifestAsync(
            wrongArchive.ReadmePath, wrongArchive.ReadmeHash, archiveHash: new string('0', 64));
        await AssertThrowsAsync<InvalidDataException>(
            () => PhoneToolManifestPolicy.VerifyAsync(wrongArchive.DirectoryPath),
            "A non-pinned official archive hash must be rejected.");

        using var malformedHash = await PackageFixture.CreateAsync();
        await malformedHash.WriteManifestAsync(malformedHash.ReadmePath, "not-a-sha256");
        await AssertThrowsAsync<InvalidDataException>(
            () => PhoneToolManifestPolicy.VerifyAsync(malformedHash.DirectoryPath),
            "A malformed SHA-256 digest must be rejected.");
    }

    public static async Task RejectsMissingRequiredExecutables()
    {
        using var fixture = await PackageFixture.CreateAsync();
        await fixture.WriteManifestAsync(fixture.ReadmePath, fixture.ReadmeHash, includeAdb: false);
        await AssertThrowsAsync<InvalidDataException>(
            () => PhoneToolManifestPolicy.VerifyAsync(fixture.DirectoryPath),
            "The manifest must explicitly cover adb.exe and scrcpy.exe.");
    }

    public static async Task RejectsPackageReparsePoints()
    {
        using var fixture = await PackageFixture.CreateAsync();
        var link = Path.Combine(fixture.DirectoryPath, "linked.txt");
        try
        {
            File.CreateSymbolicLink(link, fixture.ReadmePath);
        }
        catch (Exception exception) when (
            exception is UnauthorizedAccessException or IOException or PlatformNotSupportedException)
        {
            return;
        }

        await AssertThrowsAsync<InvalidDataException>(
            () => PhoneToolManifestPolicy.VerifyAsync(fixture.DirectoryPath),
            "Reparse points must not be accepted as package inventory entries.");
    }

    private static async Task AssertThrowsAsync<TException>(Func<Task> action, string message)
        where TException : Exception
    {
        try
        {
            await action();
        }
        catch (TException)
        {
            return;
        }

        throw new InvalidOperationException(message);
    }

    private static void Assert(bool condition, string message)
    {
        if (!condition)
        {
            throw new InvalidOperationException(message);
        }
    }

    private sealed class PackageFixture : IDisposable
    {
        private PackageFixture(string directoryPath)
        {
            DirectoryPath = directoryPath;
            ReadmePath = Path.Combine(directoryPath, "readme.txt");
        }

        public string DirectoryPath { get; }
        public string ReadmePath { get; }
        public string ReadmeHash { get; private set; } = string.Empty;

        public static async Task<PackageFixture> CreateAsync()
        {
            var directory = Path.Combine(
                Path.GetTempPath(),
                $"mark33-tool-manifest-test-{Guid.NewGuid():N}");
            Directory.CreateDirectory(directory);
            var fixture = new PackageFixture(directory);
            await File.WriteAllTextAsync(Path.Combine(directory, "adb.exe"), "fake-adb-binary");
            await File.WriteAllTextAsync(Path.Combine(directory, "scrcpy.exe"), "fake-scrcpy-binary");
            await File.WriteAllTextAsync(fixture.ReadmePath, "pinned tool notice");
            fixture.ReadmeHash = await HashFileAsync(fixture.ReadmePath);
            await fixture.WriteManifestAsync(fixture.ReadmePath, fixture.ReadmeHash);
            return fixture;
        }

        public async Task WriteManifestAsync(
            string relativePath,
            string hash,
            string? archiveHash = null,
            bool includeAdb = true)
        {
            var adbHash = await HashFileAsync(Path.Combine(DirectoryPath, "adb.exe"));
            var scrcpyHash = await HashFileAsync(Path.Combine(DirectoryPath, "scrcpy.exe"));
            var files = new List<object>();
            if (includeAdb)
            {
                files.Add(new { path = "adb.exe", sha256 = adbHash });
            }

            files.Add(new { path = "scrcpy.exe", sha256 = scrcpyHash });
            files.Add(new { path = relativePath, sha256 = hash });

            await WriteJsonAsync(new
            {
                version = PhoneToolManifestPolicy.PinnedVersion,
                archiveUrl = PhoneToolManifestPolicy.PinnedArchiveUrl,
                archiveSha256 = archiveHash ?? PhoneToolManifestPolicy.PinnedArchiveSha256,
                adbSha256 = adbHash,
                scrcpySha256 = scrcpyHash,
                files
            });
        }

        public async Task WriteDuplicateManifestAsync()
        {
            var adbHash = await HashFileAsync(Path.Combine(DirectoryPath, "adb.exe"));
            var scrcpyHash = await HashFileAsync(Path.Combine(DirectoryPath, "scrcpy.exe"));
            var files = new[]
            {
                new { path = "adb.exe", sha256 = adbHash },
                new { path = "scrcpy.exe", sha256 = scrcpyHash },
                new { path = "readme.txt", sha256 = ReadmeHash },
                new { path = "ADB.EXE", sha256 = adbHash }
            };
            await WriteJsonAsync(new
            {
                version = PhoneToolManifestPolicy.PinnedVersion,
                archiveUrl = PhoneToolManifestPolicy.PinnedArchiveUrl,
                archiveSha256 = PhoneToolManifestPolicy.PinnedArchiveSha256,
                adbSha256 = adbHash,
                scrcpySha256 = scrcpyHash,
                files
            });
        }

        private Task WriteJsonAsync<T>(T value) =>
            File.WriteAllTextAsync(
                Path.Combine(DirectoryPath, "tool-manifest.json"),
                JsonSerializer.Serialize(value));

        private static async Task<string> HashFileAsync(string path)
        {
            await using var stream = File.OpenRead(path);
            return Convert.ToHexString(await SHA256.HashDataAsync(stream));
        }

        public void Dispose()
        {
            try
            {
                Directory.Delete(DirectoryPath, recursive: true);
            }
            catch (IOException) { }
            catch (UnauthorizedAccessException) { }
        }
    }
}
