namespace Mark33.Windows.App.Services;

internal sealed record PhoneDeviceIdentitySnapshot(
    string Manufacturer,
    string Model,
    string AndroidVersion,
    string ApiLevel,
    string SecurityPatch)
{
    public string DisplayName =>
        string.Equals(Manufacturer, "Not reported", StringComparison.OrdinalIgnoreCase)
            ? Model
            : $"{Manufacturer} {Model}";
}

internal sealed record PhoneDeviceIdentityResult(
    bool Succeeded,
    PhoneDeviceIdentitySnapshot? Identity,
    string Message);
