namespace Mark33.Windows.App.Services;

internal sealed class PhoneScreenCaptureService
{
    private readonly PhoneToolService _phoneTools;
    private readonly SemaphoreSlim _operationLock = new(1, 1);

    public PhoneScreenCaptureService(PhoneToolService phoneTools)
    {
        _phoneTools = phoneTools ?? throw new ArgumentNullException(nameof(phoneTools));
    }

    public async Task<PhoneScreenshotSaveResult> CaptureAndSaveAsync(
        string serial,
        string destinationPath,
        CancellationToken cancellationToken = default)
    {
        if (!PhoneScreenshotPolicy.TryValidateDestination(
                destinationPath, out var fullPath, out var pathMessage))
        {
            return new PhoneScreenshotSaveResult(false, pathMessage);
        }

        await _operationLock.WaitAsync(cancellationToken).ConfigureAwait(false);
        try
        {
            var capture = await _phoneTools.CapturePhoneScreenshotAsync(
                serial, cancellationToken).ConfigureAwait(false);
            if (!capture.Succeeded || capture.PngBytes is null)
            {
                return new PhoneScreenshotSaveResult(false, capture.Message);
            }

            return await PhoneScreenshotPolicy.SaveWithoutOverwriteAsync(
                capture.PngBytes, fullPath, cancellationToken).ConfigureAwait(false);
        }
        finally
        {
            _operationLock.Release();
        }
    }

    public async Task WaitForIdleAsync()
    {
        await _operationLock.WaitAsync(CancellationToken.None).ConfigureAwait(false);
        _operationLock.Release();
    }
}
