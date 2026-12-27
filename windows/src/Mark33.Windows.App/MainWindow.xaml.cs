using System.ComponentModel;
using System.IO;
using System.Text;
using System.Text.Json;
using System.Windows;
using System.Windows.Media.Imaging;
using System.Windows.Threading;
using Mark33.Windows.App.Services;
using Mark33.Windows.App.Services.Pairing;
using QRCoder;
using WinForms = System.Windows.Forms;

namespace Mark33.Windows.App;

public partial class MainWindow : Window
{
    private readonly CoreEngineClient _core = new();
    private readonly PhoneToolService _phoneTools = new();
    private readonly PhoneFileTransferService _phoneFileTransfer;
    private readonly PhoneDeviceStatusService _phoneDeviceStatusService;
    private readonly PhoneDeviceIdentityService _phoneDeviceIdentityService;
    private readonly PhoneScreenCaptureService _phoneScreenCaptureService;
    private readonly WindowsTelemetryService _windowsTelemetryService = new();
    private readonly IPairingService _pairingService = new PairingService();
    private readonly CancellationTokenSource _phoneToolsCancellation = new();
    private readonly PhoneFileTransferCancellationPolicy _phoneFileTransferCancellation = new();
    private readonly TaskCompletionSource<bool> _loadCompleted = new(
        TaskCreationOptions.RunContinuationsAsynchronously);
    private WinForms.NotifyIcon? _trayIcon;
    private WinForms.ContextMenuStrip? _trayMenu;
    private bool _loadStarted;
    private DesktopPreferences _desktopPreferences = new();
    private Task<DesktopPreferences>? _desktopPreferencesLoad;
    private bool _desktopPreferencesLoaded;
    private readonly CoreRecoveryPolicy _coreRecoveryPolicy = new();
    private CancellationTokenSource? _coreRecoveryCancellation;
    private Task? _coreRecoveryTask;
    private bool _powerEventsSubscribed;
    private bool _exitRequested;
    private bool _shutdownInProgress;
    private bool _shutdownComplete;
    private bool _isSmokeTest;
    private bool _smokeTestPassed;
    private bool _coreRestartInProgress;
    private DiagnosticSnapshot _lastDiagnostics = DiagnosticSnapshot.Unavailable;
    private readonly TaskCompletionSource<bool> _coreExitObserved = new(
        TaskCreationOptions.RunContinuationsAsynchronously);
    private PairingOfferEnvelope? _pendingPairingOffer;
    private PairingOffer? _pendingAndroidOffer;
    private PairingChallenge? _pendingAndroidChallenge;
    private string? _verifiedAndroidDeviceId;
    private PairingChallenge? _pendingWindowsProofChallenge;
    private string? _windowsSignedProofJson;
    private DispatcherTimer? _pairingCountdownTimer;
    private DateTimeOffset _pairingExpiresAt;

    public MainWindow()
    {
        InitializeComponent();
        AppearanceComboBox.SelectedIndex = AppearancePalette.Current == AppearanceTheme.Light ? 1 : 0;
        UpdateAppearanceStatus(saved: true);
        _phoneFileTransfer = new PhoneFileTransferService(_phoneTools);
        _phoneDeviceStatusService = new PhoneDeviceStatusService(_phoneTools);
        _phoneDeviceIdentityService = new PhoneDeviceIdentityService(_phoneTools);
        _phoneScreenCaptureService = new PhoneScreenCaptureService(_phoneTools);
        _phoneTools.ScreenMirrorExited += OnPhoneScreenMirrorExited;
        _core.ProcessExited += OnCoreProcessExited;
        Loaded += OnLoaded;
        StateChanged += OnWindowStateChanged;
        Closing += OnWindowClosing;
        ConfigureTrayIcon();
        try
        {
            Microsoft.Win32.SystemEvents.PowerModeChanged += OnPowerModeChanged;
            _powerEventsSubscribed = true;
        }
        catch (Exception exception) when (exception is InvalidOperationException or System.ComponentModel.Win32Exception)
        {
            DiagnosticLog.RecordException(exception, "PowerEvents");
        }
    }

    private void OnAppearanceChanged(object sender, System.Windows.Controls.SelectionChangedEventArgs e)
    {
        if (sender is not System.Windows.Controls.ComboBox combo || combo.SelectedIndex is < 0 or > 1)
        {
            return;
        }

        var theme = combo.SelectedIndex == 1 ? AppearanceTheme.Light : AppearanceTheme.Dark;
        if (theme == AppearancePalette.Current)
        {
            return;
        }

        var saved = AppearancePalette.Change(theme);
        UpdateAppearanceStatus(saved);
    }

    private void UpdateAppearanceStatus(bool saved)
    {
        AppearanceStatus.Text = !saved
            ? "Appearance could not be saved for the next launch."
            : !AppearancePalette.ControlThemeAvailable
                ? "Some controls are using the default Windows style."
                : string.Empty;
        AppearanceStatus.Visibility = string.IsNullOrEmpty(AppearanceStatus.Text)
            ? Visibility.Collapsed
            : Visibility.Visible;
    }

    private async void OnLoaded(object sender, RoutedEventArgs e)
    {
        if (_loadStarted)
        {
            return;
        }

        _loadStarted = true;
        try
        {
            await EnsureDesktopPreferencesAsync();
            await StartCoreAsync(restart: false);
        }
        finally
        {
            _loadCompleted.TrySetResult(true);
        }
        if (!_desktopPreferences.SetupGuideSeen && IsVisible &&
            !Environment.GetCommandLineArgs().Contains("--w0-smoke-test", StringComparer.OrdinalIgnoreCase))
        {
            OnOpenSetupGuide(this, new RoutedEventArgs());
        }
    }

    private async Task EnsureDesktopPreferencesAsync()
    {
        if (_desktopPreferencesLoaded) return;
        _desktopPreferencesLoad ??= DesktopPreferencesStore.LoadAsync(DesktopPreferencesStore.DefaultPath);
        var preferences = await _desktopPreferencesLoad;
        if (!_desktopPreferencesLoaded)
        {
            _desktopPreferences = preferences;
            _desktopPreferencesLoaded = true;
        }
    }

    private void OnNavigateOverview(object sender, RoutedEventArgs e)
    {
        WorkspaceScroll.ScrollToTop();
        Focus();
    }

    private void OnNavigateDevices(object sender, RoutedEventArgs e)
    {
        WorkspaceScroll.ScrollToTop();
        if (!AndroidDeviceComboBox.Focus()) ScanAndroidDevicesButton.Focus();
    }

    private void OnNavigateScreen(object sender, RoutedEventArgs e)
    {
        OpenPhoneScreenButton.BringIntoView();
        if (!OpenPhoneScreenButton.Focus()) ScanAndroidDevicesButton.Focus();
    }

    private void OnNavigateDiagnostics(object sender, RoutedEventArgs e)
    {
        var window = new DesktopDiagnosticsWindow(_desktopPreferences, GetDesktopStatus, OpenCoreControls) { Owner = this };
        window.ShowDialog();
    }

    private void OpenCoreControls()
    {
        DiagnosticsButton.BringIntoView();
        DiagnosticsButton.Focus();
    }

    private DesktopStatusSnapshot GetDesktopStatus() => new(_core.IsRunning,
        AndroidDeviceComboBox.SelectedItem is not null, OpenPhoneScreenButton.IsEnabled,
        _phoneFileTransferCancellation.CanCancel, AndroidToolsStatusText.Text,
        CoreVersionText.Text, File.Exists(Path.Combine(AppContext.BaseDirectory, "core", "mark33-core.exe")),
        PhoneToolFilesAvailable: File.Exists(Path.Combine(AppContext.BaseDirectory, "tools", "scrcpy", "adb.exe"))
            && File.Exists(Path.Combine(AppContext.BaseDirectory, "tools", "scrcpy", "scrcpy.exe")));

    private async void OnOpenSettings(object sender, RoutedEventArgs e)
    {
        await EnsureDesktopPreferencesAsync();
        if (_shutdownInProgress || _shutdownComplete) return;
        var window = new DesktopSettingsWindow(_desktopPreferences, GetDesktopStatus()) { Owner = this };
        if (window.ShowDialog() == true)
        {
            _desktopPreferences = window.SavedPreferences;
            AppearanceComboBox.SelectedIndex = AppearancePalette.Current == AppearanceTheme.Light ? 1 : 0;
            UpdateAppearanceStatus(saved: true);
        }
    }

    private async void OnOpenSetupGuide(object sender, RoutedEventArgs e)
    {
        var window = new SetupGuideWindow(GetSetupSteps, () => OnNavigateDevices(this, new RoutedEventArgs())) { Owner = this };
        window.ShowDialog();
        if (!_desktopPreferences.SetupGuideSeen)
        {
            var updated = _desktopPreferences with { SetupGuideSeen = true };
            _desktopPreferences = updated;
            IsEnabled = false;
            try
            {
                if (!await DesktopPreferencesStore.TrySaveAsync(DesktopPreferencesStore.DefaultPath, updated))
                {
                    System.Windows.MessageBox.Show(this, "The setup guide preference could not be saved. The guide may appear again after restart.",
                        "Coconut settings", MessageBoxButton.OK, MessageBoxImage.Warning);
                }
            }
            finally { IsEnabled = true; }
        }
    }

    private IReadOnlyList<SetupGuideStep> GetSetupSteps() =>
    [
        new("Welcome to Coconut", "Ready", "Use the Windows companion to view device status, share a USB phone screen and transfer files."),
        new("Windows companion", _core.IsRunning ? "Ready" : "Action required",
            _core.IsRunning ? "The local core is running." : "Use the existing core retry action in the workspace."),
        new("Core executable", File.Exists(Path.Combine(AppContext.BaseDirectory, "core", "mark33-core.exe")) ? "Present" : "Missing",
            "If the core is missing, extract the complete portable package or reinstall Coconut."),
        new("Bundled phone tools", "Review current status", AndroidToolsStatusText.Text),
        new("USB device", AndroidDeviceComboBox.SelectedItem is null ? "Not selected" : "Selected",
            AndroidDeviceComboBox.SelectedItem is null ? "Open the device workspace to scan and select a device." : "A device is selected in the workspace."),
        new("Screen sharing", _phoneTools.IsScreenRunning ? "Running" : OpenPhoneScreenButton.IsEnabled ? "Action available" : "Unavailable",
            _phoneTools.IsScreenRunning ? "A screen session is running." : OpenPhoneScreenButton.IsEnabled
                ? "The Open phone screen action is available in the workspace." : "Select an available USB device in the workspace first."),
        new("Application pairing", "Requires supported peer", "USB detection alone does not establish a Coconut paired session.")
    ];

