using System.IO;
using System.Text.Json;

namespace Mark33.Windows.App.Services;

public sealed record DesktopPreferences(
    bool CloseToTray = true,
    bool MinimizeToTray = true,
    bool ShowTrayNotifications = true,
    string? ReceiveFolder = null,
    bool SetupGuideSeen = false);

public static class DesktopPreferencesStore
{
    public static string DefaultPath => Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "MARK33", "desktop-preferences.json");

    public static async Task<DesktopPreferences> LoadAsync(string path)
    {
        try
        {
            if (!File.Exists(path)) return new DesktopPreferences();
            await using var stream = File.OpenRead(path);
            if (stream.Length > 65536) return new DesktopPreferences();
            var preferences = await JsonSerializer.DeserializeAsync<DesktopPreferences>(stream);
            return Normalize(preferences ?? new DesktopPreferences());
        }
        catch (Exception exception) when (exception is IOException or UnauthorizedAccessException
            or JsonException or ArgumentException or NotSupportedException)
        {
            return new DesktopPreferences();
        }
    }

    public static DesktopPreferences Normalize(DesktopPreferences preferences)
    {
        var folder = preferences.ReceiveFolder?.Trim();
        if (string.IsNullOrEmpty(folder) || folder.Length > 1024 || !Path.IsPathFullyQualified(folder))
        {
            folder = null;
        }
        return preferences with { ReceiveFolder = folder };
    }

    public static async Task<bool> TrySaveAsync(string path, DesktopPreferences preferences)
    {
        var temporaryPath = path + "." + Guid.NewGuid().ToString("N") + ".tmp";
        try
        {
            var directory = Path.GetDirectoryName(path);
            if (!string.IsNullOrEmpty(directory)) Directory.CreateDirectory(directory);
            await using (var stream = new FileStream(temporaryPath, FileMode.CreateNew, FileAccess.Write, FileShare.None))
            {
                await JsonSerializer.SerializeAsync(stream, Normalize(preferences));
            }
            File.Move(temporaryPath, path, overwrite: true);
            return true;
        }
        catch (Exception exception) when (exception is IOException or UnauthorizedAccessException
            or JsonException or ArgumentException or NotSupportedException)
        {
            return false;
        }
        finally
        {
            try { if (File.Exists(temporaryPath)) File.Delete(temporaryPath); }
            catch (Exception exception) when (exception is IOException or UnauthorizedAccessException) { }
        }
    }
}
