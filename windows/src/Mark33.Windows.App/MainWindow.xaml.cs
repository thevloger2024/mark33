using System.ComponentModel;
using System.Text.Json;
using System.Windows;
using System.Windows.Media;
using Mark33.Windows.App.Services;
using WinForms = System.Windows.Forms;

namespace Mark33.Windows.App;

public partial class MainWindow : Window
{
    private readonly CoreEngineClient _core = new();
    private WinForms.NotifyIcon? _trayIcon;
    private bool _exitRequested;
    private bool _shutdownInProgress;
    private bool _shutdownComplete;

    public MainWindow()
    {
        InitializeComponent();
        Loaded += OnLoaded;
        StateChanged += OnWindowStateChanged;
        Closing += OnWindowClosing;
        ConfigureTrayIcon();
    }

    private async void OnLoaded(object sender, RoutedEventArgs e)
    {
        var startResult = await _core.StartAsync();

        if (!startResult.Started)
        {
            SetCoreStatus("Core engine unavailable", startResult.Message, "#E7B566");
            return;
        }

        try
        {
            var response = await _core.SendCommandAsync("health", new { }, TimeSpan.FromSeconds(4));
            if (!response.Ok || response.Data is not JsonElement data)
            {
                SetCoreStatus(
                    "Core engine needs attention",
                    response.Error?.Message ?? "The core did not return a valid health response.",
                    "#E7B566");
                return;
            }

            var status = data.TryGetProperty("status", out var statusValue)
                ? statusValue.GetString() ?? "unknown"
                : "unknown";
            var version = data.TryGetProperty("version", out var versionValue)
                ? versionValue.GetString() ?? "—"
                : "—";

            CoreVersionText.Text = version;
            if (string.Equals(status, "ready", StringComparison.OrdinalIgnoreCase))
            {
                SetCoreStatus("Core engine ready", "Rust sidecar is running. No phone is paired yet.", "#58D6B0");
            }
            else
            {
                SetCoreStatus("Core engine not ready", $"Reported core state: {status}", "#E7B566");
            }
        }
        catch (Exception exception) when (exception is TimeoutException or IOException or InvalidOperationException)
        {
            SetCoreStatus("Core communication failed", exception.Message, "#E07A7A");
        }
    }

    private void SetCoreStatus(string title, string detail, string color)
    {
        CoreStatusText.Text = title;
        CoreStatusDetail.Text = detail;
        CoreStatusDot.Fill = color switch
        {
            "#58D6B0" => new SolidColorBrush(Color.FromRgb(0x58, 0xD6, 0xB0)),
            "#E07A7A" => new SolidColorBrush(Color.FromRgb(0xE0, 0x7A, 0x7A)),
            _ => new SolidColorBrush(Color.FromRgb(0xE7, 0xB5, 0x66))
        };
    }

    private void ConfigureTrayIcon()
    {
        var menu = new WinForms.ContextMenuStrip();
        var openItem = new WinForms.ToolStripMenuItem("Open MARK 33");
        var exitItem = new WinForms.ToolStripMenuItem("Exit MARK 33");

        openItem.Click += (_, _) => RestoreFromTray();
        exitItem.Click += (_, _) =>
        {
            _exitRequested = true;
            Close();
        };

        menu.Items.Add(openItem);
        menu.Items.Add(new WinForms.ToolStripSeparator());
        menu.Items.Add(exitItem);

        _trayIcon = new WinForms.NotifyIcon
        {
            Icon = System.Drawing.SystemIcons.Application,
            Text = "MARK 33 Companion",
            ContextMenuStrip = menu,
            Visible = false
        };
        _trayIcon.DoubleClick += (_, _) => RestoreFromTray();
    }

    private void OnWindowStateChanged(object? sender, EventArgs e)
    {
        if (WindowState == WindowState.Minimized)
        {
            Hide();
            if (_trayIcon is not null)
            {
                _trayIcon.Visible = true;
                _trayIcon.ShowBalloonTip(
                    1500,
                    "MARK 33 is still running",
                    "The companion has moved to the system tray.",
                    WinForms.ToolTipIcon.Info);
            }
        }
    }

    private void RestoreFromTray()
    {
        Show();
        WindowState = WindowState.Normal;
        Activate();

        if (_trayIcon is not null)
        {
            _trayIcon.Visible = false;
        }
    }

    private async void OnWindowClosing(object? sender, CancelEventArgs e)
    {
        if (!_exitRequested)
        {
            e.Cancel = true;
            Hide();
            if (_trayIcon is not null)
            {
                _trayIcon.Visible = true;
            }

            return;
        }

        if (_shutdownComplete)
        {
            return;
        }

        e.Cancel = true;
        if (_shutdownInProgress)
        {
            return;
        }

        _shutdownInProgress = true;
        try
        {
            await _core.StopAsync(TimeSpan.FromSeconds(3));
        }
        catch (Exception exception) when (exception is IOException or InvalidOperationException or TimeoutException)
        {
            // The UI must still be able to exit if the helper has already failed.
        }
        finally
        {
            _trayIcon?.Dispose();
            _shutdownComplete = true;
            Application.Current.Shutdown();
        }
    }
}