    private async void OnCoreRetryClick(object sender, RoutedEventArgs e)
    {
        await CancelCoreRecoveryAsync();
        _coreRecoveryPolicy.Reset();
        await StartCoreAsync(restart: true);
    }

    private void OnPowerModeChanged(object? sender, Microsoft.Win32.PowerModeChangedEventArgs e)
    {
        try
        {
            _ = Dispatcher.InvokeAsync(() =>
            {
                if (e.Mode == Microsoft.Win32.PowerModes.Suspend) _coreRecoveryCancellation?.Cancel();
                if (e.Mode == Microsoft.Win32.PowerModes.Resume) _ = RecoverAfterResumeAsync();
            });
        }
        catch (InvalidOperationException) { }
    }

    private async Task RecoverAfterResumeAsync()
    {
        await CancelCoreRecoveryAsync();
        if (!_core.IsRunning) QueueCoreRecovery();
    }

    private void QueueCoreRecovery()
    {
        if (_isSmokeTest || _shutdownInProgress || _shutdownComplete || _exitRequested || _coreRecoveryTask is not null) return;
        _coreRecoveryCancellation = new CancellationTokenSource();
        _coreRecoveryTask = RunCoreRecoveryAsync(_coreRecoveryCancellation.Token);
    }

    private async Task RunCoreRecoveryAsync(CancellationToken cancellationToken)
    {
        await Task.Yield();
        try
        {
            while (!IsCoreReady && !_shutdownInProgress && !_shutdownComplete && !_exitRequested
                   && _coreRecoveryPolicy.TrySchedule(DateTimeOffset.UtcNow, out var delay))
            {
                await Task.Delay(delay, cancellationToken);
                if (IsCoreReady || _shutdownInProgress || _exitRequested) return;
                await StartCoreAsync(restart: true);
                if (IsCoreReady) return;
            }
            if (!_shutdownInProgress && !_shutdownComplete && !_exitRequested && !IsCoreReady)
                DiagnosticsStatusText.Text = "Automatic recovery has stopped. Use Retry core engine to try again.";
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested) { }
        finally
        {
            _coreRecoveryCancellation?.Dispose();
            _coreRecoveryCancellation = null;
            _coreRecoveryTask = null;
        }
    }

    private bool IsCoreReady => _core.IsRunning && CoreStatusText.Text == "Core engine ready";

    private async Task CancelCoreRecoveryAsync()
    {
        var recovery = _coreRecoveryTask;
        _coreRecoveryCancellation?.Cancel();
        if (recovery is not null) await recovery;
    }

