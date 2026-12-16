using System.ComponentModel;
using System.Diagnostics;
using System.IO;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Text.RegularExpressions;

namespace Mark33.Windows.App.Services;

internal sealed record AndroidDeviceInfo(string Serial, string State, string Details)
{
    public bool IsAuthorized => string.Equals(State, "device", StringComparison.OrdinalIgnoreCase);

    public bool IsUsb => Details.Split((char[]?)null, StringSplitOptions.RemoveEmptyEntries)
        .Any(part => part.StartsWith("usb:", StringComparison.OrdinalIgnoreCase));

    public bool CanOpenScreen => IsAuthorized && IsUsb;

    public string DisplayLabel => $"{Serial} · {State} · {(IsUsb ? "USB" : "network/other")}";

    public override string ToString() => DisplayLabel;
}

internal sealed record AndroidDeviceScanResult(
    bool Succeeded,
    IReadOnlyList<AndroidDeviceInfo> Devices,
    string Message);

internal sealed record PhoneToolOperationResult(bool Succeeded, string Message);

internal sealed class PhoneToolService : IAsyncDisposable
{
private const int MaximumOutputCharacters = 64 * 1024;
    private static readonly TimeSpan AdbTimeout = TimeSpan.FromSeconds(8);
    private static readonly TimeSpan ProcessStopTimeout = TimeSpan.FromSeconds(3);
    private static readonly Regex DeviceSerialPattern = new(
        @"^[A-Za-z0-9._:-]{1,128}$",
        RegexOptions.CultureInvariant | RegexOptions.Compiled);

    private readonly SemaphoreSlim _screenLock = new(1, 1);
    private Process? _screenProcess;
    private int _disposed;

    public event EventHandler<PhoneScrcpyExitedEventArgs>? ScreenMirrorExited;

    public bool IsScreenRunning
    {
        get
        {
            var process = Volatile.Read(ref _screenProcess);
            return process is not null && IsAlive(process);
        }
    }

    public async Task<AndroidDeviceScanResult> ScanDevicesAsync(
        CancellationToken cancellationToken = default)
    {
        ObjectDisposedException.ThrowIf(Volatile.Read(ref _disposed) != 0, this);
        try
        {
            var tools = await VerifyToolBundleAsync(cancellationToken).ConfigureAwait(false);
            return await RunAdbDeviceScanAsync(tools, cancellationToken).ConfigureAwait(false);
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            throw;
        }
        catch (Exception exception) when (
            exception is IOException or JsonException or InvalidOperationException
                or UnauthorizedAccessException or Win32Exception or CryptographicException)
        {
            return new AndroidDeviceScanResult(
                false,
                Array.Empty<AndroidDeviceInfo>(),
                $"Bundled ADB/scrcpy verification failed: {SafeMessage(exception)}");
        }
    }

    public async Task<PhoneToolOperationResult> StartScreenMirrorAsync(
        string serial,
        CancellationToken cancellationToken = default)
    {
        ObjectDisposedException.ThrowIf(Volatile.Read(ref _disposed) != 0, this);
        if (!DeviceSerialPattern.IsMatch(serial))
        {
            return new PhoneToolOperationResult(false, "The selected device identifier is invalid.");
        }

        var tools = await VerifyToolBundleAsync(cancellationToken).ConfigureAwait(false);
        var scan = await RunAdbDeviceScanAsync(tools, cancellationToken).ConfigureAwait(false);
        if (!scan.Succeeded)
        {
            return new PhoneToolOperationResult(false, scan.Message);
        }

        var device = scan.Devices.FirstOrDefault(item =>
            string.Equals(item.Serial, serial, StringComparison.Ordinal));
        if (device is null || !device.CanOpenScreen)
        {
            return new PhoneToolOperationResult(
                false,
                "The selected phone is no longer an ADB-authorized USB device. Scan again and approve the USB debugging prompt on the phone.");
        }

        await _screenLock.WaitAsync(cancellationToken).ConfigureAwait(false);
        try
        {
            var existing = Interlocked.Exchange(ref _screenProcess, null);
            if (existing is not null)
            {
                if (IsAlive(existing))
                {
                    Volatile.Write(ref _screenProcess, existing);
                    return new PhoneToolOperationResult(true, "The phone screen is already open.");
                }

                existing.Dispose();
            }

            var startInfo = PhoneScrcpyProcessPolicy.CreateStartInfo(
                tools.ScrcpyPath, tools.DirectoryPath, device.Serial);

            var process = new Process { StartInfo = startInfo };
            process.Exited += OnScreenMirrorProcessExited;
            try
            {
                if (!process.Start())
                {
                    process.Exited -= OnScreenMirrorProcessExited;
                    process.Dispose();
                    return new PhoneToolOperationResult(false, "Windows could not start scrcpy.");
                }

                Volatile.Write(ref _screenProcess, process);
                await Task.Delay(TimeSpan.FromMilliseconds(450), cancellationToken).ConfigureAwait(false);
                if (!IsAlive(process))
                {
                    var exitCode = process.ExitCode;
                    Interlocked.CompareExchange(ref _screenProcess, null, process);
                    process.Exited -= OnScreenMirrorProcessExited;
                    process.Dispose();
                    return new PhoneToolOperationResult(
                        false,
                        $"scrcpy exited during startup (exit code {exitCode}). Check USB debugging and the phone screen.");
                }

                // Attach Exited notification only after the existing startup check succeeds.
                process.EnableRaisingEvents = true;

                return new PhoneToolOperationResult(
                    true,
                    "Phone screen opened in scrcpy. Audio forwarding is disabled; use the screen window to control the selected phone.");
            }
            catch
            {
                Interlocked.CompareExchange(ref _screenProcess, null, process);
                process.Exited -= OnScreenMirrorProcessExited;
                TryKill(process);
                process.Dispose();
                throw;
            }
        }
        finally
        {
            _screenLock.Release();
        }
    }

