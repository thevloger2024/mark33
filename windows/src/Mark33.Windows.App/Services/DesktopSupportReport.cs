using System.Runtime.InteropServices;

namespace Mark33.Windows.App.Services;

public sealed record DesktopStatusSnapshot(
    bool CoreRunning, bool DeviceSelected, bool ScreenActionAvailable, bool TransferActive, string ToolStatus);

public static class DesktopSupportReport
{
    public static string Create(DesktopPreferences preferences, AppearanceTheme theme, DesktopStatusSnapshot status)
    {
        var version = typeof(DesktopSupportReport).Assembly.GetName().Version?.ToString() ?? "Unknown";
        return string.Join(Environment.NewLine, new[]
        {
            "MARK 33 Windows Companion support summary",
            $"App version: {version}",
            $"Windows: {RuntimeInformation.OSDescription}",
            $"Runtime: {RuntimeInformation.FrameworkDescription}",
            $"Appearance: {theme}",
            $"Core process: {(status.CoreRunning ? "Running" : "Not running")}",
            $"USB device selected: {(status.DeviceSelected ? "Yes" : "No")}",
            $"Screen action available: {(status.ScreenActionAvailable ? "Yes" : "No")}",
            $"Transfer active: {(status.TransferActive ? "Yes" : "No")}",
            $"Close to tray: {(preferences.CloseToTray ? "On" : "Off")}",
            $"Minimize to tray: {(preferences.MinimizeToTray ? "On" : "Off")}",
            $"Tray notifications: {(preferences.ShowTrayNotifications ? "On" : "Off")}"
        });
    }
}
