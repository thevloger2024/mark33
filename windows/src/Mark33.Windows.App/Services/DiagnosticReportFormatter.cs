namespace Mark33.Windows.App.Services;

internal sealed record DiagnosticSnapshot(
    string CoreStatus,
    string CoreVersion,
    string Connection,
    string Pairing,
    string ScreenEngine,
    string ActiveChildProcesses,
    string DeviceControl,
    IReadOnlyList<string> Capabilities)
{
    internal static DiagnosticSnapshot Unavailable { get; } = new(
        "unknown",
        "unknown",
        "unknown",
        "unknown",
        "unknown",
        "unknown",
        "unknown",
        Array.Empty<string>());
}

internal static class DiagnosticReportFormatter
{
    private const int MaximumFieldLength = 96;
    private const int MaximumCapabilities = 12;

    internal static string Format(DiagnosticSnapshot snapshot, DateTimeOffset capturedAt)
    {
        ArgumentNullException.ThrowIfNull(snapshot);

        var capabilities = snapshot.Capabilities
            .Take(MaximumCapabilities)
            .Select(capability => SafeValue(capability, 64))
            .ToArray();

        return string.Join(
            Environment.NewLine,
            "MARK 33 — Safe Support Summary",
            $"Captured: {capturedAt.ToLocalTime():yyyy-MM-dd HH:mm:ss zzz}",
            $"Core status: {SafeValue(snapshot.CoreStatus, MaximumFieldLength)}",
            $"Core version: {SafeValue(snapshot.CoreVersion, MaximumFieldLength)}",
            $"Connection: {SafeValue(snapshot.Connection, MaximumFieldLength)}",
            $"Pairing: {SafeValue(snapshot.Pairing, MaximumFieldLength)}",
            $"Screen engine: {SafeValue(snapshot.ScreenEngine, MaximumFieldLength)}",
            $"Active child processes: {SafeValue(snapshot.ActiveChildProcesses, MaximumFieldLength)}",
            $"Device control: {SafeValue(snapshot.DeviceControl, MaximumFieldLength)}",
            $"Capabilities: {(capabilities.Length == 0 ? "none reported" : string.Join(", ", capabilities))}");
    }

    private static string SafeValue(string? value, int maximumLength)
    {
        if (string.IsNullOrWhiteSpace(value))
        {
            return "unknown";
        }

        var trimmed = value.Trim();
        if (trimmed.Any(character =>
                char.IsControl(character)
                || !(char.IsLetterOrDigit(character)
                    || character is '.' or '-' or '_' or ' ')))
        {
            return "[redacted]";
        }

        return new string(trimmed.Take(maximumLength).ToArray());
    }
}
