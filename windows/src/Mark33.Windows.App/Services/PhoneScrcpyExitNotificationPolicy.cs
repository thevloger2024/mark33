using System.Diagnostics;

namespace Mark33.Windows.App.Services;

internal sealed class PhoneScrcpyExitedEventArgs : EventArgs
{
    public PhoneScrcpyExitedEventArgs(int exitCode)
    {
        ExitCode = exitCode;
    }

    public int ExitCode { get; }
}

internal static class PhoneScrcpyExitNotificationPolicy
{
    public static bool IsCurrentSession(Process? activeProcess, Process? exitedProcess)
    {
        ArgumentNullException.ThrowIfNull(exitedProcess);
        return activeProcess is not null
            && ReferenceEquals(activeProcess, exitedProcess);
    }
}