    public async Task<PhoneToolOperationResult> StopScreenMirrorAsync()
    {
        await _screenLock.WaitAsync().ConfigureAwait(false);
        try
        {
            var process = Interlocked.Exchange(ref _screenProcess, null);
            if (process is null)
            {
                return new PhoneToolOperationResult(true, "No scrcpy screen session is running.");
            }

            try
            {
                process.Exited -= OnScreenMirrorProcessExited;
                if (IsAlive(process))
                {
                    TryKill(process);
                    try
                    {
                        await process.WaitForExitAsync().WaitAsync(ProcessStopTimeout).ConfigureAwait(false);
                    }
                    catch (TimeoutException)
                    {
                        return new PhoneToolOperationResult(
                            false,
                            "The screen process did not stop within the safety timeout.");
                    }
                }

                return new PhoneToolOperationResult(true, "Phone screen session stopped.");
            }
            finally
            {
                process.Dispose();
            }
        }
        finally
        {
            _screenLock.Release();
        }
    }

    private void OnScreenMirrorProcessExited(object? sender, EventArgs eventArgs)
    {
        if (sender is not Process process
            || !PhoneScrcpyExitNotificationPolicy.IsCurrentSession(
                Volatile.Read(ref _screenProcess), process))
        {
            return;
        }

        int exitCode;
        try
        {
            exitCode = process.ExitCode;
        }
        catch (Exception exception) when (
            exception is InvalidOperationException or Win32Exception)
        {
            DiagnosticLog.RecordException(exception, "ScrcpyExitCode");
            exitCode = -1;
        }

        var handlers = ScreenMirrorExited;
        if (handlers is null)
        {
            return;
        }

        var notification = new PhoneScrcpyExitedEventArgs(exitCode);
        foreach (EventHandler<PhoneScrcpyExitedEventArgs> handler in handlers.GetInvocationList())
        {
            try
            {
                handler(this, notification);
            }
            catch (Exception exception)
            {
                DiagnosticLog.RecordException(exception, "ScrcpyExitSubscriber");
            }
        }
    }

    internal async Task<PhoneFileListResult> ListPhoneDownloadsAsync(
        string serial,
        CancellationToken cancellationToken = default)
    {
        var command = await RunAuthorizedUsbAdbAsync(
            serial,
            ["shell", "ls", "-1F", PhoneFileTransferPolicy.RemoteDownloadDirectory],
            TimeSpan.FromSeconds(15),
            cancellationToken).ConfigureAwait(false);

        if (!command.Succeeded)
        {
            return new PhoneFileListResult(false, Array.Empty<PhoneDownloadFile>(), command.Message);
        }

        var files = PhoneFileTransferPolicy.ParseDownloadListing(command.StandardOutput);
        var message = files.Count == 0
            ? "The phone Downloads folder contains no supported files."
            : $"Found {files.Count} supported file(s) in the phone Downloads folder.";
        return new PhoneFileListResult(true, files, message);
    }

