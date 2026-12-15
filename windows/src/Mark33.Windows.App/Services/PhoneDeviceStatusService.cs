namespace Mark33.Windows.App.Services;

internal sealed class PhoneDeviceStatusService
{
    private readonly PhoneToolService _phoneTools;
    private readonly SemaphoreSlim _operationLock = new(1, 1);

    public PhoneDeviceStatusService(PhoneToolService phoneTools)
    {
        _phoneTools = phoneTools ?? throw new ArgumentNullException(nameof(phoneTools));
    }

    public async Task<PhoneDeviceStatusResult> RefreshAsync(
        string serial,
        CancellationToken cancellationToken = default)
    {
        await _operationLock.WaitAsync(cancellationToken).ConfigureAwait(false);
        try
        {
            var batteryCommand = await _phoneTools.RunReadOnlyDeviceCommandAsync(
                serial,
                ["shell", "dumpsys", "battery"],
                TimeSpan.FromSeconds(15),
                cancellationToken).ConfigureAwait(false);

            if (!batteryCommand.Succeeded)
            {
                return new PhoneDeviceStatusResult(
                    false, null, null, batteryCommand.Message);
            }

            var battery = PhoneDeviceStatusParser.ParseBattery(batteryCommand.StandardOutput);
            if (battery is null)
            {
                return new PhoneDeviceStatusResult(
                    false, null, null,
                    "The phone returned battery information in an unsupported format. No values were guessed.");
            }

            var storageCommand = await _phoneTools.RunReadOnlyDeviceCommandAsync(
                serial,
                ["shell", "df", "-k", "/sdcard"],
                TimeSpan.FromSeconds(15),
                cancellationToken).ConfigureAwait(false);

            if (!storageCommand.Succeeded)
            {
                return new PhoneDeviceStatusResult(
                    false, battery, null, storageCommand.Message);
            }

            var storage = PhoneDeviceStatusParser.ParseStorage(storageCommand.StandardOutput);
            if (storage is null)
            {
                return new PhoneDeviceStatusResult(
                    false, battery, null,
                    "The phone returned storage information in an unsupported format. No values were guessed.");
            }

            return new PhoneDeviceStatusResult(
                true,
                battery,
                storage,
                "Battery and shared-storage status refreshed from the selected USB phone.");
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
