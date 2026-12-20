using System.IO;
using System.Windows;
using System.Windows.Markup;
using System.Windows.Media;

namespace Mark33.Windows.App.Services;

public static class AppearancePalette
{
    private static readonly (string Key, string Dark, string Light)[] Brushes =
    [
        ("WindowBackground", "#0B1016", "#F2F5F8"),
        ("PanelBackground", "#111A24", "#FFFFFF"),
        ("PanelBorder", "#243345", "#C5D0DC"),
        ("AccentBrush", "#58D6B0", "#00684F"),
        ("MutedText", "#91A1B5", "#46596E"),
        ("TextBrush", "#E8EEF5", "#172638"),
        ("ButtonText", "#DCE7F2", "#172638"),
        ("ButtonBackground", "#1B2A39", "#E7EEF5"),
        ("ButtonBorder", "#33485E", "#AFBFCE"),
        ("ButtonHoverBackground", "#253B50", "#D6E4F1"),
        ("ButtonHoverBorder", "#53708B", "#8099AF"),
        ("SidebarBackground", "#101923", "#E7EDF3"),
        ("BrandBackground", "#1A2A39", "#DCE7F0"),
        ("SelectedBackground", "#203548", "#D2E3F2"),
        ("DisabledText", "#718398", "#526579"),
        ("SidebarCardBackground", "#142230", "#F5F8FB"),
        ("SidebarCardBorder", "#26384A", "#C3D0DB"),
        ("StatusBackground", "#1B2B39", "#E4EBF2"),
        ("StatusBorder", "#304558", "#B2C2D1"),
        ("WarningBrush", "#E7B566", "#77510C"),
        ("CardBackground", "#142330", "#FFFFFF"),
        ("CardBorder", "#294153", "#C2CEDA"),
        ("SuccessBackground", "#1A3D2E", "#E0F2E7"),
        ("SuccessBorder", "#2E7D5A", "#79AC8F"),
        ("ErrorBackground", "#3D1A1A", "#FBE7E7"),
        ("ErrorBorder", "#7D2E2E", "#C57676"),
        ("ErrorBrush", "#E07A7A", "#9C3030"),
        ("DisabledBackground", "#2D2D2D", "#E4E8EC"),
        ("DisabledBorder", "#555555", "#B8C1CA"),
        ("DisabledForeground", "#CCCCCC", "#52606F"),
        ("WarningBackground", "#2B3033", "#F6EEDB"),
        ("WarningText", "#DDBA7B", "#70500F"),
        ("IconBackground", "#203447", "#DCE8F2"),
        ("SeparatorBrush", "#263646", "#CAD4DF"),
    ];

    private static ResourceDictionary? _resources;
    private static ResourceDictionary? _controlTheme;

    public static AppearanceTheme Current { get; private set; } = AppearanceTheme.Dark;
    public static bool ControlThemeAvailable { get; private set; }

    public static void Initialize(ResourceDictionary resources)
    {
        _resources = resources;
        Current = AppearancePreferences.Load(AppearancePreferences.DefaultPath);
        Apply(resources, Current);
        ControlThemeAvailable = ApplyControlTheme(resources, Current);
    }

    public static bool Change(AppearanceTheme theme)
    {
        if (_resources is null || !Enum.IsDefined(theme))
        {
            return false;
        }

        Current = theme;
        Apply(_resources, theme);
        ControlThemeAvailable = ApplyControlTheme(_resources, theme);
        return AppearancePreferences.TrySave(AppearancePreferences.DefaultPath, theme);
    }

    private static bool ApplyControlTheme(ResourceDictionary resources, AppearanceTheme theme)
    {
        try
        {
            var dictionary = CreateControlTheme(theme);
            if (_controlTheme is not null)
            {
                resources.MergedDictionaries.Remove(_controlTheme);
            }
            resources.MergedDictionaries.Add(dictionary);
            _controlTheme = dictionary;
            return true;
        }
        catch (Exception exception) when (exception is IOException or XamlParseException or NotSupportedException)
        {
            if (_controlTheme is not null)
            {
                resources.MergedDictionaries.Remove(_controlTheme);
                _controlTheme = null;
            }
            DiagnosticLog.RecordException(exception, "AppearancePalette");
            return false;
        }
    }

    public static ResourceDictionary CreateControlTheme(AppearanceTheme theme)
    {
        if (!Enum.IsDefined(theme))
        {
            throw new ArgumentOutOfRangeException(nameof(theme));
        }

        var name = theme == AppearanceTheme.Light ? "Light" : "Dark";
        return new ResourceDictionary
        {
            Source = new Uri($"/PresentationFramework.Fluent;component/Themes/Fluent.{name}.xaml", UriKind.Relative)
        };
    }

    public static void Apply(ResourceDictionary resources, AppearanceTheme theme)
    {
        if (!Enum.IsDefined(theme))
        {
            throw new ArgumentOutOfRangeException(nameof(theme));
        }

        foreach (var (key, dark, light) in Brushes)
        {
            var color = (System.Windows.Media.Color)System.Windows.Media.ColorConverter.ConvertFromString(theme == AppearanceTheme.Light ? light : dark)!;
            var brush = new SolidColorBrush(color);
            brush.Freeze();
            resources[key] = brush;
        }
    }
}
