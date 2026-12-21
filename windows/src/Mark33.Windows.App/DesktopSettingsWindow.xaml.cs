using System.ComponentModel;
using System.IO;
using System.Windows;
using System.Windows.Controls;
using Mark33.Windows.App.Services;
using Microsoft.Win32;

namespace Mark33.Windows.App;

public partial class DesktopSettingsWindow : Window
{
    private readonly DisplayBrightnessService _brightness = new();
    private readonly CancellationTokenSource _lifetime = new();
    private readonly DesktopStatusSnapshot _status;
    private string? _receiveFolder;
    private bool _initialized;
    private bool _displayLoaded;
    private bool _displayBusy;
    private bool _updatingDisplay;
    private bool _saving;

    public DesktopPreferences SavedPreferences { get; private set; }

    public DesktopSettingsWindow(DesktopPreferences preferences, DesktopStatusSnapshot status)
    {
        SavedPreferences = preferences;
        _status = status;
        _receiveFolder = preferences.ReceiveFolder;
        InitializeComponent();
        CloseToTrayCheck.IsChecked = preferences.CloseToTray;
        MinimizeToTrayCheck.IsChecked = preferences.MinimizeToTray;
        TrayNotificationsCheck.IsChecked = preferences.ShowTrayNotifications;
        ThemeChoice.SelectedIndex = AppearancePalette.Current == AppearanceTheme.Light ? 1 : 0;
        UpdateFolderText();
        VersionText.Text = $"Version {typeof(DesktopSettingsWindow).Assembly.GetName().Version}";
        _initialized = true;
    }

    private void OnBrowseFolder(object sender, RoutedEventArgs e)
    {
        var dialog = new OpenFolderDialog { Title = "Choose a suggested receive folder" };
        if (_receiveFolder is not null) dialog.InitialDirectory = _receiveFolder;
        if (dialog.ShowDialog(this) == true)
        {
            _receiveFolder = dialog.FolderName;
            UpdateFolderText();
        }
    }

    private void OnResetFolder(object sender, RoutedEventArgs e)
    {
        _receiveFolder = null;
        UpdateFolderText();
    }

    private void UpdateFolderText() => ReceiveFolderText.Text = _receiveFolder ?? "Windows default";

    private async void OnSave(object sender, RoutedEventArgs e)
    {
        if (_saving) return;
        _saving = true;
        SaveButton.IsEnabled = false;
        var preferences = SavedPreferences with
        {
            CloseToTray = CloseToTrayCheck.IsChecked == true,
            MinimizeToTray = MinimizeToTrayCheck.IsChecked == true,
            ShowTrayNotifications = TrayNotificationsCheck.IsChecked == true,
            ReceiveFolder = _receiveFolder
        };
        try
        {
            if (!await DesktopPreferencesStore.TrySaveAsync(DesktopPreferencesStore.DefaultPath, preferences))
            {
                SaveStatus.Text = "Settings could not be saved. Check access to the local app-data folder and try again.";
                return;
            }
            SavedPreferences = DesktopPreferencesStore.Normalize(preferences);
        }
        finally
        {
            _saving = false;
            SaveButton.IsEnabled = true;
        }

        var theme = ThemeChoice.SelectedIndex == 1 ? AppearanceTheme.Light : AppearanceTheme.Dark;
        if (theme != AppearancePalette.Current && !AppearancePalette.Change(theme))
        {
            System.Windows.MessageBox.Show(this, "The theme changed for this session but could not be saved.",
                "MARK 33 settings", MessageBoxButton.OK, MessageBoxImage.Warning);
        }
        DialogResult = true;
    }

    private void OnCancel(object sender, RoutedEventArgs e) => Close();

    private async void OnSettingsTabChanged(object sender, SelectionChangedEventArgs e)
    {
        if (_initialized && ReferenceEquals(e.OriginalSource, SettingsTabs)
            && SettingsTabs.SelectedItem == DisplayTab && !_displayLoaded)
        {
            _displayLoaded = true;
            await UpdateDisplaysAsync(false);
        }
    }

    private async void OnRefreshBrightness(object sender, RoutedEventArgs e) => await UpdateDisplaysAsync(false);

    private async void OnApplyBrightness(object sender, RoutedEventArgs e)
    {
        if (DisplayChoice.SelectedItem is DisplayOption option && !_displayBusy)
        {
            await UpdateDisplaysAsync(true, option, (int)BrightnessSlider.Value);
        }
    }

