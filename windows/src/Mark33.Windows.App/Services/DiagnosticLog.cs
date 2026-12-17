using System.IO;
using System.Text;
using System.Text.Json;

namespace Mark33.Windows.App.Services;

/// <summary>
/// Writes bounded local diagnostic events and legacy fault markers without
/// exception messages, stack traces, request payloads, user paths or device IDs.
/// </summary>
internal static class DiagnosticLog
{
    private const long MaximumLogBytes = 256 * 1024;
    private static readonly object Sync = new();

    internal static string LogDirectory =>
        Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "MARK33",
            "Logs");

    internal static void RecordException(Exception exception, string source)
    {
        ArgumentNullException.ThrowIfNull(exception);

        var code = exception switch
        {
            CoreProtocolException => "CORE_PROTOCOL_INVALID",
            TimeoutException => "OPERATION_TIMEOUT",
            System.ComponentModel.Win32Exception => "PROCESS_START_FAILED",
            UnauthorizedAccessException => "ACCESS_DENIED",
            IOException => "IO_CHANNEL_INTERRUPTED",
            _ => "UNHANDLED_EXCEPTION"
        };

        RecordDiagnostic(code, "ERROR", source, exception.GetType().Name);

        // Keep the existing compact fault marker format for compatibility with
        // any support scripts that already read faults.log.
        try
        {
            var safeSource = new string(
                (source ?? "Unknown").Where(character =>
                    char.IsLetterOrDigit(character) || character is '-' or '_' or '.')
                .Take(64)
                .ToArray());

            var entry = $"{DateTimeOffset.UtcNow:O}\t{safeSource}\t{exception.GetType().Name}{Environment.NewLine}";
            var bytes = Encoding.UTF8.GetBytes(entry);

            lock (Sync)
            {
                Directory.CreateDirectory(LogDirectory);
                var logPath = Path.Combine(LogDirectory, "faults.log");
                if (File.Exists(logPath) && new FileInfo(logPath).Length + bytes.Length > MaximumLogBytes)
                {
                    File.Move(logPath, logPath + ".1", overwrite: true);
                }

                File.AppendAllText(logPath, entry, Encoding.UTF8);
            }
        }
        catch
        {
            // Diagnostics must never crash or block the companion.
        }
    }

    internal static void RecordDiagnostic(
        string code,
        string severity,
        string component,
        string? exceptionType = null,
        Guid? correlationId = null)
    {
        try
        {
            var diagnosticEvent = DiagnosticEventPolicy.Create(
                code,
                severity,
                component,
                exceptionType,
                DateTimeOffset.UtcNow,
                correlationId);
            var line = DiagnosticEventPolicy.ToJson(diagnosticEvent) + Environment.NewLine;
            var bytes = Encoding.UTF8.GetBytes(line);

            lock (Sync)
            {
                Directory.CreateDirectory(LogDirectory);
                var logPath = Path.Combine(LogDirectory, "events.jsonl");
                if (File.Exists(logPath) && new FileInfo(logPath).Length + bytes.Length > MaximumLogBytes)
                {
                    File.Move(logPath, logPath + ".1", overwrite: true);
                }

                File.AppendAllText(logPath, line, Encoding.UTF8);
            }
        }
        catch
        {
            // Logging is best-effort and must never crash the main application.
        }
    }

    internal static string GetUserFacingMessage(Exception exception)
    {
        return exception switch
        {
            CoreProtocolException => "The core returned an invalid or oversized IPC message.",
            TimeoutException => "The core did not respond before the operation deadline.",
            System.ComponentModel.Win32Exception => "Windows could not start or manage the core process.",
            IOException => "The core communication channel was interrupted.",
            InvalidOperationException => "The core process is not currently available.",
            _ => "An unexpected error occurred. A redacted local fault record may be available."
        };
    }
}
