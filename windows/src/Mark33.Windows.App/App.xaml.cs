using System.IO;
using System.Windows;
using System.Windows.Threading;
using Mark33.Windows.App.Services;

namespace Mark33.Windows.App;

public partial class App : System.Windows.Application
{
    private int _dispatcherErrorDialogVisible;
    private Mutex? _instanceMutex;

    protected override void OnStartup(StartupEventArgs e)
    {
        try
        {
            var mutex = new Mutex(initiallyOwned: true, @"Local\MARK33.Windows.Companion", out var createdNew);
            if (!createdNew)
            {
                mutex.Dispose();
                var smokeTest = e.Args.Contains("--w0-smoke-test", StringComparer.OrdinalIgnoreCase);
                if (!smokeTest)
                {
                    System.Windows.MessageBox.Show("MARK 33 Companion is already running. Use the existing window or tray icon.",
                        "MARK 33 Companion", MessageBoxButton.OK, MessageBoxImage.Information);
                }
                Shutdown(smokeTest ? 1 : 0);
                return;
            }
            _instanceMutex = mutex;
        }
        catch (Exception exception) when (exception is UnauthorizedAccessException or IOException)
        {
            DiagnosticLog.RecordException(exception, "DesktopInstance");
        }

        DispatcherUnhandledException += OnDispatcherUnhandledException;
        AppDomain.CurrentDomain.UnhandledException += OnDomainUnhandledException;
        TaskScheduler.UnobservedTaskException += OnUnobservedTaskException;

        AppearancePalette.Initialize(Resources);
        base.OnStartup(e);

        var mainWindow = new MainWindow();
        MainWindow = mainWindow;
        mainWindow.Show();

        if (e.Args.Contains("--w0-smoke-test", StringComparer.OrdinalIgnoreCase))
        {
            _ = mainWindow.RunW0LifecycleSmokeTestAsync();
        }
    }

    protected override void OnExit(ExitEventArgs e)
    {
        if (_instanceMutex is not null)
        {
            _instanceMutex.ReleaseMutex();
            _instanceMutex.Dispose();
            _instanceMutex = null;
        }
        base.OnExit(e);
    }

    private void OnDispatcherUnhandledException(
        object sender,
        DispatcherUnhandledExceptionEventArgs e)
    {
        DiagnosticLog.RecordException(e.Exception, "Dispatcher");
        if (e.Exception is OutOfMemoryException or AccessViolationException)
        {
            return;
        }

        e.Handled = true;
        if (Interlocked.Exchange(ref _dispatcherErrorDialogVisible, 1) == 0)
        {
            try
            {
                System.Windows.MessageBox.Show(
                    "MARK 33 encountered an unexpected desktop error. The app will remain open when recovery is safe. A redacted fault record may be available under LocalAppData\\MARK33\\Logs.",
                    "MARK 33 Companion",
                    MessageBoxButton.OK,
                    MessageBoxImage.Warning);
            }
            catch (Exception dialogException)
            {
                DiagnosticLog.RecordException(dialogException, "ExceptionDialog");
            }
            finally
            {
                Volatile.Write(ref _dispatcherErrorDialogVisible, 0);
            }
        }
    }

    private static void OnDomainUnhandledException(object sender, UnhandledExceptionEventArgs e)
    {
        if (e.ExceptionObject is Exception exception)
        {
            DiagnosticLog.RecordException(exception, "AppDomain");
        }
    }

    private static void OnUnobservedTaskException(
        object? sender,
        UnobservedTaskExceptionEventArgs e)
    {
        DiagnosticLog.RecordException(e.Exception, "UnobservedTask");
        e.SetObserved();
    }
}
