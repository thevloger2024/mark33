using System.IO;
using System.Windows;
using System.Windows.Media;
using MediaColor = System.Windows.Media.Color;
using Mark33.Windows.App.Services;
using Xunit;

namespace Mark33.Windows.Tests;

public sealed class AppearancePreferencesTests
{
    public void Parse_RecognizesLightAndDefaultsToDark()
    {
        Assert.Equal(AppearanceTheme.Light, AppearancePreferences.Parse(" light "));
        Assert.Equal(AppearanceTheme.Dark, AppearancePreferences.Parse("Dark"));
        Assert.Equal(AppearanceTheme.Dark, AppearancePreferences.Parse(null));
        Assert.Equal(AppearanceTheme.Dark, AppearancePreferences.Parse("unknown"));
    }

    public void Load_MissingFileDefaultsToDark()
    {
        var directory = Path.Combine(Path.GetTempPath(), Guid.NewGuid().ToString("N"));
        Assert.Equal(AppearanceTheme.Dark, AppearancePreferences.Load(Path.Combine(directory, "appearance.txt")));
    }

    public void Save_RoundTripsAndReplacesPreference()
    {
        var directory = Path.Combine(Path.GetTempPath(), Guid.NewGuid().ToString("N"));
        var path = Path.Combine(directory, "appearance.txt");
        try
        {
            Assert.True(AppearancePreferences.TrySave(path, AppearanceTheme.Light));
            Assert.Equal(AppearanceTheme.Light, AppearancePreferences.Load(path));
            Assert.True(AppearancePreferences.TrySave(path, AppearanceTheme.Dark));
            Assert.Equal(AppearanceTheme.Dark, AppearancePreferences.Load(path));
        }
        finally
        {
            if (File.Exists(path)) File.Delete(path);
            if (Directory.Exists(directory)) Directory.Delete(directory);
        }
    }

    public void Save_RejectsInvalidThemeAndUnavailableDestination()
    {
        var directory = Path.Combine(Path.GetTempPath(), Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(directory);
        try
        {
            Assert.False(AppearancePreferences.TrySave(directory, (AppearanceTheme)99));
            Assert.False(AppearancePreferences.TrySave(directory, AppearanceTheme.Light));
        }
        finally
        {
            Directory.Delete(directory);
        }
    }

    public void Palette_SwitchesAllResourcesInPlace()
    {
        var resources = new ResourceDictionary();
        AppearancePalette.Apply(resources, AppearanceTheme.Dark);
        var darkKeys = resources.Keys.Cast<object>().ToHashSet();
        var darkBackground = Assert.IsType<SolidColorBrush>(resources["WindowBackground"]).Color;

        AppearancePalette.Apply(resources, AppearanceTheme.Light);
        Assert.True(darkKeys.SetEquals(resources.Keys.Cast<object>()));
        Assert.NotEqual(darkBackground, Assert.IsType<SolidColorBrush>(resources["WindowBackground"]).Color);
        Assert.All(resources.Values.Cast<object>(), value => Assert.True(Assert.IsType<SolidColorBrush>(value).IsFrozen));

        AppearancePalette.Apply(resources, AppearanceTheme.Dark);
        Assert.Equal(darkBackground, Assert.IsType<SolidColorBrush>(resources["WindowBackground"]).Color);
        Assert.Throws<ArgumentOutOfRangeException>(() => AppearancePalette.Apply(resources, (AppearanceTheme)99));
    }

    public void Palette_TextHasReadableContrastOnPrimarySurfaces()
    {
        foreach (var theme in new[] { AppearanceTheme.Dark, AppearanceTheme.Light })
        {
            var resources = new ResourceDictionary();
            AppearancePalette.Apply(resources, theme);
            foreach (var (foreground, background) in new[]
                     {
                         ("TextBrush", "WindowBackground"),
                         ("TextBrush", "CardBackground"),
                         ("MutedText", "CardBackground"),
                         ("AccentBrush", "CardBackground"),
                         ("WarningText", "WarningBackground"),
                         ("ButtonText", "ButtonBackground")
                     })
            {
                var foregroundColor = Assert.IsType<SolidColorBrush>(resources[foreground]).Color;
                var backgroundColor = Assert.IsType<SolidColorBrush>(resources[background]).Color;
                Assert.True(Contrast(foregroundColor, backgroundColor) >= 4.5, $"{theme}: {foreground} on {background}");
            }
        }
    }

    public void ControlThemes_LoadBothWpfDictionaries()
    {
        Exception? error = null;
        var thread = new Thread(() =>
        {
            System.Windows.Application? application = null;
            try
            {
                if (System.Windows.Application.Current is null)
                {
                    application = new System.Windows.Application
                    {
                        ShutdownMode = ShutdownMode.OnExplicitShutdown
                    };
                }

                foreach (var theme in new[] { AppearanceTheme.Dark, AppearanceTheme.Light })
                {
                    var dictionary = AppearancePalette.CreateControlTheme(theme);
                    Assert.True(dictionary.Count > 0);
                }
            }
            catch (Exception exception)
            {
                error = exception;
            }
            finally
            {
                application?.Shutdown();
            }
        }) { IsBackground = true };
        thread.SetApartmentState(ApartmentState.STA);
        thread.Start();
        Assert.True(thread.Join(TimeSpan.FromSeconds(30)), "WPF theme loading timed out.");
        if (error is not null)
        {
            throw new InvalidOperationException($"WPF theme loading failed. {error}", error);
        }
    }

    private static double Contrast(MediaColor first, MediaColor second)
    {
        var a = Luminance(first);
        var b = Luminance(second);
        return (Math.Max(a, b) + 0.05) / (Math.Min(a, b) + 0.05);
    }

    private static double Luminance(MediaColor color)
    {
        static double Channel(byte value)
        {
            var normalized = value / 255.0;
            return normalized <= 0.04045 ? normalized / 12.92 : Math.Pow((normalized + 0.055) / 1.055, 2.4);
        }

        return 0.2126 * Channel(color.R) + 0.7152 * Channel(color.G) + 0.0722 * Channel(color.B);
    }
}