    private async void OnScanAndroidDevicesClick(object sender, RoutedEventArgs e)
    {
        ScanAndroidDevicesButton.IsEnabled = false;
        AndroidToolsStatusText.Text = "Verifying bundled tools and scanning USB devices…";
        PhoneConnectionTitleText.Text = "Scanning Android devices…";
        PhoneConnectionDetailText.Text = "Only the fixed ADB device-list command is being used.";
        try
        {
            var result = await _phoneTools.ScanDevicesAsync(_phoneToolsCancellation.Token);
            AndroidDeviceComboBox.ItemsSource = result.Devices;
            AndroidDeviceComboBox.SelectedIndex = result.Devices.Count == 1 ? 0 : -1;
            AndroidToolsStatusText.Text = result.Message;

            if (!result.Succeeded)
            {
                PhoneConnectionTitleText.Text = "ADB tools unavailable";
                PhoneConnectionDetailText.Text = "The bundled ADB/scrcpy package could not be verified or the local scan failed.";
            }
            else if (result.Devices.Count == 0)
            {
                PhoneConnectionTitleText.Text = "No Android device detected";
                PhoneConnectionDetailText.Text = "Connect the phone by USB, unlock it, enable USB debugging and accept this computer's RSA authorization prompt.";
            }
            else
            {
                var usbCount = result.Devices.Count(device => device.IsUsb);
                var authorizedCount = result.Devices.Count(device => device.CanOpenScreen);
                PhoneConnectionTitleText.Text = $"{result.Devices.Count} device(s) detected · {authorizedCount} authorized USB";
                PhoneConnectionDetailText.Text = usbCount == 0
                    ? "No USB transport was reported. Wireless ADB/emulator entries are shown but cannot start this USB screen tool."
                    : "Select an authorized USB device to open its screen. ADB authorization does not create a MARK 33 trusted pairing.";
            }

            UpdatePhoneToolActions();
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "AndroidDeviceScan");
            AndroidToolsStatusText.Text = DiagnosticLog.GetUserFacingMessage(exception);
            PhoneConnectionTitleText.Text = "Device scan failed";
            PhoneConnectionDetailText.Text = "Check the USB cable, USB debugging, device authorization and the bundled tool package.";
        }
        finally
        {
            ScanAndroidDevicesButton.IsEnabled = true;
            UpdatePhoneToolActions();
        }
    }

    private void OnAndroidDeviceSelectionChanged(object sender, System.Windows.Controls.SelectionChangedEventArgs e)
    {
        PhoneScreenshotStatusText.Text = "Select this phone and press Save phone screenshot to capture it.";
        PhoneIdentityTitleText.Text = "Device: refresh required for the selected phone";
        PhoneIdentityBuildText.Text = "Android release and API level have not been read for this selection.";
        PhoneIdentitySecurityPatchText.Text = "Security patch: not refreshed";
        PhoneIdentityRefreshTimeText.Text = "No background polling; refresh is manual.";
        PhoneBatteryStatusText.Text = "Battery: refresh required for the selected phone";
        PhoneBatteryDetailsText.Text = "Charging, temperature and voltage have not been read for this selection.";
        PhoneStorageStatusText.Text = "Shared storage: refresh required for the selected phone";
        PhoneStorageDetailsText.Text = "Used and free space have not been read for this selection.";
        PhoneStatusRefreshTimeText.Text = "No background polling; refresh is manual.";
        UpdatePhoneToolActions();
        if (AndroidDeviceComboBox.SelectedItem is AndroidDeviceInfo selected)
        {
            PhoneConnectionDetailText.Text = selected.CanOpenScreen
                ? "ADB authorized over USB. This is not yet a MARK 33 secure paired session."
                : $"Device state: {selected.State}; transport: {(selected.IsUsb ? "USB" : "network/other")}. Only authorized USB devices can open a screen.";
        }
    }

    private async void OnOpenPhoneScreenClick(object sender, RoutedEventArgs e)
    {
        if (AndroidDeviceComboBox.SelectedItem is not AndroidDeviceInfo selected || !selected.CanOpenScreen)
        {
            AndroidToolsStatusText.Text = "Select an ADB-authorized USB device first.";
            return;
        }

        OpenPhoneScreenButton.IsEnabled = false;
        QuickOpenPhoneScreenButton.IsEnabled = false;
        AndroidToolsStatusText.Text = "Rechecking device authorization and starting screen sharing…";
        try
        {
            var result = await _phoneTools.StartScreenMirrorAsync(selected.Serial, _phoneToolsCancellation.Token);
            AndroidToolsStatusText.Text = result.Message;
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "StartPhoneScreen");
            AndroidToolsStatusText.Text = DiagnosticLog.GetUserFacingMessage(exception);
        }
        finally
        {
            UpdatePhoneToolActions();
        }
    }

    private void OnPhoneScreenMirrorExited(object? sender, PhoneScrcpyExitedEventArgs eventArgs)
    {
        if (_shutdownInProgress || _shutdownComplete
            || Dispatcher.HasShutdownStarted || Dispatcher.HasShutdownFinished)
        {
            return;
        }

        DiagnosticLog.RecordDiagnostic(
            "SCRCPY_PROCESS_EXITED",
            eventArgs.ExitCode == 0 ? "INFO" : "WARNING",
            "ScreenMirror",
            eventArgs.ExitCode == 0 ? "NormalExit" : "UnexpectedExit");

        try
        {
            _ = Dispatcher.InvokeAsync(() =>
            {
                if (_shutdownInProgress || _shutdownComplete)
                {
                    return;
                }

                AndroidToolsStatusText.Text = eventArgs.ExitCode == 0
                    ? "The phone screen window was closed."
                    : $"The phone screen process exited (code {eventArgs.ExitCode}). You can open it again after checking the USB connection.";
                UpdatePhoneToolActions();
            });
        }
        catch (InvalidOperationException exception)
        {
            DiagnosticLog.RecordException(exception, "ScrcpyExitUiDispatch");
        }
    }

    private async void OnStopPhoneScreenClick(object sender, RoutedEventArgs e)
    {
        StopPhoneScreenButton.IsEnabled = false;
        AndroidToolsStatusText.Text = "Stopping the screen-sharing process…";
        try
        {
            var result = await _phoneTools.StopScreenMirrorAsync();
            AndroidToolsStatusText.Text = result.Message;
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "StopPhoneScreen");
            AndroidToolsStatusText.Text = DiagnosticLog.GetUserFacingMessage(exception);
        }
        finally
        {
            UpdatePhoneToolActions();
        }
    }

    private async void OnRefreshWindowsTelemetryClick(object sender, RoutedEventArgs e)
    {
        RefreshWindowsTelemetryButton.IsEnabled = false;
        WindowsTelemetryRefreshTimeText.Text =
            "Sampling local Windows counters for one second. This is a manual refresh only.";

        try
        {
            var snapshot = await _windowsTelemetryService.RefreshAsync(_phoneToolsCancellation.Token);

            var battery = snapshot.BatteryPercent is { } percent
                ? $"{percent}%"
                : "unavailable (desktop/no battery or unsupported)";
            WindowsPowerStatusText.Text =
                $"Battery: {battery} · AC power: {snapshot.PowerLineStatus} · {snapshot.BatteryChargeStatus}";

            WindowsStorageStatusText.Text =
                snapshot.SystemDriveTotalBytes is { } total
                    && snapshot.SystemDriveFreeBytes is { } free
                    ? $"{snapshot.SystemDrive} free: {FormatTelemetryBytes(free)} / {FormatTelemetryBytes(total)}"
                    : $"{snapshot.SystemDrive}: unavailable";

            WindowsNetworkStatusText.Text =
                $"Network: {snapshot.NetworkStatus} · Type: {snapshot.NetworkType}";
            WindowsNetworkRateText.Text =
                $"↓ {FormatTelemetryRate(snapshot.DownloadBytesPerSecond)} · ↑ {FormatTelemetryRate(snapshot.UploadBytesPerSecond)}";

            WindowsTelemetryCapabilitiesText.Text =
                $"Wi-Fi signal: {snapshot.WifiSignalStatus} · Display brightness: Settings → Display";
            WindowsTelemetryRefreshTimeText.Text =
                $"Captured: {snapshot.CapturedAtUtc.ToLocalTime():dd MMM yyyy, HH:mm:ss} · manual refresh; no polling.";
        }
        catch (OperationCanceledException) when (_phoneToolsCancellation.IsCancellationRequested)
        {
            WindowsTelemetryRefreshTimeText.Text = "Windows telemetry refresh cancelled during app shutdown.";
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "WindowsTelemetryRefresh");
            WindowsTelemetryRefreshTimeText.Text = DiagnosticLog.GetUserFacingMessage(exception);
        }
        finally
        {
            RefreshWindowsTelemetryButton.IsEnabled = true;
        }
    }

    private static string FormatTelemetryBytes(long bytes)
    {
        string[] units = ["B", "KiB", "MiB", "GiB", "TiB"];
        var value = (double)bytes;
        var unit = 0;
        while (value >= 1024 && unit < units.Length - 1)
        {
            value /= 1024;
            unit++;
        }

        return $"{value:N1} {units[unit]}";
    }

    private static string FormatTelemetryRate(double? bytesPerSecond) =>
        bytesPerSecond is { } value
            ? $"{FormatTelemetryBytes((long)Math.Min(value, long.MaxValue))}/s"
            : "unavailable";

    private void UpdatePhoneToolActions()
    {
        var selected = AndroidDeviceComboBox.SelectedItem as AndroidDeviceInfo;
        var canOpen = selected?.CanOpenScreen == true && !_phoneTools.IsScreenRunning
            && !_shutdownInProgress && !_shutdownComplete;
        OpenPhoneScreenButton.IsEnabled = canOpen;
        QuickOpenPhoneScreenButton.IsEnabled = canOpen;
        StopPhoneScreenButton.IsEnabled = _phoneTools.IsScreenRunning
            && !_shutdownInProgress && !_shutdownComplete;

        var transferActive = _phoneFileTransferCancellation.IsActive;
        var canTransfer = selected?.CanOpenScreen == true
            && !transferActive && !_shutdownInProgress && !_shutdownComplete;
        RefreshPhoneFilesButton.IsEnabled = canTransfer;
        SendPhoneFileButton.IsEnabled = canTransfer;
        ReceivePhoneFileButton.IsEnabled = canTransfer
            && PhoneFilesListBox.SelectedItem is PhoneDownloadFile;
        CancelPhoneFileTransferButton.IsEnabled = transferActive
            && _phoneFileTransferCancellation.CanCancel
            && !_shutdownInProgress && !_shutdownComplete;
        RefreshPhoneStatusButton.IsEnabled = canTransfer;
        RefreshPhoneIdentityButton.IsEnabled = canTransfer;
        CapturePhoneScreenshotButton.IsEnabled = canTransfer;

        // Pairing button: enabled when core is running, not shutting down, and no pairing in progress
        var pairingInProgress = PairingSection.Visibility == Visibility.Visible
            || PairingConfirmSection.Visibility == Visibility.Visible
            || PairingCompleteSection.Visibility == Visibility.Visible;
        var canPair = _core.IsRunning && !_shutdownInProgress && !_shutdownComplete && !pairingInProgress;
        StartPairingButton.IsEnabled = canPair;
    }

    private async void OnCapturePhoneScreenshotClick(object sender, RoutedEventArgs e)
    {
        if (AndroidDeviceComboBox.SelectedItem is not AndroidDeviceInfo selected || !selected.CanOpenScreen)
        {
            PhoneScreenshotStatusText.Text = "Select an ADB-authorized USB phone first.";
            return;
        }

        using var dialog = new WinForms.SaveFileDialog
        {
            Title = "Save the phone screenshot to this PC",
            FileName = $"MARK33-screenshot-{DateTime.Now:yyyyMMdd-HHmmss}.png",
            Filter = "PNG image (*.png)|*.png",
            DefaultExt = "png",
            AddExtension = true,
            OverwritePrompt = false,
            CheckPathExists = true
        };

        if (dialog.ShowDialog() != WinForms.DialogResult.OK)
        {
            return;
        }

        CapturePhoneScreenshotButton.IsEnabled = false;
        PhoneScreenshotStatusText.Text = "Capturing the current phone screen and validating PNG data…";
        try
        {
            var result = await _phoneScreenCaptureService.CaptureAndSaveAsync(
                selected.Serial,
                dialog.FileName,
                _phoneToolsCancellation.Token);
            PhoneScreenshotStatusText.Text = result.Message;
        }
        catch (OperationCanceledException) when (_phoneToolsCancellation.IsCancellationRequested)
        {
            PhoneScreenshotStatusText.Text = "Screenshot capture cancelled during app shutdown.";
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "PhoneScreenshot");
            PhoneScreenshotStatusText.Text = DiagnosticLog.GetUserFacingMessage(exception);
        }
        finally
        {
            UpdatePhoneToolActions();
        }
    }

    private async void OnRefreshPhoneIdentityClick(object sender, RoutedEventArgs e)
    {
        if (AndroidDeviceComboBox.SelectedItem is not AndroidDeviceInfo selected || !selected.CanOpenScreen)
        {
            PhoneIdentityRefreshTimeText.Text = "Select an ADB-authorized USB phone first.";
            return;
        }

        RefreshPhoneIdentityButton.IsEnabled = false;
        PhoneIdentityRefreshTimeText.Text = "Reading public Android product/build properties…";
        try
        {
            var result = await _phoneDeviceIdentityService.RefreshAsync(
                selected.Serial, _phoneToolsCancellation.Token);

            if (result.Identity is { } identity)
            {
                PhoneIdentityTitleText.Text = $"Device: {identity.DisplayName}";
                PhoneIdentityBuildText.Text =
                    $"Android {identity.AndroidVersion} · API {identity.ApiLevel}";
                PhoneIdentitySecurityPatchText.Text =
                    $"Security patch: {identity.SecurityPatch}";
            }
            else
            {
                PhoneIdentityTitleText.Text = "Device information: unavailable";
                PhoneIdentityBuildText.Text = result.Message;
                PhoneIdentitySecurityPatchText.Text = "Security patch: not available";
            }

            PhoneIdentityRefreshTimeText.Text = result.Succeeded
                ? $"Last refreshed: {DateTimeOffset.Now:dd MMM yyyy, HH:mm:ss}"
                : result.Message;
        }
        catch (OperationCanceledException) when (_phoneToolsCancellation.IsCancellationRequested)
        {
            PhoneIdentityRefreshTimeText.Text = "Device information refresh cancelled during app shutdown.";
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "PhoneIdentityRefresh");
            PhoneIdentityRefreshTimeText.Text = DiagnosticLog.GetUserFacingMessage(exception);
        }
        finally
        {
            UpdatePhoneToolActions();
        }
    }

    private async void OnRefreshPhoneStatusClick(object sender, RoutedEventArgs e)
    {
        if (AndroidDeviceComboBox.SelectedItem is not AndroidDeviceInfo selected || !selected.CanOpenScreen)
        {
            PhoneStatusRefreshTimeText.Text = "Select an ADB-authorized USB phone first.";
            return;
        }

        RefreshPhoneStatusButton.IsEnabled = false;
        PhoneStatusRefreshTimeText.Text = "Reading battery and /sdcard storage. No background polling is running.";
        try
        {
            var result = await _phoneDeviceStatusService.RefreshAsync(
                selected.Serial, _phoneToolsCancellation.Token);

            if (result.Battery is { } battery)
            {
                PhoneBatteryStatusText.Text = $"Battery: {battery.LevelPercent}% · {battery.Status}";
                var temperature = battery.TemperatureCelsius is { } value
                    ? $"{value:N1} °C"
                    : "not reported";
                var voltage = battery.VoltageMillivolts is { } millivolts
                    ? $"{millivolts:N0} mV"
                    : "not reported";
                var technology = battery.Technology ?? "not reported";
                PhoneBatteryDetailsText.Text =
                    $"Power: {battery.Charger} · Temperature: {temperature} · Voltage: {voltage} · {technology}";
            }
            else
            {
                PhoneBatteryStatusText.Text = "Battery: unavailable";
                PhoneBatteryDetailsText.Text = result.Message;
            }

            if (result.Storage is { } storage)
            {
                PhoneStorageStatusText.Text =
                    $"Shared storage: {storage.UsedPercent}% used · {storage.TotalGiB:N2} GiB total";
                PhoneStorageDetailsText.Text =
                    $"Used: {storage.UsedGiB:N2} GiB · Free: {storage.FreeGiB:N2} GiB · Mount: {storage.MountPoint}";
            }
            else
            {
                PhoneStorageStatusText.Text = "Shared storage: unavailable";
                PhoneStorageDetailsText.Text = result.Message;
            }

            PhoneStatusRefreshTimeText.Text = result.Succeeded
                ? $"Last refreshed: {DateTimeOffset.Now:dd MMM yyyy, HH:mm:ss}"
                : result.Message;
        }
        catch (OperationCanceledException) when (_phoneToolsCancellation.IsCancellationRequested)
        {
            PhoneStatusRefreshTimeText.Text = "Phone status refresh cancelled during app shutdown.";
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "PhoneStatusRefresh");
            PhoneStatusRefreshTimeText.Text = DiagnosticLog.GetUserFacingMessage(exception);
        }
        finally
        {
            UpdatePhoneToolActions();
        }
    }

    private async void OnRefreshPhoneFilesClick(object sender, RoutedEventArgs e)
    {
        if (AndroidDeviceComboBox.SelectedItem is not AndroidDeviceInfo selected || !selected.CanOpenScreen)
        {
            PhoneFileTransferStatusText.Text = "Select an ADB-authorized USB phone first.";
            return;
        }

        RefreshPhoneFilesButton.IsEnabled = false;
        PhoneFileTransferStatusText.Text = "Reading the phone Downloads folder…";
        try
        {
            var result = await _phoneFileTransfer.ListPhoneDownloadsAsync(selected.Serial, _phoneToolsCancellation.Token);
            PhoneFilesListBox.ItemsSource = result.Files;
            PhoneFileTransferStatusText.Text = result.Message;
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "PhoneFileList");
            PhoneFileTransferStatusText.Text = DiagnosticLog.GetUserFacingMessage(exception);
        }
        finally
        {
            UpdatePhoneToolActions();
        }
    }

    private async void OnSendPhoneFileClick(object sender, RoutedEventArgs e)
    {
        if (AndroidDeviceComboBox.SelectedItem is not AndroidDeviceInfo selected || !selected.CanOpenScreen)
        {
            PhoneFileTransferStatusText.Text = "Select an ADB-authorized USB phone first.";
            return;
        }

        using var dialog = new WinForms.OpenFileDialog
        {
            Title = "Choose files to send to Android",
            Filter = "All files (*.*)|*.*",
            CheckFileExists = true,
            Multiselect = true
        };
        if (dialog.ShowDialog() != WinForms.DialogResult.OK)
        {
            return;
        }

        CancellationToken transferToken;
        try
        {
            transferToken = _phoneFileTransferCancellation.Begin(_phoneToolsCancellation.Token);
        }
        catch (InvalidOperationException)
        {
            PhoneFileTransferStatusText.Text = "Another phone file transfer is already active.";
            return;
        }

        SetFileTransferButtonsEnabled(false);
        CancelPhoneFileTransferButton.IsEnabled = true;
        PhoneFileTransferStatusText.Text = "Starting transfer…";
        try
        {
            var result = await FileTransferBatch.RunAsync(dialog.FileNames,
                (file, token) => _phoneFileTransfer.SendToPhoneAsync(selected.Serial, file, token),
                (index, total, file) => PhoneFileTransferStatusText.Text =
                    $"Sending {index} of {total}: {Path.GetFileName(file)}. Press Cancel transfer to stop.",
                transferToken);
            PhoneFileTransferStatusText.Text = result.Failure is null
                ? $"Sent {result.Completed} of {result.Total} files to phone Downloads."
                : $"Sent {result.Completed} of {result.Total} files. {Path.GetFileName(dialog.FileNames[result.Completed])}: {result.Failure} Check phone Downloads before retrying.";
            if (result.Completed > 0)
            {
                var refreshed = await _phoneFileTransfer.ListPhoneDownloadsAsync(selected.Serial, transferToken);
                if (refreshed.Succeeded)
                {
                    PhoneFilesListBox.ItemsSource = refreshed.Files;
                }
            }
        }
        catch (OperationCanceledException) when (transferToken.IsCancellationRequested)
        {
            PhoneFileTransferStatusText.Text = "Transfer cancelled. Verify phone Downloads if the final rename had already completed; partial staging files are cleaned up.";
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "PhoneFileSend");
            PhoneFileTransferStatusText.Text = DiagnosticLog.GetUserFacingMessage(exception);
        }
        finally
        {
            _phoneFileTransferCancellation.Complete();
            UpdatePhoneToolActions();
        }
    }

    private async void OnReceivePhoneFileClick(object sender, RoutedEventArgs e)
    {
        if (AndroidDeviceComboBox.SelectedItem is not AndroidDeviceInfo selected || !selected.CanOpenScreen)
        {
            PhoneFileTransferStatusText.Text = "Select an ADB-authorized USB phone first.";
            return;
        }

        var phoneFiles = PhoneFilesListBox.SelectedItems.Cast<PhoneDownloadFile>().ToArray();
        if (phoneFiles.Length == 0)
        {
            PhoneFileTransferStatusText.Text = "Select a file from the phone Downloads list first.";
            return;
        }

        string[] destinations;
        if (phoneFiles.Length == 1)
        {
            using var dialog = new WinForms.SaveFileDialog
            {
                Title = "Save phone file to this PC",
                FileName = phoneFiles[0].Name,
                InitialDirectory = _desktopPreferences.ReceiveFolder ?? string.Empty,
                Filter = "All files (*.*)|*.*",
                AddExtension = false,
                OverwritePrompt = false,
                CheckPathExists = true
            };
            if (dialog.ShowDialog() != WinForms.DialogResult.OK) return;
            destinations = [dialog.FileName];
        }
        else
        {
            using var dialog = new WinForms.FolderBrowserDialog
            {
                Description = "Choose a folder for the selected phone files",
                UseDescriptionForTitle = true
            };
            if (_desktopPreferences.ReceiveFolder is { } folder && Directory.Exists(folder))
                dialog.SelectedPath = folder;
            if (dialog.ShowDialog() != WinForms.DialogResult.OK) return;
            destinations = phoneFiles.Select(file => Path.Combine(dialog.SelectedPath, file.Name)).ToArray();
        }

        CancellationToken transferToken;
        try
        {
            transferToken = _phoneFileTransferCancellation.Begin(_phoneToolsCancellation.Token);
        }
        catch (InvalidOperationException)
        {
            PhoneFileTransferStatusText.Text = "Another phone file transfer is already active.";
            return;
        }

        SetFileTransferButtonsEnabled(false);
        CancelPhoneFileTransferButton.IsEnabled = true;
        PhoneFileTransferStatusText.Text = "Starting transfer…";
        try
        {
            var jobs = phoneFiles.Select((file, index) => (File: file, Destination: destinations[index])).ToArray();
            var result = await FileTransferBatch.RunAsync(jobs,
                (job, token) => File.Exists(job.Destination)
                    ? Task.FromResult(new PhoneFileTransferResult(false, "A destination file already exists. Choose another location."))
                    : _phoneFileTransfer.ReceiveFromPhoneAsync(selected.Serial, job.File.Name, job.Destination, token),
                (index, total, job) => PhoneFileTransferStatusText.Text =
                    $"Receiving {index} of {total}: {job.File.Name}. Press Cancel transfer to stop.",
                transferToken, (job, failure) =>
                {
                    if (File.Exists(job.Destination)) return false;
                    return System.Windows.MessageBox.Show(this,
                        $"{job.File.Name}: {failure}\n\nCheck the destination and resolve the issue before retrying this file once.",
                        "Retry failed receive?", MessageBoxButton.YesNo, MessageBoxImage.Question) == MessageBoxResult.Yes;
                });
            PhoneFileTransferStatusText.Text = result.Failure is null
                ? $"Received {result.Completed} of {result.Total} files."
                : $"Received {result.Completed} of {result.Total} files. {phoneFiles[result.Completed].Name}: {result.Failure}";
        }
        catch (OperationCanceledException) when (transferToken.IsCancellationRequested)
        {
            PhoneFileTransferStatusText.Text = "Transfer cancelled. Any partial PC file is removed when cleanup succeeds.";
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "PhoneFileReceive");
            PhoneFileTransferStatusText.Text = DiagnosticLog.GetUserFacingMessage(exception);
        }
        finally
        {
            _phoneFileTransferCancellation.Complete();
            UpdatePhoneToolActions();
        }
    }

    private void OnCancelPhoneFileTransferClick(object sender, RoutedEventArgs e)
    {
        if (_phoneFileTransferCancellation.TryCancel())
        {
            CancelPhoneFileTransferButton.IsEnabled = false;
            PhoneFileTransferStatusText.Text = "Cancelling transfer and cleaning up partial data…";
        }
    }

    private void OnPhoneFileSelectionChanged(object sender, System.Windows.Controls.SelectionChangedEventArgs e)
    {
        UpdatePhoneToolActions();
    }

    private void SetFileTransferButtonsEnabled(bool enabled)
    {
        RefreshPhoneFilesButton.IsEnabled = enabled;
        SendPhoneFileButton.IsEnabled = enabled;
        ReceivePhoneFileButton.IsEnabled = enabled
            && PhoneFilesListBox.SelectedItem is PhoneDownloadFile;
    }

    private void OnCoreProcessExited(string exitMessage)
    {
        if (_coreRestartInProgress || _shutdownInProgress || _shutdownComplete || _exitRequested)
        {
            return;
        }

        try
        {
            _ = Dispatcher.InvokeAsync(() =>
            {
                if (_coreRestartInProgress || _shutdownInProgress || _shutdownComplete || _exitRequested
                    || _core.IsRunning)
                {
                    return;
                }

                DiagnosticLog.RecordDiagnostic(
                    "CORE_PROCESS_EXITED",
                    "WARNING",
                    "CoreEngine",
                    "ProcessExit");
                DiagnosticLog.RecordException(new IOException(exitMessage), "CoreProcessExit");
                CoreVersionText.Text = "—";
                SetCoreStatus("Core engine stopped", exitMessage, "#E07A7A");
                DiagnosticsButton.IsEnabled = false;
                DiagnosticsCopyButton.IsEnabled = false;
                _lastDiagnostics = DiagnosticSnapshot.Unavailable with { CoreStatus = "Core engine stopped" };
                DiagnosticsCopyStatusText.Text = "Refresh diagnostics after the core has restarted.";
                DiagnosticsStatusText.Text = "The local Rust core stopped. Retry core startup to recover.";
                DiagnosticsDetailsText.Text = "No current local diagnostics are available. Phone status remains Not Paired.";
                DeviceControlStatusText.Text = "Device control: status unavailable";
                DiagnosticsCapabilitiesText.Text = "Core commands: unavailable";
                CoreRetryButton.Visibility = Visibility.Visible;
                CoreRetryButton.IsEnabled = true;
                _coreExitObserved.TrySetResult(true);
                QueueCoreRecovery();
            });
        }
        catch (InvalidOperationException)
        {
            // The WPF dispatcher may already be shutting down.
        }
    }

    private async Task StartCoreAsync(bool restart)
    {
        if (_shutdownInProgress || _shutdownComplete)
        {
            return;
        }

        _coreRestartInProgress = restart;
        CoreRetryButton.IsEnabled = false;
        CoreRetryButton.Visibility = Visibility.Collapsed;
        DiagnosticsButton.IsEnabled = false;
        DiagnosticsCopyButton.IsEnabled = false;
        DiagnosticsCopyStatusText.Text = "Available after a successful diagnostics refresh.";
        _lastDiagnostics = DiagnosticSnapshot.Unavailable with
        {
            CoreStatus = restart ? "Retrying core engine" : "Checking core engine"
        };
        CoreVersionText.Text = "—";
        var coreReady = false;

        try
        {
            if (restart && _core.IsRunning)
            {
                // Retry only the local Rust helper. This does not discover or contact a phone.
                await _core.StopAsync(TimeSpan.FromSeconds(2));
            }

            SetCoreStatus(
                restart ? "Retrying core engine…" : "Checking core engine…",
                "The Rust sidecar is checked independently from phone pairing.",
                "#E7B566");

            var startResult = await _core.StartAsync();
            if (!startResult.Started)
            {
                SetCoreStatus("Core engine unavailable", startResult.Message, "#E7B566");
                return;
            }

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
                SetCoreStatus(
                    "Core engine ready",
                    "Rust sidecar is healthy. Phone status remains Not Paired until a real trusted session exists.",
                    "#58D6B0");
                DiagnosticsButton.IsEnabled = true;
                await RefreshDiagnosticsAsync();
                coreReady = true;
            }
            else
            {
                SetCoreStatus("Core engine not ready", $"Reported core state: {status}", "#E7B566");
            }
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, restart ? "CoreRetry" : "CoreStartup");
            SetCoreStatus(
                "Core communication failed",
                DiagnosticLog.GetUserFacingMessage(exception),
                "#E07A7A");
        }
        finally
        {
            _coreRestartInProgress = false;
            CoreRetryButton.Visibility = coreReady ? Visibility.Collapsed : Visibility.Visible;
            CoreRetryButton.IsEnabled = !coreReady && !_shutdownInProgress && !_shutdownComplete;
            if (!coreReady) QueueCoreRecovery();
        }
    }

    internal async Task RunW0LifecycleSmokeTestAsync()
    {
        _isSmokeTest = true;
        try
        {
            await _loadCompleted.Task.WaitAsync(TimeSpan.FromSeconds(15));
            if (!_core.IsRunning || !string.Equals(
                    CoreStatusText.Text,
                    "Core engine ready",
                    StringComparison.Ordinal))
            {
                throw new InvalidOperationException("The WPF smoke test could not verify a ready Rust core.");
            }

            if (!IsVisible)
            {
                throw new InvalidOperationException("The WPF main window was not visible after startup.");
            }

            if (!DiagnosticsDetailsText.Text.Contains("Connection: disconnected", StringComparison.OrdinalIgnoreCase)
                || !DiagnosticsDetailsText.Text.Contains("Pairing: not_paired", StringComparison.OrdinalIgnoreCase))
            {
                throw new InvalidOperationException("The WPF smoke test could not verify the local core diagnostics snapshot.");
            }

            if (!DeviceControlStatusText.Text.Contains("not_configured", StringComparison.OrdinalIgnoreCase)
                || !DiagnosticsCapabilitiesText.Text.Contains("core.diagnostics", StringComparison.OrdinalIgnoreCase))
            {
                throw new InvalidOperationException("The WPF smoke test could not verify the core capability report.");
            }

            // Simulate the core stopping while the desktop app remains open.
            await _core.StopAsync(TimeSpan.FromSeconds(2));
            await _coreExitObserved.Task.WaitAsync(TimeSpan.FromSeconds(3));
            if (_core.IsRunning
                || CoreRetryButton.Visibility != Visibility.Visible
                || !CoreRetryButton.IsEnabled)
            {
                throw new InvalidOperationException("The WPF smoke test could not verify core-exit recovery UI.");
            }

            // Recover through the same local retry path exposed by the dashboard button.
            await StartCoreAsync(restart: true);
            if (!_core.IsRunning
                || !string.Equals(CoreStatusText.Text, "Core engine ready", StringComparison.Ordinal)
                || CoreRetryButton.Visibility != Visibility.Collapsed)
            {
                throw new InvalidOperationException("The WPF smoke test could not verify local core restart recovery.");
            }

            if (!DiagnosticsDetailsText.Text.Contains("Connection: disconnected", StringComparison.OrdinalIgnoreCase)
                || !DiagnosticsCapabilitiesText.Text.Contains("core.diagnostics", StringComparison.OrdinalIgnoreCase)
                || !DiagnosticsStatusText.Text.Contains("local core only", StringComparison.OrdinalIgnoreCase))
            {
                throw new InvalidOperationException("The WPF smoke test could not verify a fresh diagnostics snapshot after core restart.");
            }

            WindowState = WindowState.Minimized;
            await Task.Delay(250);
            if (IsVisible || _trayIcon?.Visible != true)
            {
                throw new InvalidOperationException("Minimize did not hide the window and show the tray icon.");
            }

            RestoreFromTray();
            await Dispatcher.InvokeAsync(() => { }, DispatcherPriority.ApplicationIdle).Task;
            if (!IsVisible || _trayIcon?.Visible != false)
            {
                throw new InvalidOperationException("Tray restore did not show the window and hide the tray icon.");
            }

            _smokeTestPassed = true;
        }
        catch (Exception exception)
        {
            _smokeTestPassed = false;
            DiagnosticLog.RecordException(exception, "WpfLifecycleSmokeTest");
        }
        finally
        {
            _exitRequested = true;
            Close();
        }
    }

    private async void OnDiagnosticsClick(object sender, RoutedEventArgs e)
    {
        await RefreshDiagnosticsAsync();
    }

    private void OnCopyDiagnosticsClick(object sender, RoutedEventArgs e)
    {
        try
        {
            System.Windows.Clipboard.SetText(DiagnosticReportFormatter.Format(_lastDiagnostics, DateTimeOffset.Now));
            DiagnosticsCopyStatusText.Text = "Safe support summary copied. It contains no machine paths or log contents.";
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "CopyDiagnostics");
            DiagnosticsCopyStatusText.Text = "Clipboard is unavailable. Close other clipboard activity and try again.";
        }
    }

    private async Task RefreshDiagnosticsAsync()
    {
        if (!_core.IsRunning || _shutdownInProgress || _shutdownComplete)
        {
            DiagnosticsStatusText.Text = "The local core is not running.";
            DiagnosticsDetailsText.Text = "Start the companion core before requesting diagnostics.";
            DiagnosticsButton.IsEnabled = false;
            DiagnosticsCopyButton.IsEnabled = false;
            return;
        }

        DiagnosticsButton.IsEnabled = false;
        DiagnosticsCopyButton.IsEnabled = false;
        DiagnosticsCopyStatusText.Text = "Preparing a safe support summary…";
        DiagnosticsStatusText.Text = "Reading local core diagnostics…";
        DiagnosticsDetailsText.Text = "Waiting for the Rust core response.";

        try
        {
            var diagnosticsTask = _core.SendCommandAsync(
                "diagnostics",
                new { },
                TimeSpan.FromSeconds(3));
            var capabilitiesTask = _core.SendCommandAsync(
                "capabilities",
                new { },
                TimeSpan.FromSeconds(3));

            await Task.WhenAll(diagnosticsTask, capabilitiesTask);
            var response = await diagnosticsTask;
            var capabilitiesResponse = await capabilitiesTask;

            if (!response.Ok || response.Data is not JsonElement data)
            {
                DiagnosticsStatusText.Text =
                    response.Error?.Message ?? "The core did not return a diagnostics snapshot.";
                DiagnosticsDetailsText.Text = "No current diagnostics snapshot is available.";
                DeviceControlStatusText.Text = "Device control: status unavailable";
                DiagnosticsCapabilitiesText.Text = "Core commands: unavailable";
                _lastDiagnostics = DiagnosticSnapshot.Unavailable with
                {
                    CoreStatus = CoreStatusText.Text,
                    CoreVersion = CoreVersionText.Text
                };
                return;
            }

            var connection = ReadString(data, "connection");
            var pairing = ReadString(data, "pairing");
            var screenEngine = ReadString(data, "screenEngine");
            var activeChildren = data.TryGetProperty("activeChildProcesses", out var childCount)
                && childCount.TryGetInt32(out var count)
                && count >= 0
                    ? count.ToString()
                    : "unknown";

            DiagnosticsDetailsText.Text = string.Join(
                Environment.NewLine,
                $"Connection: {connection}",
                $"Pairing: {pairing}",
                $"Screen engine: {screenEngine}",
                $"Active child processes: {activeChildren}");

            var deviceControl = "unknown";
            var supportedCommands = new List<string>();
            if (capabilitiesResponse.Ok && capabilitiesResponse.Data is JsonElement capabilityData)
            {
                deviceControl = ReadString(capabilityData, "deviceControl");
                DeviceControlStatusText.Text = $"Device control: {deviceControl}";

                if (capabilityData.TryGetProperty("capabilities", out var capabilityArray)
                    && capabilityArray.ValueKind == JsonValueKind.Array)
                {
                    foreach (var item in capabilityArray.EnumerateArray())
                    {
                        if (item.ValueKind == JsonValueKind.String
                            && item.GetString() is { Length: > 0 and <= 64 } capability
                            && supportedCommands.Count < 12)
                        {
                            supportedCommands.Add(capability);
                        }
                    }
                }

                DiagnosticsCapabilitiesText.Text = supportedCommands.Count > 0
                    ? $"Core commands: {string.Join(", ", supportedCommands)}"
                    : "Core commands: none reported";
            }
            else
            {
                DeviceControlStatusText.Text = "Device control: capability status unavailable";
                DiagnosticsCapabilitiesText.Text = "Core commands: capability query failed";
            }

            _lastDiagnostics = new DiagnosticSnapshot(
                CoreStatusText.Text,
                CoreVersionText.Text,
                connection,
                pairing,
                screenEngine,
                activeChildren,
                deviceControl,
                supportedCommands.ToArray());
            DiagnosticsCopyButton.IsEnabled = true;
            DiagnosticsCopyStatusText.Text = "Copy a shareable summary of this local snapshot.";
            DiagnosticsStatusText.Text = $"Updated {DateTime.Now:HH:mm:ss} · local core only";
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "CoreDiagnostics");
            DiagnosticsStatusText.Text = DiagnosticLog.GetUserFacingMessage(exception);
            DiagnosticsDetailsText.Text = "The local core diagnostics request failed. Phone status remains Not Paired.";
            DeviceControlStatusText.Text = "Device control: status unavailable";
            DiagnosticsCapabilitiesText.Text = "Core commands: unavailable";
            _lastDiagnostics = DiagnosticSnapshot.Unavailable with
            {
                CoreStatus = CoreStatusText.Text,
                CoreVersion = CoreVersionText.Text
            };
            DiagnosticsCopyButton.IsEnabled = false;
            DiagnosticsCopyStatusText.Text = "No current snapshot is available to copy.";
        }
        finally
        {
            DiagnosticsButton.IsEnabled =
                _core.IsRunning && !_shutdownInProgress && !_shutdownComplete;
        }
    }

    private static string ReadString(JsonElement data, string propertyName)
    {
        return data.TryGetProperty(propertyName, out var value)
            && value.ValueKind == JsonValueKind.String
                ? value.GetString() ?? "unknown"
                : "unknown";
    }

    private void SetCoreStatus(string title, string detail, string color)
    {
        CoreStatusText.Text = title;
        CoreStatusDetail.Text = detail;
        var brush = color switch
        {
            "#58D6B0" => "AccentBrush",
            "#E07A7A" => "ErrorBrush",
            _ => "WarningBrush"
        };
        CoreStatusDot.SetResourceReference(System.Windows.Shapes.Shape.FillProperty, brush);
    }

    private void ConfigureTrayIcon()
    {
        _trayMenu = new WinForms.ContextMenuStrip();
        var openItem = new WinForms.ToolStripMenuItem("Open MARK 33");
        var deviceStatus = new WinForms.ToolStripMenuItem { Enabled = false };
        var transferStatus = new WinForms.ToolStripMenuItem { Enabled = false };
        var screenItem = new WinForms.ToolStripMenuItem("Screen sharing");
        var diagnosticsItem = new WinForms.ToolStripMenuItem("Diagnostics");
        var settingsItem = new WinForms.ToolStripMenuItem("Settings");
        var exitItem = new WinForms.ToolStripMenuItem("Exit MARK 33");

        openItem.Click += (_, _) => RestoreFromTray();
        screenItem.Click += (_, _) => { RestoreFromTray(); OnNavigateScreen(this, new RoutedEventArgs()); };
        diagnosticsItem.Click += (_, _) => { RestoreFromTray(); OnNavigateDiagnostics(this, new RoutedEventArgs()); };
        settingsItem.Click += (_, _) => { RestoreFromTray(); OnOpenSettings(this, new RoutedEventArgs()); };
        _trayMenu.Opening += (_, _) =>
        {
            deviceStatus.Text = AndroidDeviceComboBox.SelectedItem is null ? "No USB device selected" : "USB device selected";
            transferStatus.Text = _phoneFileTransferCancellation.CanCancel ? "Transfer in progress" : "No active transfer";
        };
        exitItem.Click += (_, _) =>
        {
            _exitRequested = true;
            Close();
        };

        _trayMenu.Items.Add(openItem);
        _trayMenu.Items.Add(deviceStatus);
        _trayMenu.Items.Add(transferStatus);
        _trayMenu.Items.Add(screenItem);
        _trayMenu.Items.Add(diagnosticsItem);
        _trayMenu.Items.Add(settingsItem);
        _trayMenu.Items.Add(new WinForms.ToolStripSeparator());
        _trayMenu.Items.Add(exitItem);

        _trayIcon = new WinForms.NotifyIcon
        {
            Icon = System.Drawing.SystemIcons.Application,
            Text = "MARK 33 Companion",
            ContextMenuStrip = _trayMenu,
            Visible = false
        };
        _trayIcon.DoubleClick += OnTrayIconDoubleClick;
    }

    private void OnTrayIconDoubleClick(object? sender, EventArgs e)
    {
        RestoreFromTray();
    }

    private void OnWindowStateChanged(object? sender, EventArgs e)
    {
        if (WindowState != WindowState.Minimized || _shutdownComplete || !_desktopPreferences.MinimizeToTray)
        {
            return;
        }

        Hide();
        if (_trayIcon is not null)
        {
            _trayIcon.Visible = true;
            if (_desktopPreferences.ShowTrayNotifications)
            {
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
        if (_shutdownComplete)
        {
            return;
        }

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
        if (!_desktopPreferences.CloseToTray) _exitRequested = true;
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
        _phoneToolsCancellation.Cancel();
        try
        {
            if (_powerEventsSubscribed)
            {
                try { Microsoft.Win32.SystemEvents.PowerModeChanged -= OnPowerModeChanged; }
                catch (Exception exception) when (exception is InvalidOperationException or System.ComponentModel.Win32Exception)
                {
                    DiagnosticLog.RecordException(exception, "PowerEvents");
                }
                _powerEventsSubscribed = false;
            }
            await CancelCoreRecoveryAsync();
            await _phoneFileTransfer.WaitForIdleAsync();
            await _phoneDeviceStatusService.WaitForIdleAsync();
            await _phoneDeviceIdentityService.WaitForIdleAsync();
            await _phoneScreenCaptureService.WaitForIdleAsync();
            try
            {
                _phoneTools.ScreenMirrorExited -= OnPhoneScreenMirrorExited;
                await _phoneTools.DisposeAsync();
            }
            catch (Exception phoneException)
            {
                DiagnosticLog.RecordException(phoneException, "PhoneToolsShutdown");
            }

            await _core.DisposeAsync();
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "WindowShutdown");
            if (_isSmokeTest)
            {
                _smokeTestPassed = false;
            }

            // The window still exits after bounded helper cleanup has been attempted.
        }
        finally
        {
            _phoneFileTransferCancellation.Dispose();
            _phoneToolsCancellation.Dispose();
            _core.ProcessExited -= OnCoreProcessExited;
            DisposeTrayResources();
            _shutdownComplete = true;
            if (_isSmokeTest)
            {
                Environment.ExitCode = _smokeTestPassed ? 0 : 1;
            }

            System.Windows.Application.Current.Shutdown();
        }
    }

    // ===== PAIRING HANDLERS =====

    private async void OnStartPairingClick(object sender, RoutedEventArgs e)
    {
        if (!_core.IsRunning || _shutdownInProgress || _shutdownComplete)
        {
            AndroidToolsStatusText.Text = "Core engine must be running to start pairing.";
            return;
        }

        _verifiedAndroidDeviceId = null;
        _pendingWindowsProofChallenge = null;
        _windowsSignedProofJson = null;
        PairingWindowsProofSection.Visibility = Visibility.Collapsed;
        WindowsIdentityProofQrCodeImage.Source = null;
        CopyWindowsProofResponseButton.IsEnabled = false;
        ScanAndroidDevicesButton.IsEnabled = false;
        OpenPhoneScreenButton.IsEnabled = false;
        StopPhoneScreenButton.IsEnabled = false;
        StartPairingButton.IsEnabled = false;
        AndroidToolsStatusText.Text = "Generating pairing QR code…";
        PairingSection.Visibility = Visibility.Visible;

        try
        {
            // Generate a Windows device identity for pairing
            var identityResult = await _pairingService.GenerateOrLoadWindowsIdentityAsync();
            if (!identityResult.IsSuccess || identityResult.Value == null)
            {
                AndroidToolsStatusText.Text = identityResult.Error?.UserMessage ?? "Failed to generate Windows identity.";
                PairingSection.Visibility = Visibility.Collapsed;
                return;
            }

            var offerResult = await _pairingService.CreatePairingOfferAsync(identityResult.Value, TimeSpan.FromSeconds(PairingConstants.DefaultOfferTtlSeconds));
            if (!offerResult.IsSuccess || offerResult.Value == null)
            {
                AndroidToolsStatusText.Text = offerResult.Error?.UserMessage ?? "Failed to create pairing offer.";
                PairingSection.Visibility = Visibility.Collapsed;
                return;
            }

            _pendingPairingOffer = offerResult.Value;
            _pairingExpiresAt = DateTimeOffset.Parse(offerResult.Value.ExpiresAtUtc);

            // Generate QR code from the envelope JSON
            var qrJson = JsonSerializer.Serialize(offerResult.Value, new JsonSerializerOptions
            {
                PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
                WriteIndented = false
            });

            var qrGenerator = new QRCodeGenerator();
            var qrCodeData = qrGenerator.CreateQrCode(qrJson, QRCodeGenerator.ECCLevel.M);
            var qrCode = new PngByteQRCode(qrCodeData);
            var qrBytes = qrCode.GetGraphic(20);

            var bitmap = new BitmapImage();
            using (var stream = new MemoryStream(qrBytes))
            {
                bitmap.BeginInit();
                bitmap.CacheOption = BitmapCacheOption.OnLoad;
                bitmap.StreamSource = stream;
                bitmap.EndInit();
                bitmap.Freeze();
            }
            PairingQrCodeImage.Source = bitmap;

            // Show verification code
            PairingVerificationCodeText.Text = offerResult.Value.VerificationCode;
            PairingVerificationPanel.Visibility = Visibility.Visible;
            PairingCountdownPanel.Visibility = Visibility.Visible;

            // Start countdown timer
            StartPairingCountdown();

            PairingQrCodeStatusText.Text = "QR code ready. Scan with Coconut app on Android.";
            AndroidToolsStatusText.Text = "Pairing QR code generated. Waiting for Android device…";
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "PairingStart");
            AndroidToolsStatusText.Text = DiagnosticLog.GetUserFacingMessage(exception);
            PairingSection.Visibility = Visibility.Collapsed;
            UpdatePhoneToolActions();
        }
        finally
        {
            ScanAndroidDevicesButton.IsEnabled = true;
            StartPairingButton.IsEnabled = true;
        }
    }

    private void StartPairingCountdown()
    {
        _pairingCountdownTimer?.Stop();
        _pairingCountdownTimer = new DispatcherTimer
        {
            Interval = TimeSpan.FromSeconds(1)
        };
        _pairingCountdownTimer.Tick += (_, _) =>
        {
            var remaining = _pairingExpiresAt - DateTimeOffset.UtcNow;
            if (remaining <= TimeSpan.Zero)
            {
                _pairingCountdownTimer?.Stop();
                PairingCountdownText.Text = "00:00";
                PairingConfirmCountdownText.Text = "00:00";
                PairingQrCodeStatusText.Text = "QR code expired. Please start pairing again.";
                return;
            }
            PairingCountdownText.Text = $"{remaining.Minutes:D2}:{remaining.Seconds:D2}";
            PairingConfirmCountdownText.Text = $"{remaining.Minutes:D2}:{remaining.Seconds:D2}";
        };
        _pairingCountdownTimer.Start();
    }

    private async void OnImportAndroidOfferClick(object sender, RoutedEventArgs e)
    {
        if (_pendingPairingOffer == null || _pairingExpiresAt <= DateTimeOffset.UtcNow)
        {
            AndroidToolsStatusText.Text = "Start a fresh Windows pairing offer before importing an Android offer.";
            return;
        }

        var payload = AndroidPairingOfferJsonTextBox.Text?.Trim();
        if (string.IsNullOrWhiteSpace(payload) || payload.Length > 16_384 || Encoding.UTF8.GetByteCount(payload) > 16_384)
        {
            AndroidToolsStatusText.Text = "Paste a valid Android QR payload (maximum 16 KiB).";
            return;
        }

        ImportAndroidPairingOfferButton.IsEnabled = false;
        try
        {
            var result = await _pairingService.VerifyPairingOfferAsync(payload);
            if (!result.IsSuccess || result.Value == null)
            {
                AndroidToolsStatusText.Text = result.Error?.UserMessage ?? "Android pairing offer validation failed.";
                PairingQrCodeStatusText.Text = "Android offer rejected. No device was trusted.";
                _pendingAndroidOffer = null;
                PairingConfirmSection.Visibility = Visibility.Collapsed;
                return;
            }

            _pendingAndroidOffer = result.Value;
            _pendingAndroidChallenge = null;
            _verifiedAndroidDeviceId = null;
            _pendingWindowsProofChallenge = null;
            _windowsSignedProofJson = null;
            PairingWindowsProofSection.Visibility = Visibility.Collapsed;
            WindowsIdentityProofQrCodeImage.Source = null;
            CopyWindowsProofResponseButton.IsEnabled = false;
            PairingConfirmCodeText.Text = $"{result.Value.VerificationCode[..3]} {result.Value.VerificationCode[3..]}";
            PairingConfirmTitleText.Text = $"Confirm the code on {result.Value.DeviceId}";
            PairingConfirmDetailText.Text =
                $"Device: {result.Value.DeviceId}. Compare this six-digit code with the active Coconut offer on Android. Trust is not stored until a signed challenge response is verified.";
            _pairingExpiresAt = DateTimeOffset.Parse(
                result.Value.ExpiresAtUtc,
                System.Globalization.CultureInfo.InvariantCulture,
                System.Globalization.DateTimeStyles.AssumeUniversal | System.Globalization.DateTimeStyles.AdjustToUniversal);
            StartPairingCountdown();
            PairingConfirmSection.Visibility = Visibility.Visible;
            PairingChallengeSection.Visibility = Visibility.Collapsed;
            PairingQrCodeStatusText.Text = "Android offer validated. Compare the code on both devices before continuing.";
            AndroidToolsStatusText.Text = "Android public-key identity validated. Not trusted yet.";
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "PairingAndroidOfferImport");
            AndroidToolsStatusText.Text = DiagnosticLog.GetUserFacingMessage(exception);
            _pendingAndroidOffer = null;
            PairingConfirmSection.Visibility = Visibility.Collapsed;
        }
        finally
        {
            ImportAndroidPairingOfferButton.IsEnabled = true;
        }
    }

    private void OnCancelPairingClick(object sender, RoutedEventArgs e)
    {
        _pairingCountdownTimer?.Stop();
        _pairingCountdownTimer = null;
        _pendingPairingOffer = null;
        _pendingAndroidOffer = null;
        _pendingAndroidChallenge = null;
        _verifiedAndroidDeviceId = null;
        _pendingWindowsProofChallenge = null;
        _windowsSignedProofJson = null;
        PairingWindowsProofSection.Visibility = Visibility.Collapsed;
        WindowsIdentityProofQrCodeImage.Source = null;
        WindowsIdentityProofStatusText.Text = "No reciprocal Windows proof is pending.";
        CopyWindowsProofResponseButton.IsEnabled = false;
        AndroidCreatedWindowsChallengeJsonTextBox.Clear();
        AndroidPairingOfferJsonTextBox.Clear();
        AndroidPairingConfirmJsonTextBox.Clear();
        PairingChallengeQrCodeImage.Source = null;
        PairingSection.Visibility = Visibility.Collapsed;
        PairingConfirmSection.Visibility = Visibility.Collapsed;
        PairingCompleteSection.Visibility = Visibility.Collapsed;
        PairingVerificationPanel.Visibility = Visibility.Collapsed;
        PairingCountdownPanel.Visibility = Visibility.Collapsed;
        PairingQrCodeImage.Source = null;
        AndroidToolsStatusText.Text = "Pairing cancelled.";
        UpdatePhoneToolActions();
    }

    private async void OnPairingConfirmMatchClick(object sender, RoutedEventArgs e)
    {
        if (_pendingAndroidOffer == null || _pairingExpiresAt <= DateTimeOffset.UtcNow)
        {
            AndroidToolsStatusText.Text = "The Android offer is missing or expired. Generate and import a fresh offer.";
            return;
        }

        try
        {
            var result = await _pairingService.CreatePairingChallengeAsync(_pendingAndroidOffer.DeviceId);
            if (!result.IsSuccess || result.Value == null)
            {
                AndroidToolsStatusText.Text = result.Error?.UserMessage ?? "Unable to create an Android challenge.";
                return;
            }

            _pendingAndroidChallenge = result.Value;
            var challengeJson = JsonSerializer.Serialize(result.Value, new JsonSerializerOptions
            {
                PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
                WriteIndented = false
            });
            var qrGenerator = new QRCodeGenerator();
            var qrData = qrGenerator.CreateQrCode(challengeJson, QRCodeGenerator.ECCLevel.M);
            var qrBytes = new PngByteQRCode(qrData).GetGraphic(18);
            var bitmap = new BitmapImage();
            using (var stream = new MemoryStream(qrBytes))
            {
                bitmap.BeginInit();
                bitmap.CacheOption = BitmapCacheOption.OnLoad;
                bitmap.StreamSource = stream;
                bitmap.EndInit();
                bitmap.Freeze();
            }

            PairingChallengeQrCodeImage.Source = bitmap;
            PairingChallengeRequestIdText.Text = result.Value.RequestId;
            PairingChallengeNonceText.Text = result.Value.Nonce;
            PairingConfirmSection.Visibility = Visibility.Collapsed;
            PairingChallengeSection.Visibility = Visibility.Visible;
            SimulateAndroidResponseButton.Visibility = Visibility.Collapsed;
            SimulateAndroidResponseButton.IsEnabled = false;
            AndroidPairingConfirmJsonTextBox.Clear();
            AndroidToolsStatusText.Text =
                "One-time challenge generated. Scan it with Coconut, approve signing on Android, then paste the signed response here. No device is trusted yet.";
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "PairingChallengeCreate");
            AndroidToolsStatusText.Text = DiagnosticLog.GetUserFacingMessage(exception);
        }
    }

    private async void OnVerifyAndroidResponseClick(object sender, RoutedEventArgs e)
    {
        if (_pendingAndroidChallenge == null)
        {
            AndroidToolsStatusText.Text = "No active Android challenge. Import an offer and confirm the matching code first.";
            return;
        }

        var payload = AndroidPairingConfirmJsonTextBox.Text?.Trim();
        if (string.IsNullOrWhiteSpace(payload) || payload.Length > 4_096 || Encoding.UTF8.GetByteCount(payload) > 4_096)
        {
            AndroidToolsStatusText.Text = "Paste the signed Android response JSON (maximum 4 KiB).";
            return;
        }

        VerifyAndroidPairingResponseButton.IsEnabled = false;
        try
        {
            var confirm = JsonSerializer.Deserialize<PairingConfirm>(payload, new JsonSerializerOptions
            {
                PropertyNameCaseInsensitive = true,
                MaxDepth = 8
            });
            if (confirm == null)
            {
                AndroidToolsStatusText.Text = "Signed Android response JSON is invalid.";
                return;
            }

            var result = await _pairingService.VerifyPairingConfirmAsync(confirm, _pendingAndroidChallenge);
            if (!result.IsSuccess || result.Value == null)
            {
                AndroidToolsStatusText.Text = result.Error?.UserMessage ?? "Android signature verification failed. This device was not trusted.";
                PairingQrCodeStatusText.Text = "Signed proof rejected. Start a fresh pairing offer and challenge.";
                _pendingAndroidChallenge = null;
                PairingChallengeSection.Visibility = Visibility.Collapsed;
                PairingChallengeQrCodeImage.Source = null;
                return;
            }

            _pendingAndroidChallenge = null;
            _verifiedAndroidDeviceId = confirm.DeviceId;
            _pendingWindowsProofChallenge = null;
            _windowsSignedProofJson = null;
            WindowsIdentityProofQrCodeImage.Source = null;
            WindowsIdentityProofStatusText.Text =
                $"Android identity {confirm.DeviceId} verified and saved on Windows. Ask Coconut to create a fresh Windows challenge for this Companion, paste it below, then scan the signed response on Android.";
            CopyWindowsProofResponseButton.IsEnabled = false;
            PairingWindowsProofSection.Visibility = Visibility.Visible;
            _pendingAndroidOffer = null;
            _pendingPairingOffer = null;
            _pairingCountdownTimer?.Stop();
            _pairingCountdownTimer = null;
            PairingChallengeSection.Visibility = Visibility.Collapsed;
            PairingConfirmSection.Visibility = Visibility.Collapsed;
            PairingSection.Visibility = Visibility.Collapsed;
            PairingVerificationPanel.Visibility = Visibility.Collapsed;
            PairingCountdownPanel.Visibility = Visibility.Collapsed;
            PairingQrCodeImage.Source = null;
            PairingCompleteTitleText.Text = "Android identity verified";
            PairingCompleteDetailText.Text =
                "The Android Keystore signature was verified and its public identity is saved in the Windows trust store with zero remote capabilities. Windows identity proof is a separate step below; no live network connection or remote actions are active.";
            PairingCompleteSection.Visibility = Visibility.Visible;
            PairingQrCodeStatusText.Text = "Android signature verified. Trusted identity stored with zero remote capabilities.";
            AndroidToolsStatusText.Text = "Android device identity verified and stored. No live connection or remote control session was started.";
            UpdatePhoneToolActions();
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "PairingAndroidResponseVerify");
            AndroidToolsStatusText.Text = DiagnosticLog.GetUserFacingMessage(exception);
        }
        finally
        {
            VerifyAndroidPairingResponseButton.IsEnabled = true;
        }
    }

    private void OnSimulateAndroidResponseClick(object sender, RoutedEventArgs e)
    {
        // This control is retained only as an inert XAML event target for backwards
        // compatibility. It must never simulate a peer response or establish trust.
        SimulateAndroidResponseButton.Visibility = Visibility.Collapsed;
        SimulateAndroidResponseButton.IsEnabled = false;
        AndroidToolsStatusText.Text =
            "Simulated pairing responses are disabled. A real authenticated Android peer response is required.";
    }

    private void OnPairingConfirmMismatchClick(object sender, RoutedEventArgs e)
    {
        _pairingCountdownTimer?.Stop();
        _pairingCountdownTimer = null;
        _pendingPairingOffer = null;
        _pendingAndroidOffer = null;
        _pendingAndroidChallenge = null;
        _verifiedAndroidDeviceId = null;
        _pendingWindowsProofChallenge = null;
        _windowsSignedProofJson = null;
        PairingWindowsProofSection.Visibility = Visibility.Collapsed;
        WindowsIdentityProofQrCodeImage.Source = null;
        WindowsIdentityProofStatusText.Text = "Pairing cancelled because verification codes did not match.";
        CopyWindowsProofResponseButton.IsEnabled = false;
        AndroidCreatedWindowsChallengeJsonTextBox.Clear();
        AndroidPairingOfferJsonTextBox.Clear();
        AndroidPairingConfirmJsonTextBox.Clear();
        PairingChallengeQrCodeImage.Source = null;
        PairingConfirmSection.Visibility = Visibility.Collapsed;
        PairingSection.Visibility = Visibility.Collapsed;
        PairingCompleteSection.Visibility = Visibility.Collapsed;
        PairingVerificationPanel.Visibility = Visibility.Collapsed;
        PairingCountdownPanel.Visibility = Visibility.Collapsed;
        PairingQrCodeImage.Source = null;
        AndroidToolsStatusText.Text = "Pairing cancelled — codes did not match.";
        UpdatePhoneToolActions();
    }

    private void OnPairingCompleteDoneClick(object sender, RoutedEventArgs e)
    {
        PairingCompleteSection.Visibility = Visibility.Collapsed;
        AndroidToolsStatusText.Text = "Android identity verified and trusted on Windows. Windows reciprocal identity proof is a separate step; no live peer session or remote capabilities are active.";
        UpdatePhoneToolActions();
    }

    private async void OnSignAndroidCreatedWindowsChallengeClick(object sender, RoutedEventArgs e)
    {
        if (string.IsNullOrWhiteSpace(_verifiedAndroidDeviceId))
        {
            WindowsIdentityProofStatusText.Text = "Verify the Android identity on Windows first.";
            return;
        }

        var payload = AndroidCreatedWindowsChallengeJsonTextBox.Text?.Trim();
        if (string.IsNullOrWhiteSpace(payload)
            || payload.Length > 4_096
            || Encoding.UTF8.GetByteCount(payload) > 4_096)
        {
            WindowsIdentityProofStatusText.Text = "Paste a valid Android-created one-time challenge JSON (maximum 4 KiB).";
            return;
        }

        SignAndroidCreatedWindowsChallengeButton.IsEnabled = false;
        CopyWindowsProofResponseButton.IsEnabled = false;
        _pendingWindowsProofChallenge = null;
        _windowsSignedProofJson = null;
        WindowsIdentityProofQrCodeImage.Source = null;
        WindowsIdentityProofStatusText.Text = $"Validating a one-time challenge for {_verifiedAndroidDeviceId}…";
        try
        {
            var challenge = JsonSerializer.Deserialize<PairingChallenge>(payload, new JsonSerializerOptions
            {
                PropertyNameCaseInsensitive = true,
                MaxDepth = 8
            });
            if (challenge == null)
            {
                WindowsIdentityProofStatusText.Text = "The Android challenge JSON is invalid.";
                return;
            }

            var identityResult = await _pairingService.GenerateOrLoadWindowsIdentityAsync();
            if (!identityResult.IsSuccess || identityResult.Value == null)
            {
                WindowsIdentityProofStatusText.Text =
                    identityResult.Error?.UserMessage ?? "Windows identity is not available.";
                return;
            }

            if (!string.Equals(challenge.DeviceId, identityResult.Value.DeviceId, StringComparison.Ordinal))
            {
                WindowsIdentityProofStatusText.Text =
                    "Challenge target does not match this Windows Companion identity. Do not sign it.";
                return;
            }

            var signatureResult = await _pairingService.SignChallengePayloadAsync(challenge);
            if (!signatureResult.IsSuccess || string.IsNullOrWhiteSpace(signatureResult.Value))
            {
                WindowsIdentityProofStatusText.Text =
                    signatureResult.Error?.UserMessage ?? "Windows identity proof could not be signed.";
                return;
            }

            var confirm = new PairingConfirm(
                RequestId: challenge.RequestId,
                DeviceId: identityResult.Value.DeviceId,
                ChallengeNonce: challenge.Nonce,
                Signature: signatureResult.Value,
                VerifiedAtUtc: DateTimeOffset.UtcNow.ToString("O"));

            var responseJson = JsonSerializer.Serialize(confirm, new JsonSerializerOptions
            {
                PropertyNamingPolicy = System.Text.Json.JsonNamingPolicy.CamelCase,
                WriteIndented = false
            });
            var qrGenerator = new QRCodeGenerator();
            var qrData = qrGenerator.CreateQrCode(responseJson, QRCodeGenerator.ECCLevel.M);
            var qrBytes = new PngByteQRCode(qrData).GetGraphic(18);
            var bitmap = new BitmapImage();
            using (var stream = new MemoryStream(qrBytes))
            {
                bitmap.BeginInit();
                bitmap.CacheOption = BitmapCacheOption.OnLoad;
                bitmap.StreamSource = stream;
                bitmap.EndInit();
                bitmap.Freeze();
            }

            _pendingWindowsProofChallenge = challenge;
            _windowsSignedProofJson = responseJson;
            WindowsIdentityProofQrCodeImage.Source = bitmap;
            WindowsIdentityProofStatusText.Text =
                "Windows one-time signature created. Scan this QR with Coconut within 30 seconds, then approve the Windows public identity on Android. This does not start a connection or grant remote capabilities.";
            CopyWindowsProofResponseButton.IsEnabled = true;
            AndroidToolsStatusText.Text = "Windows identity proof signed locally; no live peer session is active.";
        }
        catch (OperationCanceledException)
        {
            WindowsIdentityProofStatusText.Text = "Windows proof signing was cancelled.";
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "PairingWindowsReciprocalProof");
            WindowsIdentityProofStatusText.Text = DiagnosticLog.GetUserFacingMessage(exception);
            _pendingWindowsProofChallenge = null;
            _windowsSignedProofJson = null;
            WindowsIdentityProofQrCodeImage.Source = null;
        }
        finally
        {
            SignAndroidCreatedWindowsChallengeButton.IsEnabled = true;
        }
    }

    private void OnCopyWindowsProofResponseClick(object sender, RoutedEventArgs e)
    {
        if (string.IsNullOrWhiteSpace(_windowsSignedProofJson) || _pendingWindowsProofChallenge == null)
        {
            WindowsIdentityProofStatusText.Text = "Create a fresh signed Windows proof first.";
            return;
        }

        if (!DateTimeOffset.TryParse(
                _pendingWindowsProofChallenge.IssuedAtUtc,
                System.Globalization.CultureInfo.InvariantCulture,
                System.Globalization.DateTimeStyles.AssumeUniversal | System.Globalization.DateTimeStyles.AdjustToUniversal,
                out var issuedAt)
            || DateTimeOffset.UtcNow - issuedAt > TimeSpan.FromSeconds(PairingConstants.ChallengeTtlSeconds))
        {
            _windowsSignedProofJson = null;
            _pendingWindowsProofChallenge = null;
            WindowsIdentityProofQrCodeImage.Source = null;
            CopyWindowsProofResponseButton.IsEnabled = false;
            WindowsIdentityProofStatusText.Text = "The one-time Windows proof has expired. Ask Coconut to generate a fresh challenge.";
            return;
        }

        try
        {
            System.Windows.Clipboard.SetText(_windowsSignedProofJson);
            WindowsIdentityProofStatusText.Text =
                "Signed Windows proof copied. Paste or scan it only in the Coconut app that created the challenge.";
        }
        catch (Exception exception)
        {
            DiagnosticLog.RecordException(exception, "CopyWindowsReciprocalProof");
            WindowsIdentityProofStatusText.Text = "Clipboard unavailable. Scan the displayed QR from Coconut instead.";
        }
    }

    private void UpdatePairedDeviceStatus(TrustedDeviceRecord trustedDevice)
    {
        // Update the device overview panel to show paired status
        // This would require naming the TextBlocks in the XAML
        // For now, we'll update via the diagnostics area
        DeviceControlStatusText.Text = $"Device control: paired · {trustedDevice.DeviceModel}";
    }

    private void DisposeTrayResources()
    {
        if (_trayIcon is not null)
        {
            try
            {
                _trayIcon.DoubleClick -= OnTrayIconDoubleClick;
                _trayIcon.Visible = false;
                _trayIcon.Dispose();
            }
            catch (Exception exception)
            {
                DiagnosticLog.RecordException(exception, "TrayDispose");
            }
            finally
            {
                _trayIcon = null;
            }
        }

        if (_trayMenu is not null)
        {
            try
            {
                _trayMenu.Dispose();
            }
            catch (Exception exception)
            {
                DiagnosticLog.RecordException(exception, "TrayMenuDispose");
            }
            finally
            {
                _trayMenu = null;
            }
        }
    }
}

