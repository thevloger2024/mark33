namespace Mark33.Windows.App.Services;

internal sealed record PhoneScreenshotCaptureResult(
    bool Succeeded,
    byte[]? PngBytes,
    int Width,
    int Height,
    string Message);

internal sealed record PhoneScreenshotSaveResult(
    bool Succeeded,
    string Message,
    long BytesSaved = 0);
