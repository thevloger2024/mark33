namespace Mark33.Windows.App.Services;

internal sealed record PhoneBatterySnapshot(
    int LevelPercent,
    string Status,
    string Charger,
    decimal? TemperatureCelsius,
    int? VoltageMillivolts,
    string? Technology);

internal sealed record PhoneStorageSnapshot(
    long TotalBytes,
    long UsedBytes,
    long FreeBytes,
    int UsedPercent,
    string MountPoint)
{
    public double UsedGiB => UsedBytes / 1024d / 1024d / 1024d;
    public double FreeGiB => FreeBytes / 1024d / 1024d / 1024d;
    public double TotalGiB => TotalBytes / 1024d / 1024d / 1024d;
}

internal sealed record PhoneDeviceStatusResult(
    bool Succeeded,
    PhoneBatterySnapshot? Battery,
    PhoneStorageSnapshot? Storage,
    string Message);
