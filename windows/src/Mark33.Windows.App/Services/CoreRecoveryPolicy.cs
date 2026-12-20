namespace Mark33.Windows.App.Services;

public sealed class CoreRecoveryPolicy
{
    private static readonly TimeSpan Window = TimeSpan.FromMinutes(5);
    private static readonly TimeSpan[] Delays = [TimeSpan.FromSeconds(1), TimeSpan.FromSeconds(3), TimeSpan.FromSeconds(10)];
    private readonly Queue<DateTimeOffset> _attempts = new();

    public bool TrySchedule(DateTimeOffset now, out TimeSpan delay)
    {
        while (_attempts.Count > 0 && now - _attempts.Peek() >= Window) _attempts.Dequeue();
        if (_attempts.Count >= Delays.Length)
        {
            delay = TimeSpan.Zero;
            return false;
        }
        delay = Delays[_attempts.Count];
        _attempts.Enqueue(now);
        return true;
    }

    public void Reset() => _attempts.Clear();
}
