using System.IO;
using System.Text;

namespace Mark33.Windows.App.Services;

/// <summary>
/// Writes small local fault records without exception messages, stack traces,
/// request payloads, file paths or other potentially sensitive content.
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
                    var previousPath = logPath + ".1";
                    File.Move(logPath, previousPath, overwrite: true);
                }

                File.AppendAllText(logPath, entry, Encoding.UTF8);
            }
        }
        catch
        {
            // Diagnostics must never crash or block the companion.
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
