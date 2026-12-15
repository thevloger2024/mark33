using Mark33.Windows.App;

namespace Mark33.Windows.Tests;

internal static class PhoneFileTransferCancellationTests
{
    public static Task HasNoActiveTransferByDefault()
    {
        using var policy = new PhoneFileTransferCancellationPolicy();
        Assert(!policy.IsActive, "No transfer should be active initially.");
        Assert(!policy.CanCancel, "Cancel should be disabled before a transfer begins.");
        Assert(!policy.TryCancel(), "Cancellation should fail when no transfer is active.");
        return Task.CompletedTask;
    }

    public static Task CancelsActiveTransferOnce()
    {
        using var policy = new PhoneFileTransferCancellationPolicy();
        var token = policy.Begin(CancellationToken.None);

        Assert(policy.IsActive && policy.CanCancel, "An active transfer should expose a cancel action.");
        Assert(policy.TryCancel(), "The first cancellation should be accepted.");
        Assert(token.IsCancellationRequested, "The active transfer token was not cancelled.");
        Assert(!policy.CanCancel, "Cancel should disable after cancellation begins.");
        Assert(!policy.TryCancel(), "Repeated cancellation should not report a second active cancellation.");
        policy.Complete();
        Assert(!policy.IsActive, "Completing the operation should clear active state.");
        return Task.CompletedTask;
    }

    public static Task CompletionClearsActiveTransfer()
    {
        using var policy = new PhoneFileTransferCancellationPolicy();
        var token = policy.Begin(CancellationToken.None);
        policy.Complete();

        Assert(!policy.IsActive && !policy.CanCancel, "Completed transfers must not remain cancellable.");
        Assert(!policy.TryCancel(), "A completed transfer must not receive a later cancel request.");
        Assert(!token.IsCancellationRequested, "Normal completion must not be misreported as cancellation.");
        return Task.CompletedTask;
    }

    public static Task FollowsOwnerShutdownCancellation()
    {
        using var owner = new CancellationTokenSource();
        using var policy = new PhoneFileTransferCancellationPolicy();
        var token = policy.Begin(owner.Token);

        owner.Cancel();
        Assert(token.IsCancellationRequested, "App shutdown cancellation must reach the active file transfer.");
        Assert(!policy.CanCancel, "A shutdown-cancelled transfer should no longer accept another cancel action.");
        policy.Complete();
        return Task.CompletedTask;
    }

    public static Task RejectsOverlappingTransferSessions()
    {
        using var policy = new PhoneFileTransferCancellationPolicy();
        _ = policy.Begin(CancellationToken.None);

        var rejected = false;
        try
        {
            _ = policy.Begin(CancellationToken.None);
        }
        catch (InvalidOperationException)
        {
            rejected = true;
        }

        Assert(rejected, "A second transfer must not replace the active cancellation source.");
        policy.Complete();
        _ = policy.Begin(CancellationToken.None);
        Assert(policy.IsActive, "A new transfer should be allowed after the previous one completes.");
        policy.Complete();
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
