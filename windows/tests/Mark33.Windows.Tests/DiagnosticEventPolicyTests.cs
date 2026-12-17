using Mark33.Windows.App.Services;
using Xunit;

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

        Assert.Equal("CORE_PROCESS_EXITED", entry.Code);
        Assert.Equal("WARNING", entry.Severity);
        Assert.Equal("CoreEngine", entry.Component);
        Assert.Equal("ProcessExit", entry.ExceptionType);
        Assert.Equal(correlationId.ToString("N"), entry.CorrelationId);
        Assert.Equal(timestamp.ToString("O"), entry.TimestampUtc);
    }

    public void Create_RedactsPathLikeAndUnsafeComponentValues()
    {
        var entry = DiagnosticEventPolicy.Create(
            @"C:\Users\Owner\Private",
            "ERROR",
            @"C:\Users\Owner\Private",
            "IOException",
            DateTimeOffset.UtcNow);

        Assert.Equal("UNKNOWN", entry.Code);
        Assert.Equal("[redacted]", entry.Component);
        Assert.Equal("IOException", entry.ExceptionType);
    }

    public void Create_RejectsUnknownSeverityAndBoundsTokens()
    {
        var entry = DiagnosticEventPolicy.Create(
            new string('A', 100),
            "FATAL_NOW",
            "ComponentName",
            "InvalidOperationException",
            DateTimeOffset.UtcNow);

        Assert.Equal(64, entry.Code.Length);
        Assert.Equal("UNKNOWN", entry.Severity);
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

        Assert.Contains("\"code\":\"OPERATION_TIMEOUT\"", json);
        Assert.Contains("\"correlationId\"", json);
        Assert.DoesNotContain("StackTrace", json);
        Assert.DoesNotContain("Message", json);
    }
}
