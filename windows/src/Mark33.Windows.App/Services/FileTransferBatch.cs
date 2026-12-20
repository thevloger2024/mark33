namespace Mark33.Windows.App.Services;

internal sealed record FileTransferBatchResult(int Completed, int Total, string? Failure);

internal static class FileTransferBatch
{
    public static async Task<FileTransferBatchResult> RunAsync<T>(
        IReadOnlyList<T> items,
        Func<T, CancellationToken, Task<PhoneFileTransferResult>> transfer,
        Action<int, int, T> onStarting,
        CancellationToken cancellationToken)
    {
        var completed = 0;
        foreach (var item in items)
        {
            cancellationToken.ThrowIfCancellationRequested();
            onStarting(completed + 1, items.Count, item);
            var result = await transfer(item, cancellationToken);
            if (!result.Succeeded) return new(completed, items.Count, result.Message);
            completed++;
        }
        return new(completed, items.Count, null);
    }
}
