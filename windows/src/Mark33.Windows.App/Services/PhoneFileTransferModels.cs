namespace Mark33.Windows.App.Services;

internal sealed record PhoneDownloadFile(string Name)
{
    public override string ToString() => Name;
}

internal sealed record PhoneFileListResult(
    bool Succeeded,
    IReadOnlyList<PhoneDownloadFile> Files,
    string Message);

internal sealed record PhoneFileTransferResult(
    bool Succeeded,
    string Message,
    long BytesTransferred = 0,
    string? Sha256 = null);

internal sealed record AdbCommandExecutionResult(
    bool Succeeded,
    int ExitCode,
    string StandardOutput,
    string Message);
