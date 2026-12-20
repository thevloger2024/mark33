using System.IO;
using System.Windows;
using Mark33.Windows.App.Services;

namespace Mark33.Windows.App;

public partial class DesktopDiagnosticsWindow : Window
{
    private readonly DesktopPreferences _preferences;
    private readonly Func<DesktopStatusSnapshot> _getStatus;
    private readonly Action _openCoreControls;

    public DesktopDiagnosticsWindow(DesktopPreferences preferences, Func<DesktopStatusSnapshot> getStatus, Action openCoreControls)
    {
        _preferences = preferences;
        _getStatus = getStatus;
        _openCoreControls = openCoreControls;
        InitializeComponent();
        RefreshStatus();
    }

    private void RefreshStatus()
    {
        var status = _getStatus();
        ToolStatusText.Text = status.ToolStatus;
        SummaryText.Text = DesktopSupportReport.Create(_preferences, AppearancePalette.Current, status);
    }

    private void OnRefresh(object sender, RoutedEventArgs e) => RefreshStatus();
    private void OnClose(object sender, RoutedEventArgs e) => Close();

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