    internal async Task<PhoneFileTransferResult> PushPhoneDownloadAsync(
        string serial,
        string localSourcePath,
        string remoteFileName,
        long expectedLength,
        CancellationToken cancellationToken = default)
    {
        if (!PhoneFileTransferPolicy.IsSafeFileName(remoteFileName))
        {
            return new PhoneFileTransferResult(false, "The target phone filename is not allowed.");
        }

        if (!PhoneFileTransferPolicy.TryValidateLocalSource(
                localSourcePath, out var fullPath, out var currentLength, out var validationMessage))
        {
            return new PhoneFileTransferResult(false, validationMessage);
        }

        if (currentLength != expectedLength)
        {
            return new PhoneFileTransferResult(false, "The selected file changed before transfer. Select it again.");
        }

        var listedFiles = await ListPhoneDownloadsAsync(serial, cancellationToken).ConfigureAwait(false);
        if (!listedFiles.Succeeded)
        {
            return new PhoneFileTransferResult(false, listedFiles.Message);
        }

        if (listedFiles.Files.Any(file => string.Equals(
                file.Name, remoteFileName, StringComparison.Ordinal)))
        {
            return new PhoneFileTransferResult(
                false,
                "A file with this name already exists in phone Downloads. MARK 33 will not overwrite it.");
        }

        // Use the existing fixed read-only storage query; do not start an upload if free space is unknown.
        var phoneStorageCommand = await RunReadOnlyDeviceCommandAsync(
            serial,
            ["shell", "df", "-k", "/sdcard"],
            TimeSpan.FromSeconds(15),
            cancellationToken).ConfigureAwait(false);
        if (!phoneStorageCommand.Succeeded)
        {
            return new PhoneFileTransferResult(
                false,
                "Could not verify free space on phone shared storage. No file was uploaded.");
        }

        var phoneStorage = PhoneDeviceStatusParser.ParseStorage(phoneStorageCommand.StandardOutput);
        if (phoneStorage is null)
        {
            return new PhoneFileTransferResult(
                false,
                "Phone shared-storage information could not be safely read. No file was uploaded.");
        }

        if (!PhoneFileTransferSpacePolicy.HasEnoughSpace(expectedLength, phoneStorage.FreeBytes))
        {
            return new PhoneFileTransferResult(
                false,
                "Phone shared storage does not have enough reported free space. No file was uploaded.");
        }

        var sourceSha256 = await ComputeSha256Async(fullPath, cancellationToken).ConfigureAwait(false);
        var remotePath = PhoneFileTransferPolicy.BuildRemotePath(remoteFileName);
        var temporaryRemotePath = PhoneFileTransferPolicy.BuildTemporaryRemotePath();
        var stagingPathMayExist = true;
        try
        {
            var stagedUpload = await RunAuthorizedUsbAdbAsync(
                serial,
                ["push", fullPath, temporaryRemotePath],
                TimeSpan.FromMinutes(5),
                cancellationToken).ConfigureAwait(false);
            if (!stagedUpload.Succeeded)
            {
                return new PhoneFileTransferResult(false, stagedUpload.Message);
            }

            var stagedChecksum = await RunAuthorizedUsbAdbAsync(
                serial,
                ["shell", "sha256sum", temporaryRemotePath],
                TimeSpan.FromSeconds(20),
                cancellationToken).ConfigureAwait(false);
            if (!stagedChecksum.Succeeded
                || !PhoneFileTransferIntegrityPolicy.TryParseRemoteSha256(
                    stagedChecksum.StandardOutput, temporaryRemotePath, out var stagedSha256)
                || !PhoneFileTransferIntegrityPolicy.MatchesSha256(sourceSha256, stagedSha256))
            {
                return new PhoneFileTransferResult(
                    false,
                    "The staged phone file did not pass SHA-256 verification. The partial upload will be removed.");
            }

            // The temporary name is generated by MARK 33, never taken from user input.
            // Toybox mv -n performs the final rename without clobbering a concurrent file.
            var rename = await RunAuthorizedUsbAdbAsync(
                serial,
                ["shell", "mv", "-n", temporaryRemotePath, remotePath],
                TimeSpan.FromSeconds(20),
                cancellationToken).ConfigureAwait(false);
            if (!rename.Succeeded)
            {
                return new PhoneFileTransferResult(false, rename.Message);
            }

            // mv -n can exit successfully while declining to replace a concurrent target.
            // A missing staging file proves the rename consumed our upload.
            var stageProbe = await RunAuthorizedUsbAdbAsync(
                serial,
                ["shell", "stat", "-c", "%s", temporaryRemotePath],
                TimeSpan.FromSeconds(15),
                cancellationToken).ConfigureAwait(false);
            if (stageProbe.Succeeded)
            {
                return new PhoneFileTransferResult(
                    false,
                    "A file with this name appeared on the phone during transfer. The existing file was kept.");
            }

            if (stageProbe.ExitCode != 1)
            {
                return new PhoneFileTransferResult(
                    false,
                    "The phone could not confirm the final file move. Refresh Downloads before retrying.");
            }

            stagingPathMayExist = false;

            var refreshedFiles = await ListPhoneDownloadsAsync(serial, cancellationToken).ConfigureAwait(false);
            if (!refreshedFiles.Succeeded
                || !refreshedFiles.Files.Any(file => string.Equals(
                    file.Name, remoteFileName, StringComparison.Ordinal)))
            {
                return new PhoneFileTransferResult(
                    false,
                    "The phone did not confirm the transferred file in Downloads. Refresh the phone file list.");
            }

            var finalInfo = new FileInfo(fullPath);
            if (!finalInfo.Exists || finalInfo.Length != expectedLength)
            {
                return new PhoneFileTransferResult(
                    false,
                    "The local file changed while it was being sent. Check the phone Downloads folder before retrying.");
            }

            var finalDigest = await ComputeSha256Async(fullPath, cancellationToken).ConfigureAwait(false);
            if (!PhoneFileTransferIntegrityPolicy.MatchesSha256(sourceSha256, finalDigest))
            {
                return new PhoneFileTransferResult(
                    false,
                    "The selected PC file changed during transfer. The phone copy was checksum-verified against the original file.");
            }

            return new PhoneFileTransferResult(
                true,
                $"Sent {remoteFileName} to phone Downloads ({expectedLength:N0} bytes). SHA-256 verified.",
                expectedLength,
                sourceSha256);
        }
        finally
        {
            if (stagingPathMayExist)
            {
                // Also runs after cancellation or a partial ADB upload.
                await TryRemoveTransferStageAsync(serial, temporaryRemotePath).ConfigureAwait(false);
            }
        }
    }

