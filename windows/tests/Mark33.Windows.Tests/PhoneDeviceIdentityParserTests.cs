using Mark33.Windows.App.Services;

namespace Mark33.Windows.Tests;

internal static class PhoneDeviceIdentityParserTests
{
    public static Task ParsesPublicDeviceIdentity()
    {
        var properties = new Dictionary<string, string>(StringComparer.Ordinal)
        {
            ["manufacturer"] = "Xiaomi",
            ["model"] = "POCO M6 5G",
            ["androidVersion"] = "15",
            ["apiLevel"] = "35",
            ["securityPatch"] = "2026-11-01"
        };

        var identity = PhoneDeviceIdentityParser.Parse(properties);
        Assert(identity is not null, "Valid public build properties should parse.");
        Assert(identity.Manufacturer == "Xiaomi", "Manufacturer mismatch.");
        Assert(identity.Model == "POCO M6 5G", "Model mismatch.");
        Assert(identity.AndroidVersion == "15" && identity.ApiLevel == "35",
            "Android release or API level mismatch.");
        Assert(identity.SecurityPatch == "2026-11-01", "Security patch mismatch.");
        Assert(identity.DisplayName == "Xiaomi POCO M6 5G", "Display name mismatch.");
        return Task.CompletedTask;
    }

    public static Task RejectsMissingOrUnsafeRequiredProperties()
    {
        var missingModel = new Dictionary<string, string>
        {
            ["manufacturer"] = "Xiaomi",
            ["androidVersion"] = "15"
        };
        Assert(PhoneDeviceIdentityParser.Parse(missingModel) is null,
            "A missing model must not be fabricated.");

        var controlValue = new Dictionary<string, string>
        {
            ["manufacturer"] = "Xiaomi",
            ["model"] = "POCO\nM6",
            ["androidVersion"] = "15"
        };
        var sanitized = PhoneDeviceIdentityParser.Parse(controlValue);
        Assert(sanitized is not null && sanitized.Model == "POCOM6",
            "Control characters must not be displayed.");

        var badMetadata = new Dictionary<string, string>
        {
            ["manufacturer"] = "Xiaomi",
            ["model"] = "POCO M6 5G",
            ["androidVersion"] = "15",
            ["apiLevel"] = "999",
            ["securityPatch"] = "not-a-date"
        };
        var partial = PhoneDeviceIdentityParser.Parse(badMetadata);
        Assert(partial is not null, "Valid required properties should allow an identity snapshot.");
        Assert(partial.ApiLevel == "Not reported" && partial.SecurityPatch == "Not reported",
            "Invalid optional metadata must remain unavailable.");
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
