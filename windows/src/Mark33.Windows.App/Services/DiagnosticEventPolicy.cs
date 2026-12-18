using System.Text.Json;

namespace Mark33.Windows.App.Services;

internal sealed record DiagnosticEvent(
    string TimestampUtc,
    string Code,
    string Severity,
    string Component,
    string ExceptionType,
    string CorrelationId);

internal static class DiagnosticEventPolicy
{
    private static readonly HashSet<string> AllowedSeverities = new(StringComparer.Ordinal)
    {
        "TRACE", "DEBUG", "INFO", "WARNING", "ERROR", "CRITICAL"
    };

    internal static DiagnosticEvent Create(
        string? code,
        string? severity,
        string? component,
        string? exceptionType,
        DateTimeOffset timestampUtc,
        Guid? correlationId = null)
    {
        var normalizedCode = SafeToken(code, 64).ToUpperInvariant();
        if (normalizedCode is "UNKNOWN" or "[REDACTED]")
        {
            normalizedCode = "UNKNOWN";
        }

        var normalizedSeverity = SafeToken(severity, 16).ToUpperInvariant();
        if (!AllowedSeverities.Contains(normalizedSeverity))
        {
            normalizedSeverity = "UNKNOWN";
        }

        return new DiagnosticEvent(
            timestampUtc.ToUniversalTime().ToString("O"),
            normalizedCode,
            normalizedSeverity,
            SafeToken(component, 64),
            SafeToken(exceptionType, 96),
            (correlationId ?? Guid.NewGuid()).ToString("N"));
    }

    internal static string ToJson(DiagnosticEvent diagnosticEvent)
    {
        ArgumentNullException.ThrowIfNull(diagnosticEvent);
        return JsonSerializer.Serialize(diagnosticEvent, new JsonSerializerOptions
        {
            PropertyNamingPolicy = JsonNamingPolicy.CamelCase
        });
    }

    private static string SafeToken(string? value, int maximumLength)
    {
        if (string.IsNullOrWhiteSpace(value))
        {
            return "unknown";
        }

        var trimmed = value.Trim();
        if (trimmed.Any(character =>
                !(char.IsLetterOrDigit(character)
                    || character is '-' or '_' or '.')))
        {
            return "[redacted]";
        }

        return new string(trimmed.Take(maximumLength).ToArray());
    }
}