    private async Task TryRemoveTransferStageAsync(string serial, string temporaryRemotePath)
    {
        try
        {
            _ = await RunAuthorizedUsbAdbAsync(
                serial,
                ["shell", "rm", "-f", temporaryRemotePath],
                TimeSpan.FromSeconds(15),
                CancellationToken.None).ConfigureAwait(false);
        }
        catch (Exception exception) when (
            exception is IOException or InvalidOperationException or Win32Exception
                or UnauthorizedAccessException or InvalidDataException or JsonException
                or CryptographicException)
        {
            // Only the per-transfer hidden staging file is targeted; any cleanup issue is non-destructive.
        }
    }

    internal async Task<PhoneFileTransferResult> PullPhoneDownloadAsync(
        string serial,
        string remoteFileName,
        string localDestinationPath,
        CancellationToken cancellationToken = default)
    {
        if (!PhoneFileTransferPolicy.IsSafeFileName(remoteFileName))
        {
            return new PhoneFileTransferResult(false, "The selected phone filename is not allowed.");
        }

        if (!PhoneFileTransferPolicy.TryValidateDestination(
                localDestinationPath, out var destinationPath, out var destinationMessage))
        {
            return new PhoneFileTransferResult(false, destinationMessage);
        }

        var listedFiles = await ListPhoneDownloadsAsync(serial, cancellationToken).ConfigureAwait(false);
        if (!listedFiles.Succeeded)
        {
            return new PhoneFileTransferResult(false, listedFiles.Message);
        }

        if (!listedFiles.Files.Any(file => string.Equals(
                file.Name, remoteFileName, StringComparison.Ordinal)))
        {
            return new PhoneFileTransferResult(
                false,
                "The selected file is no longer in phone Downloads. Refresh the phone file list.");
        }

        var remotePath = PhoneFileTransferPolicy.BuildRemotePath(remoteFileName);
        var typeCommand = await RunAuthorizedUsbAdbAsync(
            serial,
            ["shell", "stat", "-c", "%F", remotePath],
            TimeSpan.FromSeconds(15),
            cancellationToken).ConfigureAwait(false);
        if (!typeCommand.Succeeded
            || !string.Equals(typeCommand.StandardOutput.Trim(), "regular file", StringComparison.OrdinalIgnoreCase))
        {
            return new PhoneFileTransferResult(
                false,
                "Only regular files can be received. Folders, symbolic links and special files are not downloaded.");
        }

        var sizeCommand = await RunAuthorizedUsbAdbAsync(
            serial,
            ["shell", "stat", "-c", "%s", remotePath],
            TimeSpan.FromSeconds(15),
            cancellationToken).ConfigureAwait(false);
        if (!sizeCommand.Succeeded
            || !PhoneFileTransferPolicy.TryParseRemoteFileSize(sizeCommand.StandardOutput, out var remoteSize))
        {
            return new PhoneFileTransferResult(
                false,
                "Could not safely read the phone file size, or the file exceeds the 512 MiB transfer limit.");
        }

        if (!TryGetLocalAvailableFreeSpace(destinationPath, out var localAvailableBytes))
        {
            return new PhoneFileTransferResult(
                false,
                "Could not verify free space on the selected PC destination drive. No file was downloaded.");
        }

        if (!PhoneFileTransferSpacePolicy.HasEnoughSpace(remoteSize, localAvailableBytes))
        {
            return new PhoneFileTransferResult(
                false,
                "The selected PC destination drive does not have enough free space. No file was downloaded.");
        }

        var remoteChecksum = await RunAuthorizedUsbAdbAsync(
            serial,
            ["shell", "sha256sum", remotePath],
            TimeSpan.FromSeconds(20),
            cancellationToken).ConfigureAwait(false);
        if (!remoteChecksum.Succeeded
            || !PhoneFileTransferIntegrityPolicy.TryParseRemoteSha256(
                remoteChecksum.StandardOutput, remotePath, out var remoteSha256))
        {
            return new PhoneFileTransferResult(
                false,
                "The phone could not provide a valid SHA-256 checksum. The file was not downloaded.");
        }

        var directory = Path.GetDirectoryName(destinationPath);
        if (string.IsNullOrWhiteSpace(directory) || !Directory.Exists(directory))
        {
            return new PhoneFileTransferResult(false, "The selected PC destination folder is no longer available.");
        }

        var temporaryPath = Path.Combine(directory, $".mark33-{Guid.NewGuid():N}.part");
        try
        {
            var command = await RunAuthorizedUsbAdbAsync(
                serial,
                ["pull", remotePath, temporaryPath],
                TimeSpan.FromMinutes(5),
                cancellationToken).ConfigureAwait(false);
            if (!command.Succeeded)
            {
                return new PhoneFileTransferResult(false, command.Message);
            }

            var downloaded = new FileInfo(temporaryPath);
            if (!downloaded.Exists || downloaded.Length != remoteSize)
            {
                return new PhoneFileTransferResult(
                    false,
                    "The downloaded file size did not match the phone's reported size. The partial file will be removed.");
            }

            var digest = await ComputeSha256Async(temporaryPath, cancellationToken).ConfigureAwait(false);
            if (!PhoneFileTransferIntegrityPolicy.MatchesSha256(remoteSha256, digest))
            {
                return new PhoneFileTransferResult(
                    false,
                    "The downloaded file failed SHA-256 verification. The partial file will be removed.");
            }

            try
            {
                File.Move(temporaryPath, destinationPath);
            }
            catch (IOException)
            {
                return new PhoneFileTransferResult(
                    false,
                    "The PC destination now exists or is unavailable. Choose a new filename; existing files are never overwritten.");
            }

            return new PhoneFileTransferResult(
                true,
                $"Received {remoteFileName} from phone Downloads ({remoteSize:N0} bytes). SHA-256 verified.",
                remoteSize,
                digest);
        }
        finally
        {
            try
            {
                if (File.Exists(temporaryPath))
                {
                    File.Delete(temporaryPath);
                }
            }
            catch (IOException)
            {
                // A partial download is kept only if Windows refuses its cleanup.
            }
            catch (UnauthorizedAccessException)
            {
                // Cleanup failure is reported by Windows; no overwrite is attempted.
            }
        }
    }

