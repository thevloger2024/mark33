using System.Diagnostics;
using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneScrcpySessionExitTests
{
    public static Task NotifiesForTheCurrentScrcpyProcess()
    {
        using var active = new Process();
        Assert(PhoneScrcpyExitNotificationPolicy.IsCurrentSession(active, active),
            "The currently tracked scrcpy process should be eligible for an exit notification.");
        return Task.CompletedTask;
    }

    public static Task IgnoresExitWhenNoSessionIsTracked()
    {
        using var exited = new Process();
        Assert(!PhoneScrcpyExitNotificationPolicy.IsCurrentSession(null, exited),
            "An exit notification must not be raised when no session is tracked.");
        return Task.CompletedTask;
    }

    public static Task IgnoresAStalePreviousProcess()
    {
        using var previous = new Process();
        using var current = new Process();
        Assert(!PhoneScrcpyExitNotificationPolicy.IsCurrentSession(current, previous),
            "An old scrcpy process must not update the newer screen session.");
        return Task.CompletedTask;
    }

    public static Task AcceptsOnlyTheReplacementSession()
    {
        using var previous = new Process();
        using var replacement = new Process();

        Assert(!PhoneScrcpyExitNotificationPolicy.IsCurrentSession(replacement, previous),
            "The replaced process must be ignored.");
        Assert(PhoneScrcpyExitNotificationPolicy.IsCurrentSession(replacement, replacement),
            "The new active process should remain eligible for its own exit notification.");
        return Task.CompletedTask;
    }

    public static Task RejectsMissingExitedProcess()
    {
        using var active = new Process();
        var rejected = false;
        try
        {
            _ = PhoneScrcpyExitNotificationPolicy.IsCurrentSession(active, null);
        }
        catch (ArgumentNullException)
        {
            rejected = true;
        }

        Assert(rejected, "The exit policy must reject a missing Process instance.");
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