    private async Task UpdateDisplaysAsync(bool apply, DisplayOption? option = null, int percent = 0)
    {
        if (_displayBusy) return;
        _displayBusy = true;
        RefreshBrightnessButton.IsEnabled = false;
        ApplyBrightnessButton.IsEnabled = false;
        DisplayStatus.Text = apply ? "Applying brightness…" : "Checking display support…";
        try
        {
            var result = apply && option is not null
                ? await _brightness.SetAsync(option.Reading.Id, percent, _lifetime.Token)
                : await _brightness.ReadAsync(_lifetime.Token);
            if (_lifetime.IsCancellationRequested) return;
            _updatingDisplay = true;
            try
            {
                DisplayChoice.Items.Clear();
                for (var index = 0; index < result.Displays.Count; index++)
                {
                    DisplayChoice.Items.Add(new DisplayOption(index + 1, result.Displays[index]));
                }
                DisplayChoice.SelectedIndex = result.Displays.Count > 0 ? 0 : -1;
                if (option is not null)
                {
                    foreach (DisplayOption item in DisplayChoice.Items)
                    {
                        if (item.Reading.Id == option.Reading.Id) DisplayChoice.SelectedItem = item;
                    }
                }
                UpdateBrightnessSelection();
            }
            finally { _updatingDisplay = false; }
            DisplayStatus.Text = result.Status switch
            {
                DisplayBrightnessStatus.Available => apply ? "Brightness refreshed from Windows." : "Display brightness is available.",
                DisplayBrightnessStatus.NotConfirmed => "Windows did not confirm the requested brightness. Refresh to check the current value.",
                DisplayBrightnessStatus.Unsupported => "Windows reports no supported brightness control for this display.",
                DisplayBrightnessStatus.Busy => "A previous display request is still running. Try again later.",
                DisplayBrightnessStatus.TimedOut => "Windows did not respond in time. A requested change may still be processing. Refresh to check.",
                _ => "Display brightness is unavailable. Check Windows display support and try Refresh."
            };
        }
        catch (OperationCanceledException) when (_lifetime.IsCancellationRequested) { }
        finally
        {
            _displayBusy = false;
            RefreshBrightnessButton.IsEnabled = true;
            UpdateApplyButton();
        }
    }

    private void OnDisplayChoiceChanged(object sender, SelectionChangedEventArgs e)
    {
        if (_initialized && !_updatingDisplay) UpdateBrightnessSelection();
    }

    private void UpdateBrightnessSelection()
    {
        if (DisplayChoice.SelectedItem is DisplayOption option)
        {
            BrightnessSlider.Value = option.Reading.Percent;
        }
        else BrightnessSlider.Value = 0;
        BrightnessSlider.IsEnabled = DisplayChoice.SelectedItem is DisplayOption;
        UpdateApplyButton();
    }

    private void OnBrightnessChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        if (!_initialized) return;
        var requested = (int)e.NewValue;
        var level = DisplayChoice.SelectedItem is DisplayOption option
            ? DisplayBrightnessService.NearestLevel(option.Reading.Levels, requested) : null;
        BrightnessValue.Text = level is int supported ? $"Supported level {supported}%" : "No display selected";
        UpdateApplyButton();
    }

    private void UpdateApplyButton()
    {
        if (!_initialized) return;
        ApplyBrightnessButton.IsEnabled = !_displayBusy && DisplayChoice.SelectedItem is DisplayOption option
            && DisplayBrightnessService.NearestLevel(option.Reading.Levels, (int)BrightnessSlider.Value) is int level
            && level != option.Reading.Percent;
    }

    private async void OnExportSummary(object sender, RoutedEventArgs e)
    {
        var dialog = new Microsoft.Win32.SaveFileDialog { Title = "Export support summary", FileName = "MARK33-support.txt", Filter = "Text files (*.txt)|*.txt", DefaultExt = ".txt" };
        if (dialog.ShowDialog(this) != true) return;
        try
        {
            var report = DesktopSupportReport.Create(SavedPreferences, AppearancePalette.Current, _status);
            await File.WriteAllTextAsync(dialog.FileName, report);
            ExportStatus.Text = "Support summary saved.";
        }
        catch (Exception exception) when (exception is IOException or UnauthorizedAccessException or ArgumentException)
        {
            ExportStatus.Text = "The summary could not be saved. Choose another location and try again.";
        }
    }

    protected override void OnClosing(CancelEventArgs e)
    {
        if (_saving) e.Cancel = true;
        base.OnClosing(e);
    }

    protected override void OnClosed(EventArgs e)
    {
        _lifetime.Cancel();
        _lifetime.Dispose();
        base.OnClosed(e);
    }

    private sealed record DisplayOption(int Number, DisplayBrightnessReading Reading)
    {
        public override string ToString() => $"Display {Number} · {Reading.Percent}%";
    }
}
