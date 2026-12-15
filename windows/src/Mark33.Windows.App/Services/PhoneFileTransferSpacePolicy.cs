namespace Mark33.Windows.App.Services;

internal static class PhoneFileTransferSpacePolicy
{
    public static bool HasEnoughSpace(long requiredBytes, long availableBytes) =>
        requiredBytes >= 0
        && requiredBytes <= PhoneFileTransferPolicy.MaximumTransferBytes
        && availableBytes >= 0
        && availableBytes >= requiredBytes;
}
