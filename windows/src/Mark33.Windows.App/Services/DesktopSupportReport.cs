using System.Runtime.InteropServices;

namespace Mark33.Windows.App.Services;

public sealed record DesktopStatusSnapshot(
    bool CoreRunning, bool DeviceSelected, bool ScreenActionAvailable, bool TransferActive, string ToolStatus,
    string CoreVersion = "Unknown", bool CoreExecutableAvailable = false, DisplayBrightnessStatus? DisplayStatus = null,
    bool PhoneToolFilesAvailable = false);

public static class DesktopSupportReport
{
    public static string Create(DesktopPreferences preferences, AppearanceTheme theme, DesktopStatusSnapshot status)
    {
        var version = typeof(DesktopSupportReport).Assembly.GetName().Version?.ToString() ?? "Unknown";
        var coreVersion = Version.TryParse(status.CoreVersion, out var parsedVersion) ? parsedVersion.ToString() : "Unknown";
        return string.Join(Environment.NewLine, new[]
        {
            "MARK 33 Windows Companion support summary",
            $"App version: {version}",
            $"Windows: {RuntimeInformation.OSDescription}",
            $"Architecture: {RuntimeInformation.OSArchitecture}",
            $"Runtime: {RuntimeInformation.FrameworkDescription}",
            $"Appearance: {theme}",
            $"Core process: {(status.CoreRunning ? "Running" : "Not running")}",
            $"Core executable in application folder: {(status.CoreExecutableAvailable ? "Present" : "Missing")}",
            $"Core version: {coreVersion}",
            $"Bundled phone tool files: {(status.PhoneToolFilesAvailable ? "Present" : "Missing")}",
            $"Display brightness: {status.DisplayStatus?.ToString() ?? "Not checked"}",
            $"USB device selected: {(status.DeviceSelected ? "Yes" : "No")}",
            $"Screen action available: {(status.ScreenActionAvailable ? "Yes" : "No")}",
            $"Transfer active: {(status.TransferActive ? "Yes" : "No")}",
            $"Close to tray: {(preferences.CloseToTray ? "On" : "Off")}",
            $"Minimize to tray: {(preferences.MinimizeToTray ? "On" : "Off")}",
            $"Tray notifications: {(preferences.ShowTrayNotifications ? "On" : "Off")}"
        });
    }
}
