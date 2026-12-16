using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneFileTransferSpacePolicyTests
{
    public static Task AcceptsExactFit()
    {
        Assert(PhoneFileTransferSpacePolicy.HasEnoughSpace(1024, 1024),
            "A transfer should be allowed when available space exactly matches its size.");
        return Task.CompletedTask;
    }

    public static Task RejectsOneByteShort()
    {
        Assert(!PhoneFileTransferSpacePolicy.HasEnoughSpace(1024, 1023),
            "A transfer must be rejected when only one byte less than its size is available.");
        return Task.CompletedTask;
    }

    public static Task AllowsZeroByteTransferWithoutFreeSpace()
    {
        Assert(PhoneFileTransferSpacePolicy.HasEnoughSpace(0, 0),
            "A zero-byte transfer should not require positive free space.");
        return Task.CompletedTask;
    }

    public static Task RejectsNegativeRequiredBytes()
    {
        Assert(!PhoneFileTransferSpacePolicy.HasEnoughSpace(-1, 1024),
            "A negative requested size must be rejected.");
        return Task.CompletedTask;
    }

    public static Task RejectsNegativeAvailableBytes()
    {
        Assert(!PhoneFileTransferSpacePolicy.HasEnoughSpace(1, -1),
            "A negative available-space value must be rejected.");
        return Task.CompletedTask;
    }

    public static Task RejectsTransferAboveMaximum()
    {
        Assert(!PhoneFileTransferSpacePolicy.HasEnoughSpace(
                PhoneFileTransferPolicy.MaximumTransferBytes + 1,
                PhoneFileTransferPolicy.MaximumTransferBytes + 1),
            "The space policy must preserve the existing 512 MiB transfer limit.");
        return Task.CompletedTask;
    }

    private static void Assert(bool condition, string message)
    {
        if (!condition)
        {
            throw new InvalidOperationException(message);
        }
    }
}