    internal Task<AdbCommandExecutionResult> RunReadOnlyDeviceCommandAsync(
        string serial,
        IReadOnlyList<string> arguments,
        TimeSpan timeout,
        CancellationToken cancellationToken = default)
    {
        if (!IsAllowedReadOnlyDeviceCommand(arguments))
        {
            return Task.FromResult(new AdbCommandExecutionResult(
                false, -1, string.Empty,
                "This read-only phone status command is not allowed."));
        }

        return RunAuthorizedUsbAdbAsync(serial, arguments, timeout, cancellationToken);
    }

    internal static bool IsAllowedReadOnlyDeviceCommand(IReadOnlyList<string> arguments) =>
        arguments.SequenceEqual(["shell", "dumpsys", "battery"], StringComparer.Ordinal)
        || arguments.SequenceEqual(["shell", "df", "-k", "/sdcard"], StringComparer.Ordinal)
        || arguments.SequenceEqual(["exec-out", "screencap", "-p"], StringComparer.Ordinal)
        || (arguments.Count == 3
            && arguments[0] == "shell"
            && arguments[1] == "getprop"
            && arguments[2] is "ro.product.manufacturer"
                or "ro.product.model"
                or "ro.build.version.release"
                or "ro.build.version.sdk"
                or "ro.build.version.security_patch");

