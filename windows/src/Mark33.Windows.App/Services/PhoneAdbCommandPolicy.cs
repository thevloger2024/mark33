using System.IO;
using System.Text.RegularExpressions;

namespace Mark33.Windows.App.Services;

internal static class PhoneAdbCommandPolicy
{
    private const string RemoteDownloadsPrefix =
        PhoneFileTransferPolicy.RemoteDownloadDirectory + "/";

    private static readonly Regex TemporaryRemoteNamePattern = new(
        "^\\.mark33-[a-f0-9]{32}\\.part$",
        RegexOptions.CultureInvariant | RegexOptions.Compiled);

    private static readonly Regex TemporaryLocalNamePattern = new(
        "^\\.mark33-[a-f0-9]{32}\\.part$",
        RegexOptions.CultureInvariant | RegexOptions.Compiled);

    private static readonly HashSet<string> PublicBuildProperties = new(
        [
            "ro.product.manufacturer",
            "ro.product.model",
            "ro.build.version.release",
            "ro.build.version.sdk",
            "ro.build.version.security_patch"
        ],
        StringComparer.Ordinal);

    public static bool IsAllowed(IReadOnlyList<string>? arguments)
    {
        if (arguments is null || arguments.Count == 0 || arguments.Any(string.IsNullOrEmpty))
        {
            return false;
        }

        if (IsExact(arguments, "devices", "-l")
            || IsExact(arguments, "shell", "dumpsys", "battery")
            || IsExact(arguments, "shell", "df", "-k", "/sdcard")
            || IsExact(arguments, "exec-out", "screencap", "-p")
            || IsExact(arguments, "shell", "ls", "-1F", PhoneFileTransferPolicy.RemoteDownloadDirectory))
        {
            return true;
        }

        if (arguments.Count == 3
            && arguments[0] == "shell"
            && arguments[1] == "getprop"
            && PublicBuildProperties.Contains(arguments[2]))
        {
            return true;
        }

        if (arguments.Count == 3
            && arguments[0] == "shell"
            && arguments[1] == "sha256sum"
            && IsSafeRemoteTransferPath(arguments[2]))
        {
            return true;
        }

        if (arguments.Count == 5
            && arguments[0] == "shell"
            && arguments[1] == "stat"
            && arguments[2] == "-c"
            && arguments[3] is "%F" or "%s"
            && IsSafeRemoteTransferPath(arguments[4]))
        {
            return true;
        }

        if (arguments.Count == 5
            && arguments[0] == "shell"
            && arguments[1] == "mv"
            && arguments[2] == "-n"
            && IsSafeTemporaryRemotePath(arguments[3])
            && IsSafeNormalRemotePath(arguments[4]))
        {
            return true;
        }

        if (arguments.Count == 4
            && arguments[0] == "shell"
            && arguments[1] == "rm"
            && arguments[2] == "-f"
            && IsSafeTemporaryRemotePath(arguments[3]))
        {
            return true;
        }

        if (arguments.Count == 3
            && arguments[0] == "push"
            && IsFullyQualifiedLocalPath(arguments[1])
            && IsSafeTemporaryRemotePath(arguments[2]))
        {
            return true;
        }

        if (arguments.Count == 3
            && arguments[0] == "pull"
            && IsSafeNormalRemotePath(arguments[1])
            && IsSafeTemporaryLocalPath(arguments[2]))
        {
            return true;
        }

        return false;
    }

    private static bool IsExact(IReadOnlyList<string> actual, params string[] expected) =>
        actual.SequenceEqual(expected, StringComparer.Ordinal);

    private static bool IsSafeRemoteTransferPath(string path) =>
        IsSafeNormalRemotePath(path) || IsSafeTemporaryRemotePath(path);

    private static bool IsSafeNormalRemotePath(string path)
    {
        if (!path.StartsWith(RemoteDownloadsPrefix, StringComparison.Ordinal))
        {
            return false;
        }

        var fileName = path[RemoteDownloadsPrefix.Length..];
        return !fileName.Contains('/')
            && PhoneFileTransferPolicy.IsSafeFileName(fileName);
    }

    private static bool IsSafeTemporaryRemotePath(string path)
    {
        if (!path.StartsWith(RemoteDownloadsPrefix, StringComparison.Ordinal))
        {
            return false;
        }

        var fileName = path[RemoteDownloadsPrefix.Length..];
        return !fileName.Contains('/')
            && TemporaryRemoteNamePattern.IsMatch(fileName);
    }

    private static bool IsFullyQualifiedLocalPath(string path) =>
        Path.IsPathFullyQualified(path)
        && !string.IsNullOrWhiteSpace(Path.GetFileName(path));

    private static bool IsSafeTemporaryLocalPath(string path) =>
        IsFullyQualifiedLocalPath(path)
        && TemporaryLocalNamePattern.IsMatch(Path.GetFileName(path));
}
