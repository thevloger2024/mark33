using System.Collections.Concurrent;
using System.Diagnostics;
using System.Text.Json;

namespace Mark33.Windows.App.Services;

internal sealed class CoreEngineClient : IAsyncDisposable
{
    private const int MaximumResponseCharacters = 64 * 1024;
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNameCaseInsensitive = true
    };

    private readonly ConcurrentDictionary<string, TaskCompletionSource<CoreResponse>> _pending = new();
    private readonly SemaphoreSlim _writeLock = new(1, 1);
    private Process? _process;
    private Task? _stdoutTask;
    private Task? _stderrTask;
    private bool _disposed;

    public bool IsRunning
    {
        get
        {
            try
            {
                return _process is { HasExited: false };
            }
            catch (InvalidOperationException)
            {
                return false;
            }
        }
    }

    public async Task<CoreStartResult> StartAsync(CancellationToken cancellationToken = default)
    {
        ObjectDisposedException.ThrowIf(_disposed, this);

        if (IsRunning)
        {
            return new CoreStartResult(true, "The core process is already running.");
        }

        var executablePath = FindCoreExecutable();
        if (executablePath is null)
        {
            return new CoreStartResult(
                false,
                "Rust core binary was not found. Build windows/core first with cargo build --release.");
        }

        var startInfo = new ProcessStartInfo
        {
            FileName = executablePath,
            WorkingDirectory = Path.GetDirectoryName(executablePath) ?? AppContext.BaseDirectory,
            UseShellExecute = false,
            RedirectStandardInput = true,
            RedirectStandardOutput = true,
            RedirectStandardError = true,
            CreateNoWindow = true
        };

        var process = new Process
        {
            StartInfo = startInfo,
            EnableRaisingEvents = true
        };

        try
        {
            if (!process.Start())
            {
                process.Dispose();
                return new CoreStartResult(false, "Windows did not start the Rust core process.");
            }

            _process = process;
            _stdoutTask = PumpStandardOutputAsync(process);
            _stderrTask = DrainStandardErrorAsync(process);
        }
        catch (Exception exception) when (exception is System.ComponentModel.Win32Exception or InvalidOperationException or IOException)
        {
            process.Dispose();
            return new CoreStartResult(false, $"Could not start Rust core: {exception.Message}");
        }

        try
        {
            var health = await SendCommandAsync("health", new { }, TimeSpan.FromSeconds(4), cancellationToken);
            return health.Ok
                ? new CoreStartResult(true, "Rust core process started and passed its health check.")
                : new CoreStartResult(false, health.Error?.Message ?? "Rust core health check failed.");
        }
        catch (Exception exception) when (exception is TimeoutException or IOException or InvalidOperationException or OperationCanceledException)
        {
            await StopAsync(TimeSpan.FromSeconds(1), cancellationToken);
            return new CoreStartResult(false, $"Rust core health check failed: {exception.Message}");
        }
    }

    public async Task<CoreResponse> SendCommandAsync(
        string command,
        object payload,
        TimeSpan timeout,
        CancellationToken cancellationToken = default)
    {
        ObjectDisposedException.ThrowIf(_disposed, this);

        var process = _process;
        if (process is null || process.HasExited)
        {
            throw new InvalidOperationException("The Rust core process is not running.");
        }

        var requestId = Guid.NewGuid().ToString("N");
        var completion = new TaskCompletionSource<CoreResponse>(
            TaskCreationOptions.RunContinuationsAsynchronously);
        if (!_pending.TryAdd(requestId, completion))
        {
            throw new InvalidOperationException("Could not register the core request.");
        }

        using var timeoutSource = new CancellationTokenSource(timeout);
        using var linkedSource = CancellationTokenSource.CreateLinkedTokenSource(
            cancellationToken,
            timeoutSource.Token);

        try
        {
            var request = new CoreRequest(requestId, command, payload);
            var json = JsonSerializer.Serialize(request);
            await _writeLock.WaitAsync(linkedSource.Token);
            try
            {
                await process.StandardInput.WriteLineAsync(json);
                await process.StandardInput.FlushAsync(linkedSource.Token);
            }
            finally
            {
                _writeLock.Release();
            }

            try
            {
                return await completion.Task.WaitAsync(linkedSource.Token);
            }
            catch (OperationCanceledException) when (
                timeoutSource.IsCancellationRequested && !cancellationToken.IsCancellationRequested)
            {
                throw new TimeoutException($"The core command '{command}' timed out.");
            }
        }
        finally
        {
            _pending.TryRemove(requestId, out _);
        }
    }

    public async Task StopAsync(TimeSpan timeout, CancellationToken cancellationToken = default)
    {
        var process = _process;
        if (process is null)
        {
            return;
        }

        if (!process.HasExited)
        {
            try
            {
                await SendCommandAsync("shutdown", new { }, TimeSpan.FromSeconds(2), cancellationToken);
            }
            catch (Exception exception) when (
                exception is IOException or InvalidOperationException or TimeoutException or OperationCanceledException)
            {
                // Continue with closing stdin and bounded process termination.
            }

            try
            {
                process.StandardInput.Close();
            }
            catch (IOException)
            {
                // The child may already have exited.
            }

            using var stopSource = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
            stopSource.CancelAfter(timeout);
            try
            {
                await process.WaitForExitAsync(stopSource.Token);
            }
            catch (OperationCanceledException)
            {
                try
                {
                    process.Kill(entireProcessTree: true);
                    await process.WaitForExitAsync(CancellationToken.None);
                }
                catch (Exception exception) when (
                    exception is InvalidOperationException or System.ComponentModel.Win32Exception)
                {
                    // Process exited between the check and the kill, or Windows denied termination.
                }
            }
        }

        if (_stdoutTask is not null)
        {
            await IgnoreFailureAsync(_stdoutTask);
        }

        if (_stderrTask is not null)
        {
            await IgnoreFailureAsync(_stderrTask);
        }

        process.Dispose();
        _process = null;
        FailPending(new IOException("The Rust core process has stopped."));
    }

    private async Task PumpStandardOutputAsync(Process process)
    {
        try
        {
            while (true)
            {
                var line = await process.StandardOutput.ReadLineAsync();
                if (line is null)
                {
                    break;
                }

                if (line.Length > MaximumResponseCharacters)
                {
                    FailPending(new IOException("The core response exceeded the allowed size."));
                    break;
                }

                CoreResponse? response;
                try
                {
                    response = JsonSerializer.Deserialize<CoreResponse>(line, JsonOptions);
                }
                catch (JsonException)
                {
                    continue;
                }

                if (response?.RequestId is { Length: > 0 } requestId
                    && _pending.TryRemove(requestId, out var completion))
                {
                    completion.TrySetResult(response);
                }
            }
        }
        catch (Exception exception) when (exception is IOException or ObjectDisposedException or InvalidOperationException)
        {
            FailPending(new IOException("The Rust core output channel closed unexpectedly.", exception));
        }
        finally
        {
            FailPending(new IOException("The Rust core stopped responding."));
        }
    }

    private static async Task DrainStandardErrorAsync(Process process)
    {
        try
        {
            while (await process.StandardError.ReadLineAsync() is not null)
            {
                // stderr is intentionally drained to prevent child-process pipe blockage.
                // Structured, redacted diagnostics will be surfaced in a later phase.
            }
        }
        catch (Exception exception) when (exception is IOException or ObjectDisposedException or InvalidOperationException)
        {
            // The process is already shutting down.
        }
    }

    private static string? FindCoreExecutable()
    {
        var bundledCandidates = new[]
        {
            Path.Combine(AppContext.BaseDirectory, "core", "mark33-core.exe"),
            Path.Combine(AppContext.BaseDirectory, "mark33-core.exe")
        };

        foreach (var candidate in bundledCandidates)
        {
            if (File.Exists(candidate))
            {
                return candidate;
            }
        }

        for (var directory = new DirectoryInfo(AppContext.BaseDirectory);
             directory is not null;
             directory = directory.Parent)
        {
            foreach (var configuration in new[] { "release", "debug" })
            {
                var candidate = Path.Combine(
                    directory.FullName,
                    "core",
                    "target",
                    configuration,
                    "mark33-core.exe");
                if (File.Exists(candidate))
                {
                    return candidate;
                }
            }
        }

        return null;
    }

    private void FailPending(Exception exception)
    {
        foreach (var pair in _pending)
        {
            if (_pending.TryRemove(pair.Key, out var completion))
            {
                completion.TrySetException(exception);
            }
        }
    }

    private static async Task IgnoreFailureAsync(Task task)
    {
        try
        {
            await task.WaitAsync(TimeSpan.FromSeconds(2));
        }
        catch (Exception exception) when (exception is TimeoutException or IOException or OperationCanceledException)
        {
            // Shutdown should remain bounded even if a helper stream gets stuck.
        }
    }

    public async ValueTask DisposeAsync()
    {
        if (_disposed)
        {
            return;
        }

        await StopAsync(TimeSpan.FromSeconds(2));
        _writeLock.Dispose();
        _disposed = true;
    }
}
