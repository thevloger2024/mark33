using System.Text.RegularExpressions;

namespace Mark33.Windows.App.Services;

internal static class PhoneFileTransferIntegrityPolicy
{
    private static readonly Regex Sha256Pattern = new(
        "^[A-Fa-f0-9]{64}$",
        RegexOptions.CultureInvariant | RegexOptions.Compiled);

    public static bool TryParseRemoteSha256(
        string? output,
        string expectedRemotePath,
        out string sha256)
    {
        sha256 = string.Empty;
        if (string.IsNullOrWhiteSpace(output)
            || string.IsNullOrWhiteSpace(expectedRemotePath))
        {
            return false;
        }

        var lines = output.Split(
            new[] { '\r', '\n' },
            StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries);
        if (lines.Length != 1)
        {
            return false;
        }

        var line = lines[0];
        if (line.Length <= 65)
        {
            return false;
        }

        var digest = line[..64];
        if (!Sha256Pattern.IsMatch(digest))
        {
            return false;
        }

        var separatorAndPath = line[64..];
        if (separatorAndPath.Length == 0
            || separatorAndPath[0] is not (' ' or '\t'))
        {
            return false;
        }

        var reportedPath = separatorAndPath.TrimStart(' ', '\t');
        if (reportedPath.StartsWith("*", StringComparison.Ordinal))
        {
            reportedPath = reportedPath[1..];
        }

        if (!string.Equals(reportedPath, expectedRemotePath, StringComparison.Ordinal))
        {
            return false;
        }

        sha256 = digest.ToUpperInvariant();
        return true;
    }

    public static bool MatchesSha256(string? expected, string? actual) =>
        expected is not null
        && actual is not null
        && Sha256Pattern.IsMatch(expected)
        && Sha256Pattern.IsMatch(actual)
        && string.Equals(expected, actual, StringComparison.OrdinalIgnoreCase);
}
