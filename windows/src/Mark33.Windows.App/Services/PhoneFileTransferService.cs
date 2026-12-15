using System.IO;

namespace Mark33.Windows.App.Services;

internal sealed class PhoneFileTransferService
{
    private readonly PhoneToolService _phoneTools;
    private readonly SemaphoreSlim _operationLock = new(1, 1);

    public PhoneFileTransferService(PhoneToolService phoneTools)
    {
        _phoneTools = phoneTools ?? throw new ArgumentNullException(nameof(phoneTools));
    }

    public async Task WaitForIdleAsync()
    {
        await _operationLock.WaitAsync(CancellationToken.None).ConfigureAwait(false);
        _operationLock.Release();
    }

    public async Task<PhoneFileListResult> ListPhoneDownloadsAsync(
        string serial,
        CancellationToken cancellationToken = default)
    {
        await _operationLock.WaitAsync(cancellationToken).ConfigureAwait(false);
        try
        {
            return await _phoneTools.ListPhoneDownloadsAsync(serial, cancellationToken)
                .ConfigureAwait(false);
        }
        finally
        {
            _operationLock.Release();
        }
    }

    public async Task<PhoneFileTransferResult> SendToPhoneAsync(
        string serial,
        string localSourcePath,
        CancellationToken cancellationToken = default)
    {
        if (!PhoneFileTransferPolicy.TryValidateLocalSource(
                localSourcePath, out var fullPath, out var expectedLength, out var validationMessage))
        {
            return new PhoneFileTransferResult(false, validationMessage);
        }

        var fileName = Path.GetFileName(fullPath);
        if (!PhoneFileTransferPolicy.IsSafeFileName(fileName))
        {
            return new PhoneFileTransferResult(
                false,
                "Use a simple filename containing letters, numbers, dots, dashes or underscores before sending.");
        }

        await _operationLock.WaitAsync(cancellationToken).ConfigureAwait(false);
        try
        {
            var result = await _phoneTools.PushPhoneDownloadAsync(
                serial, fullPath, fileName, expectedLength, cancellationToken).ConfigureAwait(false);
            return result;
        }
        finally
        {
            _operationLock.Release();
        }
    }

    public async Task<PhoneFileTransferResult> ReceiveFromPhoneAsync(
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
                localDestinationPath, out var fullPath, out var validationMessage))
        {
            return new PhoneFileTransferResult(false, validationMessage);
        }

        await _operationLock.WaitAsync(cancellationToken).ConfigureAwait(false);
        try
        {
            return await _phoneTools.PullPhoneDownloadAsync(
                serial, remoteFileName, fullPath, cancellationToken).ConfigureAwait(false);
        }
        finally
        {
            _operationLock.Release();
        }
    }
}
