using System.IO;

namespace Mark33.Windows.App.Services;

public enum AppearanceTheme
{
    Dark,
    Light
}

public static class AppearancePreferences
{
    public static string DefaultPath => Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "MARK33", "appearance.txt");

    public static AppearanceTheme Parse(string? value) =>
        string.Equals(value?.Trim(), "Light", StringComparison.OrdinalIgnoreCase)
            ? AppearanceTheme.Light
            : AppearanceTheme.Dark;

    public static AppearanceTheme Load(string path)
    {
        try
        {
            return File.Exists(path) ? Parse(File.ReadAllText(path)) : AppearanceTheme.Dark;
        }
        catch (Exception exception) when (exception is IOException or UnauthorizedAccessException or ArgumentException or NotSupportedException)
        {
            DiagnosticLog.RecordException(exception, "AppearancePreferences");
            return AppearanceTheme.Dark;
        }
    }

    public static bool TrySave(string path, AppearanceTheme theme)
    {
        if (!Enum.IsDefined(theme))
        {
            return false;
        }

        var temporaryPath = path + "." + Guid.NewGuid().ToString("N") + ".tmp";
        try
        {
            var directory = Path.GetDirectoryName(path);
            if (!string.IsNullOrEmpty(directory))
            {
                Directory.CreateDirectory(directory);
            }

            File.WriteAllText(temporaryPath, theme.ToString());
            File.Move(temporaryPath, path, overwrite: true);
            return true;
        }
        catch (Exception exception) when (exception is IOException or UnauthorizedAccessException or ArgumentException or NotSupportedException)
        {
            DiagnosticLog.RecordException(exception, "AppearancePreferences");
            return false;
        }
        finally
        {
            try
            {
                if (File.Exists(temporaryPath))
                {
                    File.Delete(temporaryPath);
                }
            }
            catch (Exception exception) when (exception is IOException or UnauthorizedAccessException)
            {
                DiagnosticLog.RecordException(exception, "AppearancePreferences");
            }
        }
    }
}