    internal async Task<PhoneScreenshotCaptureResult> CapturePhoneScreenshotAsync(
        string serial,
        CancellationToken cancellationToken = default)
    {
        if (!DeviceSerialPattern.IsMatch(serial))
        {
            return new PhoneScreenshotCaptureResult(
                false, null, 0, 0, "The selected device identifier is invalid.");
        }

        var arguments = new[] { "exec-out", "screencap", "-p" };
        if (!PhoneAdbCommandPolicy.IsAllowed(arguments))
        {
            return new PhoneScreenshotCaptureResult(
                false, null, 0, 0, "The screenshot command is not allowed.");
        }

        var tools = await VerifyToolBundleAsync(cancellationToken).ConfigureAwait(false);
        var scan = await RunAdbDeviceScanAsync(tools, cancellationToken).ConfigureAwait(false);
        if (!scan.Succeeded)
        {
            return new PhoneScreenshotCaptureResult(false, null, 0, 0, scan.Message);
        }

        var device = scan.Devices.FirstOrDefault(item =>
            string.Equals(item.Serial, serial, StringComparison.Ordinal));
        if (device is null || !device.CanOpenScreen)
        {
            return new PhoneScreenshotCaptureResult(
                false, null, 0, 0,
                "The selected phone is not currently ADB-authorized over USB. Reconnect it and scan again.");
        }

        using var process = new Process
        {
            StartInfo = PhoneScreenshotAdbProcessPolicy.CreateStartInfo(
                tools.AdbPath, tools.DirectoryPath, serial)
        };

        using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(25));
        using var linked = CancellationTokenSource.CreateLinkedTokenSource(
            cancellationToken, timeout.Token);
        try
        {
            if (!process.Start())
            {
                return new PhoneScreenshotCaptureResult(false, null, 0, 0, "ADB did not start.");
            }

            var imageTask = PhoneScreenshotAdbProcessPolicy.ReadBoundedBinaryAsync(
                process.StandardOutput.BaseStream,
                PhoneScreenshotPolicy.MaximumPngBytes,
                linked.Token);
            var errorTask = ReadBoundedAsync(
                process.StandardError,
                MaximumOutputCharacters,
                linked.Token);

            await process.WaitForExitAsync(linked.Token).ConfigureAwait(false);
            var pngBytes = await imageTask.ConfigureAwait(false);
            _ = await errorTask.ConfigureAwait(false);

            if (process.ExitCode != 0)
            {
                return new PhoneScreenshotCaptureResult(
                    false, null, 0, 0,
                    $"Android screenshot capture failed (ADB exit code {process.ExitCode}).");
            }

            if (!PhoneScreenshotPolicy.TryValidatePng(
                    pngBytes, out var width, out var height, out var validationMessage))
            {
                return new PhoneScreenshotCaptureResult(
                    false, null, 0, 0, validationMessage);
            }

            return new PhoneScreenshotCaptureResult(
                true,
                pngBytes,
                width,
                height,
                $"Captured phone screen at {width} × {height} pixels.");
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            TryKill(process);
            await WaitForExitQuietlyAsync(process).ConfigureAwait(false);
            throw;
        }
        catch (OperationCanceledException)
        {
            TryKill(process);
            await WaitForExitQuietlyAsync(process).ConfigureAwait(false);
            return new PhoneScreenshotCaptureResult(
                false, null, 0, 0, "Phone screenshot capture timed out after 25 seconds.");
        }
        catch (Exception exception) when (
            exception is IOException or InvalidOperationException or Win32Exception
                or UnauthorizedAccessException or InvalidDataException)
        {
            TryKill(process);
            await WaitForExitQuietlyAsync(process).ConfigureAwait(false);
            return new PhoneScreenshotCaptureResult(
                false, null, 0, 0,
                exception is InvalidDataException
                    ? "The phone screenshot exceeded the 32 MiB capture limit."
                    : "The phone screenshot could not be read from the selected USB device.");
        }
    }

    private async Task<AdbCommandExecutionResult> RunAuthorizedUsbAdbAsync(
        string serial,
        IReadOnlyList<string> arguments,
        TimeSpan timeout,
        CancellationToken cancellationToken)
    {
        if (!PhoneAdbCommandPolicy.IsAllowed(arguments))
        {
            return new AdbCommandExecutionResult(
                false, -1, string.Empty,
                "The requested ADB operation is not in the fixed command allowlist.");
        }

        if (!DeviceSerialPattern.IsMatch(serial))
        {
            return new AdbCommandExecutionResult(false, -1, string.Empty, "The selected device identifier is invalid.");
        }

        var tools = await VerifyToolBundleAsync(cancellationToken).ConfigureAwait(false);
        var scan = await RunAdbDeviceScanAsync(tools, cancellationToken).ConfigureAwait(false);
        if (!scan.Succeeded)
        {
            return new AdbCommandExecutionResult(false, -1, string.Empty, scan.Message);
        }

        var device = scan.Devices.FirstOrDefault(item =>
            string.Equals(item.Serial, serial, StringComparison.Ordinal));
        if (device is null || !device.CanOpenScreen)
        {
            return new AdbCommandExecutionResult(
                false,
                -1,
                string.Empty,
                "The selected phone is not currently ADB-authorized over USB. Reconnect it and scan again.");
        }

        using var process = new Process
        {
            StartInfo = new ProcessStartInfo
            {
                FileName = tools.AdbPath,
                WorkingDirectory = tools.DirectoryPath,
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
                StandardOutputEncoding = new UTF8Encoding(false),
                StandardErrorEncoding = new UTF8Encoding(false)
            }
        };
        process.StartInfo.ArgumentList.Add("-s");
        process.StartInfo.ArgumentList.Add(serial);
        foreach (var argument in arguments)
        {
            process.StartInfo.ArgumentList.Add(argument);
        }

        using var timeoutSource = new CancellationTokenSource(timeout);
        using var linked = CancellationTokenSource.CreateLinkedTokenSource(
            cancellationToken, timeoutSource.Token);
        try
        {
            if (!process.Start())
            {
                return new AdbCommandExecutionResult(false, -1, string.Empty, "ADB did not start.");
            }

            var stdoutTask = ReadBoundedAsync(
                process.StandardOutput, MaximumOutputCharacters, linked.Token);
            var stderrTask = ReadBoundedAsync(
                process.StandardError, MaximumOutputCharacters, linked.Token);
            await process.WaitForExitAsync(linked.Token).ConfigureAwait(false);
            var standardOutput = await stdoutTask.ConfigureAwait(false);
            _ = await stderrTask.ConfigureAwait(false);

            return process.ExitCode == 0
                ? new AdbCommandExecutionResult(true, 0, standardOutput, "ADB operation completed.")
                : new AdbCommandExecutionResult(
                    false,
                    process.ExitCode,
                    standardOutput,
                    $"ADB operation failed (exit code {process.ExitCode}). Check the USB connection and phone storage access.");
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            TryKill(process);
            await WaitForExitQuietlyAsync(process).ConfigureAwait(false);
            throw;
        }
        catch (OperationCanceledException)
        {
            TryKill(process);
            await WaitForExitQuietlyAsync(process).ConfigureAwait(false);
            return new AdbCommandExecutionResult(
                false, -1, string.Empty,
                timeout >= TimeSpan.FromMinutes(1)
                    ? $"The ADB operation exceeded its {timeout.TotalMinutes:0.#}-minute safety timeout."
                    : $"The ADB operation exceeded its {timeout.TotalSeconds:0}-second safety timeout.");
        }
        catch (Exception exception) when (
            exception is IOException or InvalidOperationException or Win32Exception
                or UnauthorizedAccessException or InvalidDataException)
        {
            TryKill(process);
            await WaitForExitQuietlyAsync(process).ConfigureAwait(false);
            return new AdbCommandExecutionResult(
                false, -1, string.Empty,
                "The ADB file operation failed because the helper returned an invalid or unavailable response.");
        }
    }

    public static IReadOnlyList<AndroidDeviceInfo> ParseAdbDevicesList(string output) =>
        PhoneAdbDeviceListParser.Parse(output);

    public async ValueTask DisposeAsync()
    {
        if (Interlocked.Exchange(ref _disposed, 1) != 0)
        {
            return;
        }

        try
        {
            await StopScreenMirrorAsync().ConfigureAwait(false);
        }
        finally
        {
            _screenLock.Dispose();
        }
    }

    private static Task<VerifiedPhoneToolBundle> VerifyToolBundleAsync(
        CancellationToken cancellationToken) =>
        PhoneToolManifestPolicy.VerifyAsync(
            Path.Combine(AppContext.BaseDirectory, "tools", "scrcpy"),
            cancellationToken);

    private static async Task<AndroidDeviceScanResult> RunAdbDeviceScanAsync(
        VerifiedPhoneToolBundle tools,
        CancellationToken cancellationToken)
    {
        if (!PhoneAdbCommandPolicy.IsAllowed(["devices", "-l"]))
        {
            return new AndroidDeviceScanResult(
                false, Array.Empty<AndroidDeviceInfo>(),
                "The ADB discovery operation is not in the fixed command allowlist.");
        }

        using var process = new Process
        {
            StartInfo = new ProcessStartInfo
            {
                FileName = tools.AdbPath,
                WorkingDirectory = tools.DirectoryPath,
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
                StandardOutputEncoding = new UTF8Encoding(false),
                StandardErrorEncoding = new UTF8Encoding(false)
            }
        };
        process.StartInfo.ArgumentList.Add("devices");
        process.StartInfo.ArgumentList.Add("-l");

        using var timeout = new CancellationTokenSource(AdbTimeout);
        using var linked = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken, timeout.Token);
        try
        {
            if (!process.Start())
            {
                return new AndroidDeviceScanResult(false, Array.Empty<AndroidDeviceInfo>(), "ADB did not start.");
            }

            var stdoutTask = ReadBoundedAsync(process.StandardOutput, MaximumOutputCharacters, linked.Token);
            var stderrTask = ReadBoundedAsync(process.StandardError, MaximumOutputCharacters, linked.Token);
            await process.WaitForExitAsync(linked.Token).ConfigureAwait(false);
            var output = await stdoutTask.ConfigureAwait(false);
            _ = await stderrTask.ConfigureAwait(false);

            if (process.ExitCode != 0)
            {
                return new AndroidDeviceScanResult(
                    false,
                    Array.Empty<AndroidDeviceInfo>(),
                    "ADB device discovery failed. Reconnect the USB cable and try again.");
            }

            var devices = ParseAdbDevicesList(output);
            return new AndroidDeviceScanResult(
                true,
                devices,
                devices.Count == 0
                    ? "ADB is ready; no Android devices were listed."
                    : $"ADB listed {devices.Count} device(s). Only authorized USB devices can open a screen.");
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            TryKill(process);
            await WaitForExitQuietlyAsync(process).ConfigureAwait(false);
            throw;
        }
        catch (OperationCanceledException)
        {
            TryKill(process);
            await WaitForExitQuietlyAsync(process).ConfigureAwait(false);
            return new AndroidDeviceScanResult(
                false,
                Array.Empty<AndroidDeviceInfo>(),
                "ADB device discovery timed out after eight seconds.");
        }
        catch (Exception exception) when (
            exception is IOException or InvalidOperationException or Win32Exception or UnauthorizedAccessException)
        {
            TryKill(process);
            await WaitForExitQuietlyAsync(process).ConfigureAwait(false);
            return new AndroidDeviceScanResult(
                false,
                Array.Empty<AndroidDeviceInfo>(),
                "ADB device discovery failed because the bundled helper returned an invalid or unavailable response.");
        }
    }

    private static async Task<string> ReadBoundedAsync(
        StreamReader reader,
        int maximumCharacters,
        CancellationToken cancellationToken)
    {
        var output = new StringBuilder();
        var buffer = new char[1024];
        while (true)
        {
            var count = await reader.ReadAsync(buffer.AsMemory(), cancellationToken).ConfigureAwait(false);
            if (count == 0)
            {
                return output.ToString();
            }

            if (output.Length + count > maximumCharacters)
            {
                throw new InvalidDataException("ADB output exceeded the configured bound.");
            }

            output.Append(buffer, 0, count);
        }
    }

    private static async Task<string> ComputeSha256Async(
        string path,
        CancellationToken cancellationToken)
    {
        await using var stream = new FileStream(
            path,
            FileMode.Open,
            FileAccess.Read,
            FileShare.Read,
            bufferSize: 64 * 1024,
            options: FileOptions.Asynchronous | FileOptions.SequentialScan);
        var digest = await SHA256.HashDataAsync(stream, cancellationToken).ConfigureAwait(false);
        return Convert.ToHexString(digest);
    }

    private static string SafeMessage(Exception exception) =>
        exception is FileNotFoundException
            ? "the portable package's tools/scrcpy folder is missing"
            : exception is InvalidDataException
                ? "the package manifest or executable hash did not match"
                : "the package files could not be read";

    private static bool IsAlive(Process process)
    {
        try
        {
            return !process.HasExited;
        }
        catch (InvalidOperationException)
        {
            return false;
        }
    }

    private static void TryKill(Process process)
    {
        try
        {
            if (IsAlive(process))
            {
                process.Kill(entireProcessTree: true);
            }
        }
        catch (Exception exception) when (
            exception is InvalidOperationException or Win32Exception or NotSupportedException)
        {
            // Cleanup is best-effort; normal process paths still use explicit deadlines.
        }
    }

    private static async Task WaitForExitQuietlyAsync(Process process)
    {
        try
        {
            await process.WaitForExitAsync().WaitAsync(TimeSpan.FromSeconds(2)).ConfigureAwait(false);
        }
        catch (Exception exception) when (
            exception is TimeoutException or InvalidOperationException or Win32Exception)
        {
            // The scan already returns a bounded failure state.
        }
    }


    private static bool TryGetLocalAvailableFreeSpace(string destinationPath, out long availableBytes)
    {
        availableBytes = 0;
        try
        {
            var fullPath = Path.GetFullPath(destinationPath);
            var rootPath = Path.GetPathRoot(fullPath);
            if (string.IsNullOrWhiteSpace(rootPath))
            {
                return false;
            }

            var drive = new DriveInfo(rootPath);
            if (!drive.IsReady)
            {
                return false;
            }

            availableBytes = drive.AvailableFreeSpace;
            return availableBytes >= 0;
        }
        catch (Exception exception) when (
            exception is IOException or UnauthorizedAccessException or ArgumentException
                or InvalidOperationException or NotSupportedException
                or System.Security.SecurityException or Win32Exception)
        {
            // A missing/unreadable destination volume must fail before ADB starts a download.
            return false;
        }
    }
}
