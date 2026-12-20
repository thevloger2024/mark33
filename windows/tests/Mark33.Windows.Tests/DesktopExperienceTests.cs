using System.IO;
using Mark33.Windows.App.Services;
using Xunit;

namespace Mark33.Windows.Tests;

public sealed class DesktopExperienceTests
{
    public async Task MissingPreferencesUseExistingTrayDefaults()
    {
        var path = Path.Combine(Path.GetTempPath(), Guid.NewGuid().ToString("N"), "preferences.json");
        Assert.Equal(new DesktopPreferences(), await DesktopPreferencesStore.LoadAsync(path));
    }

    public async Task PreferencesRoundTrip()
    {
        var directory = Path.Combine(Path.GetTempPath(), Guid.NewGuid().ToString("N"));
        var path = Path.Combine(directory, "preferences.json");
        var preferences = new DesktopPreferences(false, true, false, Path.GetTempPath());
        try
        {
            Assert.True(await DesktopPreferencesStore.TrySaveAsync(path, preferences));
            Assert.Equal(preferences, await DesktopPreferencesStore.LoadAsync(path));
            var replacement = preferences with { MinimizeToTray = false };
            Assert.True(await DesktopPreferencesStore.TrySaveAsync(path, replacement));
            Assert.Equal(replacement, await DesktopPreferencesStore.LoadAsync(path));
        }
        finally
        {
            if (File.Exists(path)) File.Delete(path);
            if (Directory.Exists(directory)) Directory.Delete(directory);
        }
    }

    public async Task MalformedPreferencesUseDefaults()
    {
        var path = Path.Combine(Path.GetTempPath(), Guid.NewGuid().ToString("N") + ".json");
        try
        {
            await File.WriteAllTextAsync(path, "{invalid");
            Assert.Equal(new DesktopPreferences(), await DesktopPreferencesStore.LoadAsync(path));
        }
        finally { if (File.Exists(path)) File.Delete(path); }
    }

    public async Task UnavailableDestinationReportsFailure()
    {
        var directory = Path.Combine(Path.GetTempPath(), Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(directory);
        try { Assert.False(await DesktopPreferencesStore.TrySaveAsync(directory, new DesktopPreferences())); }
        finally { Directory.Delete(directory); }
    }

    public void RelativeReceiveFolderIsDiscarded()
    {
        Assert.Null(DesktopPreferencesStore.Normalize(new DesktopPreferences(ReceiveFolder: "relative")).ReceiveFolder);
        Assert.Equal(Path.GetTempPath().Trim(), DesktopPreferencesStore.Normalize(
            new DesktopPreferences(ReceiveFolder: Path.GetTempPath())).ReceiveFolder);
    }

    public void BrightnessUsesAvailableLevels()
    {
        Assert.Equal(40, DisplayBrightnessService.NearestLevel([0, 40, 80, 100], 55));
        Assert.Equal(40, DisplayBrightnessService.NearestLevel([40, 60], 50));
        Assert.Null(DisplayBrightnessService.NearestLevel([], 50));
        Assert.Null(DisplayBrightnessService.NearestLevel([0, 100], 101));
        Assert.Null(DisplayBrightnessService.NearestLevel([-1, 101], 50));
    }

    public void SupportSummaryOmitsReceiveFolder()
    {
        var folder = Path.Combine(Path.GetTempPath(), "private-folder");
        var status = new DesktopStatusSnapshot(false, true, false, true, "private tool detail");
        var summary = DesktopSupportReport.Create(new DesktopPreferences(ReceiveFolder: folder), AppearanceTheme.Light, status);
        Assert.Contains("Appearance: Light", summary);
        Assert.Contains("Core process: Not running", summary);
        Assert.DoesNotContain(folder, summary);
        Assert.DoesNotContain(status.ToolStatus, summary);
    }

    public void RecoveryBacksOffAndStops()
    {
        var policy = new CoreRecoveryPolicy();
        var now = DateTimeOffset.UtcNow;
        Assert.True(policy.TrySchedule(now, out var first));
        Assert.Equal(TimeSpan.FromSeconds(1), first);
        Assert.True(policy.TrySchedule(now, out var second));
        Assert.Equal(TimeSpan.FromSeconds(3), second);
        Assert.True(policy.TrySchedule(now, out var third));
        Assert.Equal(TimeSpan.FromSeconds(10), third);
        Assert.False(policy.TrySchedule(now, out _));
    }

    public void RecoveryWindowAndManualResetRestoreAttempts()
    {
        var policy = new CoreRecoveryPolicy();
        var now = DateTimeOffset.UtcNow;
        for (var index = 0; index < 3; index++) Assert.True(policy.TrySchedule(now, out _));
        Assert.True(policy.TrySchedule(now.AddMinutes(5), out var delay));
        Assert.Equal(TimeSpan.FromSeconds(1), delay);
        policy.Reset();
        Assert.True(policy.TrySchedule(now.AddMinutes(5), out delay));
        Assert.Equal(TimeSpan.FromSeconds(1), delay);
    }

    public async Task FileBatchRunsInOrder()
    {
        var visited = new List<int>();
        var progress = new List<int>();
        var result = await FileTransferBatch.RunAsync<int>([3, 1, 2],
            (item, _) =>
            {
                visited.Add(item);
                return Task.FromResult(new PhoneFileTransferResult(true, "Done"));
            },
            (index, total, _) => { Assert.Equal(3, total); progress.Add(index); },
            CancellationToken.None);
        Assert.Equal(new[] { 3, 1, 2 }, visited);
        Assert.Equal(new[] { 1, 2, 3 }, progress);
        Assert.Equal(3, result.Completed);
        Assert.Null(result.Failure);
    }

    public async Task FileBatchStopsOnFailure()
    {
        var visited = new List<int>();
        var result = await FileTransferBatch.RunAsync<int>([1, 2, 3],
            (item, _) =>
            {
                visited.Add(item);
                return Task.FromResult(new PhoneFileTransferResult(item != 2, "Transfer failed"));
            }, (_, _, _) => { }, CancellationToken.None);
        Assert.Equal(new[] { 1, 2 }, visited);
        Assert.Equal(1, result.Completed);
        Assert.Equal(3, result.Total);
        Assert.Equal("Transfer failed", result.Failure);
    }

    public async Task FileBatchStopsOnCancellation()
    {
        using var cancellation = new CancellationTokenSource();
        var visited = new List<int>();
        await Assert.ThrowsAnyAsync<OperationCanceledException>(() => FileTransferBatch.RunAsync<int>([1, 2],
            (item, _) =>
            {
                visited.Add(item);
                cancellation.Cancel();
                return Task.FromResult(new PhoneFileTransferResult(true, "Done"));
            }, (_, _, _) => { }, cancellation.Token));
        Assert.Equal(new[] { 1 }, visited);
    }
}