internal sealed class PhoneFileTransferCancellationPolicy : IDisposable
{
    private readonly object _sync = new();
    private CancellationTokenSource? _active;
    private bool _disposed;

    public bool IsActive
    {
        get
        {
            lock (_sync)
            {
                return _active is not null;
            }
        }
    }

    public bool CanCancel
    {
        get
        {
            lock (_sync)
            {
                return _active is { IsCancellationRequested: false };
            }
        }
    }

    public CancellationToken Begin(CancellationToken ownerToken)
    {
        lock (_sync)
        {
            ObjectDisposedException.ThrowIf(_disposed, this);
            if (_active is not null)
            {
                throw new InvalidOperationException("A phone file transfer is already active.");
            }

            _active = CancellationTokenSource.CreateLinkedTokenSource(ownerToken);
            return _active.Token;
        }
    }

    public bool TryCancel()
    {
        lock (_sync)
        {
            if (_active is null || _active.IsCancellationRequested)
            {
                return false;
            }

            _active.Cancel();
            return true;
        }
    }

    public void Complete()
    {
        CancellationTokenSource? completed;
        lock (_sync)
        {
            completed = _active;
            _active = null;
        }

        completed?.Dispose();
    }

    public void Dispose()
    {
        CancellationTokenSource? active;
        lock (_sync)
        {
            if (_disposed)
            {
                return;
            }

            _disposed = true;
            active = _active;
            _active = null;
        }

        if (active is not null)
        {
            try
            {
                active.Cancel();
            }
            finally
            {
                active.Dispose();
            }
        }
    }
}

