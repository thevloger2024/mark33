namespace Mark33.Windows.App.Services;

internal sealed class PhoneDeviceIdentityService
{
    private readonly PhoneToolService _phoneTools;
    private readonly SemaphoreSlim _operationLock = new(1, 1);

    public PhoneDeviceIdentityService(PhoneToolService phoneTools)
    {
        _phoneTools = phoneTools ?? throw new ArgumentNullException(nameof(phoneTools));
    }

    public async Task<PhoneDeviceIdentityResult> RefreshAsync(
        string serial,
        CancellationToken cancellationToken = default)
    {
        await _operationLock.WaitAsync(cancellationToken).ConfigureAwait(false);
        try
        {
            var properties = new Dictionary<string, string>(StringComparer.Ordinal)
            {
                ["manufacturer"] = await ReadPropertyAsync(
                    serial, "ro.product.manufacturer", cancellationToken).ConfigureAwait(false),
                ["model"] = await ReadPropertyAsync(
                    serial, "ro.product.model", cancellationToken).ConfigureAwait(false),
                ["androidVersion"] = await ReadPropertyAsync(
                    serial, "ro.build.version.release", cancellationToken).ConfigureAwait(false),
                ["apiLevel"] = await ReadPropertyAsync(
                    serial, "ro.build.version.sdk", cancellationToken).ConfigureAwait(false),
                ["securityPatch"] = await ReadPropertyAsync(
                    serial, "ro.build.version.security_patch", cancellationToken).ConfigureAwait(false)
            };

            var identity = PhoneDeviceIdentityParser.Parse(properties);
            if (identity is null)
            {
                return new PhoneDeviceIdentityResult(
                    false,
                    null,
                    "The phone did not return enough valid public build properties to identify its model and Android version.");
            }

            return new PhoneDeviceIdentityResult(
                true,
                identity,
                "Device model and Android build information refreshed.");
        }
        catch (PhoneIdentityQueryException exception)
        {
            return new PhoneDeviceIdentityResult(false, null, exception.Message);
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

    private async Task<string> ReadPropertyAsync(
        string serial,
        string propertyName,
        CancellationToken cancellationToken)
    {
        var result = await _phoneTools.RunReadOnlyDeviceCommandAsync(
            serial,
            ["shell", "getprop", propertyName],
            TimeSpan.FromSeconds(10),
            cancellationToken).ConfigureAwait(false);

        if (!result.Succeeded)
        {
            throw new PhoneIdentityQueryException(result.Message);
        }

        return result.StandardOutput.Trim();
    }

    private sealed class PhoneIdentityQueryException(string message) : Exception(message)
    {
    }
}
