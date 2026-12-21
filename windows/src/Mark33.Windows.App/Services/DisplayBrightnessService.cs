using System.Management;

namespace Mark33.Windows.App.Services;

public enum DisplayBrightnessStatus
{
    Available,
    NotConfirmed,
    Unsupported,
    Unavailable,
    Busy,
    TimedOut
}

public sealed record DisplayBrightnessReading(string Id, int Percent, IReadOnlyList<int> Levels);

public sealed record DisplayBrightnessResult(
    DisplayBrightnessStatus Status,
    IReadOnlyList<DisplayBrightnessReading> Displays);

public sealed class DisplayBrightnessService
{
    private static readonly SemaphoreSlim Gate = new(1, 1);
    private static readonly TimeSpan Timeout = TimeSpan.FromSeconds(8);

    public Task<DisplayBrightnessResult> ReadAsync(CancellationToken cancellationToken = default) =>
        RunAsync(null, null, cancellationToken);

    public Task<DisplayBrightnessResult> SetAsync(string displayId, int percent, CancellationToken cancellationToken = default) =>
        RunAsync(displayId, percent, cancellationToken);

    public static int? NearestLevel(IReadOnlyList<int> levels, int percent)
    {
        if (percent is < 0 or > 100) return null;
        return levels.Where(level => level is >= 0 and <= 100)
            .Distinct().OrderBy(level => Math.Abs(level - percent)).ThenBy(level => level)
            .Select(level => (int?)level).FirstOrDefault();
    }

    public static DisplayBrightnessStatus ConfirmApplied(
        IReadOnlyList<DisplayBrightnessReading> displays, string displayId, int expectedLevel)
    {
        return displays.Any(display => display.Id == displayId && display.Percent == expectedLevel)
            ? DisplayBrightnessStatus.Available : DisplayBrightnessStatus.NotConfirmed;
    }

    private static async Task<DisplayBrightnessResult> RunAsync(
        string? displayId, int? percent, CancellationToken cancellationToken)
    {
        if (!await Gate.WaitAsync(0, cancellationToken)) return new(DisplayBrightnessStatus.Busy, []);

        // WMI calls can outlive a timeout. Keep the gate until the worker really finishes.
        var worker = Task.Run(() =>
        {
            try
            {
                cancellationToken.ThrowIfCancellationRequested();
                var scope = new ManagementScope(@"\\.\root\wmi");
                scope.Connect();
                var displays = ReadDisplays(scope);
                if (percent.HasValue)
                {
                    var display = displays.FirstOrDefault(item => item.Id == displayId);
                    var level = display is null ? null : NearestLevel(display.Levels, percent.Value);
                    if (level is null) return new DisplayBrightnessResult(DisplayBrightnessStatus.Unsupported, displays);

                    using var searcher = new ManagementObjectSearcher(scope,
                        new ObjectQuery("SELECT * FROM WmiMonitorBrightnessMethods"));
                    using var methods = searcher.Get();
                    var updated = false;
                    foreach (ManagementObject method in methods)
                    {
                        using (method)
                        {
                            if (!Convert.ToBoolean(method["Active"]) || !string.Equals(
                                method["InstanceName"] as string, displayId, StringComparison.Ordinal)) continue;
                            cancellationToken.ThrowIfCancellationRequested();
                            var result = method.InvokeMethod("WmiSetBrightness", new object[] { (uint)1, (byte)level.Value });
                            updated = result is not null && Convert.ToUInt32(result) == 0;
                            break;
                        }
                    }
                    if (!updated) return new DisplayBrightnessResult(DisplayBrightnessStatus.Unavailable, displays);
                    displays = ReadDisplays(scope);
                    var confirmation = ConfirmApplied(displays, displayId!, level.Value);
                    for (var attempt = 0; attempt < 4 && confirmation == DisplayBrightnessStatus.NotConfirmed; attempt++)
                    {
                        cancellationToken.ThrowIfCancellationRequested();
                        Thread.Sleep(500);
                        displays = ReadDisplays(scope);
                        confirmation = ConfirmApplied(displays, displayId!, level.Value);
                    }
                    return new DisplayBrightnessResult(confirmation, displays);
                }
                return new DisplayBrightnessResult(displays.Count == 0
                    ? DisplayBrightnessStatus.Unsupported : DisplayBrightnessStatus.Available, displays);
            }
            catch (ManagementException exception) when (exception.ErrorCode is ManagementStatus.InvalidClass or ManagementStatus.InvalidNamespace)
            {
                return new DisplayBrightnessResult(DisplayBrightnessStatus.Unsupported, []);
            }
            catch (Exception exception) when (exception is not (OutOfMemoryException or OperationCanceledException))
            {
                return new DisplayBrightnessResult(DisplayBrightnessStatus.Unavailable, []);
            }
            finally
            {
                Gate.Release();
            }
        });

        try { return await worker.WaitAsync(Timeout, cancellationToken); }
        catch (TimeoutException) { return new(DisplayBrightnessStatus.TimedOut, []); }
    }

    private static List<DisplayBrightnessReading> ReadDisplays(ManagementScope scope)
    {
        using var searcher = new ManagementObjectSearcher(scope,
            new ObjectQuery("SELECT Active, InstanceName, CurrentBrightness, Level FROM WmiMonitorBrightness"));
        using var results = searcher.Get();
        var displays = new List<DisplayBrightnessReading>();
        foreach (ManagementObject monitor in results)
        {
            using (monitor)
            {
                if (!Convert.ToBoolean(monitor["Active"]) || monitor["InstanceName"] is not string id
                    || monitor["CurrentBrightness"] is not byte current || current > 100
                    || monitor["Level"] is not byte[] levels) continue;
                displays.Add(new(id, current, levels.Select(level => (int)level)
                    .Where(level => level <= 100).Distinct().Order().ToArray()));
            }
        }
        return displays;
    }
}
