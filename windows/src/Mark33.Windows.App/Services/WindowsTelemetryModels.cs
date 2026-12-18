namespace Mark33.Windows.App.Services;

internal sealed record WindowsTelemetrySnapshot(
    DateTimeOffset CapturedAtUtc,
    string PowerLineStatus,
    string BatteryChargeStatus,
    int? BatteryPercent,
    string SystemDrive,
    long? SystemDriveTotalBytes,
    long? SystemDriveFreeBytes,
    string NetworkStatus,
    string NetworkType,
    double? DownloadBytesPerSecond,
    double? UploadBytesPerSecond,
    string WifiSignalStatus,
    string DisplayBrightnessStatus);
