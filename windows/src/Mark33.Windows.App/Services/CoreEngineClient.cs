using System.Collections.Concurrent;
using System.Diagnostics;
using System.IO;
using System.Text.Json;

namespace Mark33.Windows.App.Services;

internal sealed class CoreEngineClient : IAsyncDisposable
{
    private static readonly byte[] NewLine = [(byte)'\n'];
    private const int ConcurrentTimedOutRequestTerminationThreshold = 8;
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNameCaseInsensitive = true
    };

    private readonly ConcurrentDictionary<string, TaskCompletionSource<CoreResponse>> _pending = new();
    private readonly SemaphoreSlim _writeLock = new(1, 1);
    private readonly SemaphoreSlim _lifecycleLock = new(1, 1);
    private readonly string? _executablePathOverride;
    private readonly IReadOnlyList<string> _arguments;

    private Process? _process;
    private Task? _stdoutTask;
    private Task? _stderrTask;
    private int _stdoutFailed;
    private int _disposed;

    internal CoreEngineClient(
        string? executablePathOverride = null,
        IReadOnlyList<string>? arguments = null)
    {
        _executablePathOverride = executablePathOverride;
        _arguments = arguments ?? Array.Empty<string>();
    }

    public bool IsRunning => _process is { } process && !HasExited(process);
    public event Action<string>? ProcessExited;

    public async Task<CoreStartResult> StartAsync(CancellationToken cancellationToken = default)
    {
        await _lifecycleLock.WaitAsync(cancellationToken).ConfigureAwait(false);
        try
        {
            ObjectDisposedException.ThrowIf(Volatile.Read(ref _disposed) != 0, this);

            if (IsRunning)
            {
                return new CoreStartResult(true, "The core process is already running.");
            }

            if (_process is not null)
            {
                await StopCoreAsync(TimeSpan.FromSeconds(1), CancellationToken.None).ConfigureAwait(false);
            }

            var executablePath = _executablePathOverride ?? FindCoreExecutable();
            if (executablePath is null || !File.Exists(executablePath))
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

            foreach (var argument in _arguments)
            {
                startInfo.ArgumentList.Add(argument);
            }

            var process = new Process
            {
                StartInfo = startInfo,
                EnableRaisingEvents = true
            };
            process.Exited += (_, _) =>
            {
                // This event covers both requested shutdown and unexpected termination; keep the fallback neutral.
                var exitMessage = "The Rust core process exited.";
                try
                {
                    exitMessage = $"The Rust core process exited with code {process.ExitCode}.";
                }
                catch (InvalidOperationException)
                {
                    // Exit details are unavailable during a process teardown race.
                }

                FailPending(new IOException(exitMessage));

                // .NET multicast delegates stop at the first throwing subscriber.
                // Isolate each observer so one UI/plugin callback cannot hide the exit
                // notification from later recovery or diagnostics subscribers.
                var subscribers = ProcessExited?.GetInvocationList();
                if (subscribers is not null)
                {
                    foreach (var subscriber in subscribers)
                    {
                        try
                        {
                            ((Action<string>)subscriber)(exitMessage);
                        }
                        catch (Exception exception)
                        {
                            Trace.TraceError(
                                "MARK 33 core-exit notification handler failed: {0}",
                                exception.GetType().Name);
                        }
                    }
                }
            };

            try
            {
                if (!process.Start())
                {
                    process.Dispose();
                    return new CoreStartResult(false, "Windows did not start the Rust core process.");
                }

                _process = process;
                Volatile.Write(ref _stdoutFailed, 0);
                _stdoutTask = PumpStandardOutputAsync(process);
                _stderrTask = DrainStandardErrorAsync(process);
            }
            catch (Exception exception) when (
                exception is System.ComponentModel.Win32Exception
                    or InvalidOperationException
                    or IOException)
            {
                process.Dispose();
                return new CoreStartResult(false, $"Could not start Rust core: {exception.Message}");
            }

            try
            {
                var health = await SendCommandAsync(
                    "health",
                    new { },
                    TimeSpan.FromSeconds(4),
                    cancellationToken).ConfigureAwait(false);

                if (health.Ok)
                {
                    return new CoreStartResult(true, "Rust core process started and passed its health check.");
                }

                await StopCoreAsync(TimeSpan.FromSeconds(1), CancellationToken.None).ConfigureAwait(false);
                return new CoreStartResult(
                    false,
                    health.Error?.Message ?? "Rust core health check failed.");
            }
            catch (OperationCanceledException)
            {
                await StopCoreAsync(TimeSpan.FromSeconds(1), CancellationToken.None).ConfigureAwait(false);
                throw;
            }
            catch (Exception exception) when (
                exception is TimeoutException
                    or IOException
                    or InvalidOperationException
                    or JsonException)
            {
                await StopCoreAsync(TimeSpan.FromSeconds(1), CancellationToken.None).ConfigureAwait(false);
                return new CoreStartResult(false, $"Rust core health check failed: {exception.Message}");
            }
        }
        finally
        {
            _lifecycleLock.Release();
        }
    }

    public async Task<CoreResponse> SendCommandAsync(
        string command,
        object payload,
        TimeSpan timeout,
        CancellationToken cancellationToken = default)
    {
        ObjectDisposedException.ThrowIf(Volatile.Read(ref _disposed) != 0, this);

        if (timeout <= TimeSpan.Zero)
        {
            throw new ArgumentOutOfRangeException(nameof(timeout), "The IPC timeout must be positive.");
        }

        var process = _process;
        if (process is null || HasExited(process))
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
            var requestBuffer = new BoundedJsonBufferWriter(BoundedJsonLineReader.MaximumLineBytes);
            using (var jsonWriter = new Utf8JsonWriter(requestBuffer))
            {
                JsonSerializer.Serialize(jsonWriter, request, JsonOptions);
                jsonWriter.Flush();
            }

            try
            {
                await _writeLock.WaitAsync(linkedSource.Token).ConfigureAwait(false);
            }
            catch (OperationCanceledException) when (
                timeoutSource.IsCancellationRequested && !cancellationToken.IsCancellationRequested)
            {
                // A writer still holding the serialized pipe lock at this request's
                // deadline indicates that the child is not draining stdin. Terminate it
                // so queued requests cannot leave a blocked helper alive indefinitely.
                var terminationFailure = await TerminateAfterIncompleteWriteAsync(process)
                    .ConfigureAwait(false);
                var writeFailure = terminationFailure
                    ?? new IOException(
                        "The IPC write deadline expired while waiting for the serialized pipe writer; the Rust core was terminated.");
                FailPending(writeFailure);

                if (terminationFailure is not null)
                {
                    throw terminationFailure;
                }

                throw new TimeoutException($"The core command '{command}' timed out waiting for the IPC writer.");
            }

            try
            {
                // A frame is written as one logical operation. If its deadline expires
                // mid-frame, terminate the helper so it cannot parse a truncated request.
                var input = process.StandardInput.BaseStream;
                try
                {
                    await input.WriteAsync(requestBuffer.WrittenMemory, linkedSource.Token)
                        .ConfigureAwait(false);
                    await input.WriteAsync(NewLine.AsMemory(), linkedSource.Token)
                        .ConfigureAwait(false);
                    await input.FlushAsync(linkedSource.Token).ConfigureAwait(false);
                }
                catch (OperationCanceledException) when (linkedSource.IsCancellationRequested)
                {
                    // This request is already returning the cancellation below. Remove and
                    // cancel its completion before process exit can fail every other pending call.
                    _pending.TryRemove(requestId, out _);
                    completion.TrySetCanceled(linkedSource.Token);

                    var terminationFailure = await TerminateAfterIncompleteWriteAsync(process)
                        .ConfigureAwait(false);
                    var writeFailure = terminationFailure
                        ?? new IOException(
                            "The IPC write was cancelled; the Rust core was terminated to discard any partial frame.");
                    FailPending(writeFailure);

                    if (terminationFailure is not null)
                    {
                        throw terminationFailure;
                    }

                    throw;
                }
                catch (Exception exception) when (
                    exception is IOException or InvalidOperationException)
                {
                    _pending.TryRemove(requestId, out _);
                    completion.TrySetCanceled();

                    var terminationFailure = await TerminateAfterIncompleteWriteAsync(process)
                        .ConfigureAwait(false);
                    var transportError = terminationFailure
                        ?? new IOException(
                            "The Rust core input channel failed while writing a request.",
                            exception);
                    FailPending(transportError);
                    throw transportError;
                }
            }
            finally
            {
                _writeLock.Release();
            }

            return await completion.Task.WaitAsync(linkedSource.Token).ConfigureAwait(false);
        }
        catch (OperationCanceledException) when (
            timeoutSource.IsCancellationRequested && !cancellationToken.IsCancellationRequested)
        {
            // A single request timing out does not poison a healthy core (the recovery
            // scenario deliberately checks this). A large simultaneous timeout backlog,
            // however, means the helper is not servicing requests and should be reaped.
            if (_pending.Count >= ConcurrentTimedOutRequestTerminationThreshold)
            {
                var terminationFailure = await TerminateAfterIncompleteWriteAsync(process)
                    .ConfigureAwait(false);
                if (terminationFailure is not null)
                {
                    FailPending(terminationFailure);
                    throw terminationFailure;
                }

                FailPending(new IOException(
                    "The Rust core exceeded the concurrent request timeout threshold and was terminated."));
            }

            throw new TimeoutException($"The core command '{command}' timed out.");
        }
        finally
        {
            _pending.TryRemove(requestId, out _);
            if (!completion.Task.IsCompleted)
            {
                completion.TrySetCanceled();
            }

            // A concurrent helper-exit notification may have faulted a request that was
            // still waiting for the write lock. Observe that fault before returning by timeout.
            if (completion.Task.IsFaulted)
            {
                _ = completion.Task.Exception;
            }
        }
    }

    public async Task StopAsync(TimeSpan timeout, CancellationToken cancellationToken = default)
    {
        // A cancelled caller may skip the shutdown request, but must not skip cleanup.
        await _lifecycleLock.WaitAsync(CancellationToken.None).ConfigureAwait(false);
        try
        {
            await StopCoreAsync(timeout, cancellationToken).ConfigureAwait(false);
        }
        finally
        {
            _lifecycleLock.Release();
        }
    }

    private async Task StopCoreAsync(TimeSpan timeout, CancellationToken cancellationToken)
    {
        var process = _process;
        if (process is null)
        {
            return;
        }

        if (!HasExited(process))
        {
            var effectiveTimeout = timeout <= TimeSpan.Zero
                ? TimeSpan.FromMilliseconds(1)
                : timeout;

            if (Volatile.Read(ref _stdoutFailed) != 0)
            {
                // The response channel is already gone. A graceful shutdown request
                // cannot be acknowledged, so close stdin and force-reap the failed child.
                try
                {
                    process.StandardInput.Close();
                }
                catch (Exception exception) when (
                    exception is IOException or InvalidOperationException)
                {
                    // The child may already have closed its input pipe.
                }

                try
                {
                    process.Kill(entireProcessTree: true);
                }
                catch (Exception exception) when (
                    exception is InvalidOperationException or System.ComponentModel.Win32Exception)
                {
                    if (!HasExited(process))
                    {
                        throw new IOException(
                            "Windows could not terminate the core after stdout failure.",
                            exception);
                    }
                }

                using var stdoutFailureWait = new CancellationTokenSource(TimeSpan.FromMilliseconds(1500));
                try
                {
                    await process.WaitForExitAsync(stdoutFailureWait.Token).ConfigureAwait(false);
                }
                catch (OperationCanceledException exception)
                {
                    throw new IOException(
                        "The core did not exit after stdout failure cleanup.",
                        exception);
                }
            }
            else
            {
                if (_stdoutTask is not { IsCompleted: true })
                {
                    var shutdownTimeout = effectiveTimeout < TimeSpan.FromSeconds(2)
                        ? effectiveTimeout
                        : TimeSpan.FromSeconds(2);

                    try
                    {
                        await SendCommandAsync(
                            "shutdown",
                            new { },
                            shutdownTimeout,
                            cancellationToken).ConfigureAwait(false);
                    }
                    catch (Exception exception) when (
                        exception is IOException
                            or InvalidOperationException
                            or TimeoutException
                            or OperationCanceledException
                            or ArgumentOutOfRangeException)
                    {
                        // Cleanup continues even when shutdown acknowledgement is unavailable.
                    }
                }

                try
                {
                    process.StandardInput.Close();
                }
                catch (Exception exception) when (
                    exception is IOException or InvalidOperationException)
                {
                    // The child may already have exited or closed its input pipe.
                }

                using var stopSource = new CancellationTokenSource(effectiveTimeout);

                try
                {
                    await process.WaitForExitAsync(stopSource.Token).ConfigureAwait(false);
                }
                catch (OperationCanceledException)
                {
                    if (!HasExited(process))
                    {
                        try
                        {
                            process.Kill(entireProcessTree: true);
                        }
                        catch (Exception exception) when (
                            exception is InvalidOperationException or System.ComponentModel.Win32Exception)
                        {
                            if (!HasExited(process))
                            {
                                throw new IOException(
                                    "Windows could not terminate the MARK 33 core process tree.",
                                    exception);
                            }
                        }

                        using var killWait = new CancellationTokenSource(TimeSpan.FromSeconds(5));
                        try
                        {
                            await process.WaitForExitAsync(killWait.Token).ConfigureAwait(false);
                        }
                        catch (OperationCanceledException exception)
                        {
                            throw new IOException(
                                "The MARK 33 core process did not exit after the termination request.",
                                exception);
                        }
                    }
                }
            }
        }

        if (_stdoutTask is not null && _stderrTask is not null)
        {
            await IgnoreFailureAsync(Task.WhenAll(_stdoutTask, _stderrTask)).ConfigureAwait(false);
        }
        else if (_stdoutTask is not null)
        {
            await IgnoreFailureAsync(_stdoutTask).ConfigureAwait(false);
        }
        else if (_stderrTask is not null)
        {
            await IgnoreFailureAsync(_stderrTask).ConfigureAwait(false);
        }

        FailPending(new IOException("The Rust core process has stopped."));
        process.Dispose();
        _process = null;
        _stdoutTask = null;
        _stderrTask = null;
        Volatile.Write(ref _stdoutFailed, 0);
    }

    private static async Task<IOException?> TerminateAfterIncompleteWriteAsync(Process process)
    {
        if (HasExited(process))
        {
            return null;
        }

        try
        {
            process.Kill(entireProcessTree: true);
        }
        catch (Exception exception) when (
            exception is InvalidOperationException or System.ComponentModel.Win32Exception)
        {
            if (!HasExited(process))
            {
                return new IOException(
                    "The Rust core could not be terminated after an incomplete IPC write.",
                    exception);
            }
        }

        if (!HasExited(process))
        {
            using var exitDeadline = new CancellationTokenSource(TimeSpan.FromSeconds(2));
            try
            {
                await process.WaitForExitAsync(exitDeadline.Token).ConfigureAwait(false);
            }
            catch (OperationCanceledException exception)
            {
                return new IOException(
                    "The Rust core did not exit after an incomplete IPC write was cancelled.",
                    exception);
            }
        }

        return null;
    }

    private async Task PumpStandardOutputAsync(Process process)
    {
        try
        {
            var reader = new BoundedJsonLineReader(process.StandardOutput.BaseStream);
            while (await reader.ReadLineAsync().ConfigureAwait(false) is { } line)
            {
                if (line.Length == 0)
                {
                    throw new CoreProtocolException("The Rust core emitted an empty response line.");
                }

                CoreResponse? response;
                try
                {
                    response = JsonSerializer.Deserialize<CoreResponse>(line, JsonOptions);
                }
                catch (JsonException exception)
                {
                    throw new CoreProtocolException("The Rust core emitted malformed JSON.", exception);
                }

                if (response?.RequestId is not { Length: > 0 } requestId)
                {
                    throw new CoreProtocolException(
                        "The Rust core response did not include a valid request ID.");
                }

                if (_pending.TryRemove(requestId, out var completion))
                {
                    completion.TrySetResult(response);
                }
                // A response for a timed-out/cancelled request is a harmless late frame.
            }

            if (!HasExited(process))
            {
                // Process exit notification and pipe EOF are not guaranteed to be
                // observed in the same scheduler turn. Allow a short orderly-exit window.
                using var exitGracePeriod = new CancellationTokenSource(TimeSpan.FromMilliseconds(250));
                try
                {
                    await process.WaitForExitAsync(exitGracePeriod.Token).ConfigureAwait(false);
                }
                catch (OperationCanceledException exception)
                {
                    throw new CoreProtocolException(
                        "The Rust core closed stdout but remained alive past the exit grace period.",
                        exception);
                }
            }
        }
        catch (Exception exception) when (
            exception is IOException
               
                or InvalidOperationException
                or OperationCanceledException)
        {
            Volatile.Write(ref _stdoutFailed, 1);
            var failure = exception is CoreProtocolException
                ? exception
                : new IOException("The Rust core output channel closed unexpectedly.", exception);

            if (!HasExited(process))
            {
                try
                {
                    process.Kill(entireProcessTree: true);
                }
                catch (Exception killException) when (
                    killException is InvalidOperationException or System.ComponentModel.Win32Exception)
                {
                    if (!HasExited(process))
                    {
                        failure = new IOException(
                            "The Rust core output failed and Windows could not terminate the helper process.",
                            new AggregateException(exception, killException));
                    }
                }

                if (!HasExited(process))
                {
                    using var exitDeadline = new CancellationTokenSource(TimeSpan.FromSeconds(1));
                    try
                    {
                        await process.WaitForExitAsync(exitDeadline.Token).ConfigureAwait(false);
                    }
                    catch (OperationCanceledException waitException)
                    {
                        failure = new IOException(
                            "The Rust core remained alive after stdout failure termination.",
                            new AggregateException(exception, waitException));
                    }
                }
            }

            FailPending(failure);
        }
        finally
        {
            FailPending(new IOException("The Rust core output stream ended."));
        }
    }

    private static async Task DrainStandardErrorAsync(Process process)
    {
        var buffer = new byte[4096];
        try
        {
            var stream = process.StandardError.BaseStream;
            while (await stream.ReadAsync(buffer.AsMemory(), CancellationToken.None).ConfigureAwait(false) > 0)
            {
                // stderr is drained as raw bounded chunks. W0.1 does not persist or display
                // untrusted child text; a later diagnostics phase will add redacted reporting.
            }
        }
        catch (Exception exception) when (
            exception is IOException or InvalidOperationException)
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

    private static bool HasExited(Process process)
    {
        try
        {
            return process.HasExited;
        }
        catch (InvalidOperationException)
        {
            return true;
        }
    }

    private static async Task IgnoreFailureAsync(Task task)
    {
        try
        {
            await task.WaitAsync(TimeSpan.FromSeconds(1)).ConfigureAwait(false);
        }
        catch (Exception exception) when (
            exception is TimeoutException
                or IOException
               
                or InvalidOperationException
                or OperationCanceledException)
        {
            // Stream readers are bounded by process exit and this final wait deadline.
        }
    }

    public async ValueTask DisposeAsync()
    {
        await _lifecycleLock.WaitAsync().ConfigureAwait(false);
        Exception? failure = null;
        try
        {
            if (Volatile.Read(ref _disposed) != 0)
            {
                return;
            }

            try
            {
                await StopCoreAsync(TimeSpan.FromSeconds(2), CancellationToken.None)
                    .ConfigureAwait(false);
            }
            catch (Exception exception)
            {
                failure = exception;
            }
            finally
            {
                Volatile.Write(ref _disposed, 1);
            }
        }
        finally
        {
            _lifecycleLock.Release();
        }

        if (failure is not null)
        {
            throw failure;
        }
    }
}
