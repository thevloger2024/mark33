using System.IO;
using System.Windows;
using Mark33.Windows.App.Services;

namespace Mark33.Windows.App;

public partial class DesktopDiagnosticsWindow : Window
{
    private readonly DesktopPreferences _preferences;
    private readonly Func<DesktopStatusSnapshot> _getStatus;
    private readonly Action _openCoreControls;
    private readonly CancellationTokenSource _lifetime = new();
    private readonly DisplayBrightnessService _brightness = new();
    private bool _refreshing;

    public DesktopDiagnosticsWindow(DesktopPreferences preferences, Func<DesktopStatusSnapshot> getStatus, Action openCoreControls)
    {
        _preferences = preferences;
        _getStatus = getStatus;
        _openCoreControls = openCoreControls;
        InitializeComponent();
        RefreshStatus();
        Loaded += async (_, _) => await RefreshDisplayAsync();
    }

    private void RefreshStatus(DisplayBrightnessStatus? displayStatus = null)
    {
        var status = _getStatus() with { DisplayStatus = displayStatus };
        ToolStatusText.Text = status.ToolStatus;
        SummaryText.Text = DesktopSupportReport.Create(_preferences, AppearancePalette.Current, status);
    }

    private async Task RefreshDisplayAsync()
    {
        if (_refreshing) return;
        _refreshing = true;
        try
        {
            var result = await _brightness.ReadAsync(_lifetime.Token);
            if (!_lifetime.IsCancellationRequested) RefreshStatus(result.Status);
        }
        catch (OperationCanceledException) when (_lifetime.IsCancellationRequested) { }
        finally { _refreshing = false; }
    }

    private async void OnRefresh(object sender, RoutedEventArgs e) => await RefreshDisplayAsync();
    private void OnClose(object sender, RoutedEventArgs e) => Close();

    protected override void OnClosed(EventArgs e)
    {
        _lifetime.Cancel();
        _lifetime.Dispose();
        base.OnClosed(e);
    }

    private void OnOpenCore(object sender, RoutedEventArgs e)
    {
        Close();
        _openCoreControls();
    }

    private async void OnExport(object sender, RoutedEventArgs e)
    {
        var dialog = new Microsoft.Win32.SaveFileDialog
        {
            Title = "Export support summary", FileName = "MARK33-support.txt",
            Filter = "Text files (*.txt)|*.txt", DefaultExt = ".txt"
        };
        if (dialog.ShowDialog(this) != true) return;
        try
        {
            await File.WriteAllTextAsync(dialog.FileName, SummaryText.Text);
            ExportStatus.Text = "Support summary saved.";
        }
        catch (Exception exception) when (exception is IOException or UnauthorizedAccessException or ArgumentException)
        {
            ExportStatus.Text = "The summary could not be saved. Choose another location and try again.";
        }
    }
}
