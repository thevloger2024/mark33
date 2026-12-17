using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

public sealed class DiagnosticEventPolicyTests
{
    public void Create_ProducesStableStructuredEventWithCorrelationId()
    {
        var correlationId = Guid.Parse("e0d7c248-18f2-4bca-b920-32b863260c6f");
        var timestamp = new DateTimeOffset(2026, 12, 17, 12, 0, 0, TimeSpan.Zero);

        var entry = DiagnosticEventPolicy.Create(
            "CORE_PROCESS_EXITED",
            "WARNING",
            "CoreEngine",
            "ProcessExit",
            timestamp,
            correlationId);

        Assert(entry.Code == "CORE_PROCESS_EXITED", "The stable diagnostic code was changed.");
        Assert(entry.Severity == "WARNING", "The diagnostic severity was changed.");
        Assert(entry.Component == "CoreEngine", "The component label was changed.");
        Assert(entry.ExceptionType == "ProcessExit", "The exception type label was changed.");
        Assert(entry.CorrelationId == correlationId.ToString("N"), "The correlation ID was not retained.");
        Assert(entry.TimestampUtc == timestamp.ToString("O"), "The timestamp was not normalized to UTC.");
    }

    public void Create_RedactsPathLikeAndUnsafeComponentValues()
    {
        var entry = DiagnosticEventPolicy.Create(
            @"C:\Users\Owner\Private",
            "ERROR",
            @"C:\Users\Owner\Private",
            "IOException",
            DateTimeOffset.UtcNow);

        Assert(entry.Code == "UNKNOWN", "An unsafe code value was not rejected.");
        Assert(entry.Component == "[redacted]", "A path-like component was not redacted.");
        Assert(entry.ExceptionType == "IOException", "A safe exception type was unexpectedly removed.");
    }

    public void Create_RejectsUnknownSeverityAndBoundsTokens()
    {
        var entry = DiagnosticEventPolicy.Create(
            new string('A', 100),
            "FATAL_NOW",
            "ComponentName",
            "InvalidOperationException",
            DateTimeOffset.UtcNow);

        Assert(entry.Code.Length == 64, "The diagnostic code was not bounded.");
        Assert(entry.Severity == "UNKNOWN", "An unsupported severity was accepted.");
    }

    public void ToJson_ContainsOnlyApprovedStructuredFields()
    {
        var entry = DiagnosticEventPolicy.Create(
            "OPERATION_TIMEOUT",
            "ERROR",
            "CoreEngine",
            "TimeoutException",
            DateTimeOffset.UtcNow);
        var json = DiagnosticEventPolicy.ToJson(entry);

        Assert(json.Contains("\"code\":\"OPERATION_TIMEOUT\"", StringComparison.Ordinal),
            "The JSON event omitted its diagnostic code.");
        Assert(json.Contains("\"correlationId\"", StringComparison.Ordinal),
            "The JSON event omitted its correlation ID.");
        Assert(!json.Contains("StackTrace", StringComparison.Ordinal),
            "The JSON event unexpectedly includes a stack trace field.");
        Assert(!json.Contains("Message", StringComparison.Ordinal),
            "The JSON event unexpectedly includes exception message content.");
    }
}
