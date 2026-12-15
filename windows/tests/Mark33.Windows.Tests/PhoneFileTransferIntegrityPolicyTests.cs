using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneFileTransferIntegrityPolicyTests
{
    private const string ExpectedPath = "/sdcard/Download/notes.txt";
    private const string ValidHash = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    public static Task ParsesExactToyboxSha256Output()
    {
        var output = $"{ValidHash}  {ExpectedPath}\n";
        Assert(PhoneFileTransferIntegrityPolicy.TryParseRemoteSha256(
                output, ExpectedPath, out var parsed),
            "A valid sha256sum row should be accepted.");
        Assert(parsed == ValidHash.ToUpperInvariant(),
            "The parsed digest should be normalized to uppercase.");
        return Task.CompletedTask;
    }

    public static Task ParsesBinaryModeSha256Output()
    {
        var output = $"{ValidHash} *{ExpectedPath}";
        Assert(PhoneFileTransferIntegrityPolicy.TryParseRemoteSha256(
                output, ExpectedPath, out var parsed),
            "A valid sha256sum binary-marker row should be accepted.");
        Assert(parsed == ValidHash.ToUpperInvariant(),
            "Binary-marker parsing changed the digest.");
        return Task.CompletedTask;
    }

    public static Task RejectsUnexpectedRemotePaths()
    {
        var differentPath = $"{ValidHash}  /sdcard/Download/other.txt";
        Assert(!PhoneFileTransferIntegrityPolicy.TryParseRemoteSha256(
                differentPath, ExpectedPath, out _),
            "A checksum for a different remote path must be rejected.");

        var differentHash = new string('F', 64);
        Assert(!PhoneFileTransferIntegrityPolicy.MatchesSha256(ValidHash, differentHash),
            "Mismatched source and destination digests must not compare equal.");
        Assert(PhoneFileTransferIntegrityPolicy.MatchesSha256(
                ValidHash, ValidHash.ToUpperInvariant()),
            "SHA-256 comparison should be case-insensitive.");
        return Task.CompletedTask;
    }

    public static Task RejectsMalformedSha256Rows()
    {
        Assert(!PhoneFileTransferIntegrityPolicy.TryParseRemoteSha256(
                $"not-a-hash  {ExpectedPath}", ExpectedPath, out _),
            "A malformed SHA-256 value must be rejected.");
        Assert(!PhoneFileTransferIntegrityPolicy.TryParseRemoteSha256(
                $"{ValidHash}{ExpectedPath}", ExpectedPath, out _),
            "A missing path separator must be rejected.");
        Assert(!PhoneFileTransferIntegrityPolicy.TryParseRemoteSha256(
                $"{ValidHash}  ", ExpectedPath, out _),
            "A digest without its expected path must be rejected.");
        return Task.CompletedTask;
    }

    public static Task RejectsEmptyAndMultiLineSha256Output()
    {
        Assert(!PhoneFileTransferIntegrityPolicy.TryParseRemoteSha256(
                string.Empty, ExpectedPath, out _),
            "Empty checksum output must be rejected.");
        Assert(!PhoneFileTransferIntegrityPolicy.TryParseRemoteSha256(
                $"{ValidHash}  {ExpectedPath}\n{ValidHash}  {ExpectedPath}",
                ExpectedPath, out _),
            "Multiple checksum rows must be rejected.");
        Assert(!PhoneFileTransferIntegrityPolicy.TryParseRemoteSha256(
                $"{ValidHash}  {ExpectedPath}\nmalformed",
                ExpectedPath, out _),
            "A valid row followed by unexpected output must be rejected.");
        return Task.CompletedTask;
    }

    private static void Assert(bool condition, string message)
    {
        if (!condition)
        {
            throw new InvalidOperationException(message);
        }
    }
}
