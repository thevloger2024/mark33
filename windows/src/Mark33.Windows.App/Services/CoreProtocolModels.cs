using System.Text.Json;
using System.Text.Json.Serialization;

namespace Mark33.Windows.App.Services;

internal sealed record CoreRequest(
    [property: JsonPropertyName("requestId")] string RequestId,
    [property: JsonPropertyName("command")] string Command,
    [property: JsonPropertyName("payload")] object Payload);

internal sealed class CoreResponse
{
    [JsonPropertyName("requestId")]
    public string? RequestId { get; init; }

    [JsonPropertyName("ok")]
    public bool Ok { get; init; }

    [JsonPropertyName("data")]
    public JsonElement? Data { get; init; }

    [JsonPropertyName("error")]
    public CoreError? Error { get; init; }
}

internal sealed class CoreError
{
    [JsonPropertyName("code")]
    public string Code { get; init; } = "unknown";

    [JsonPropertyName("message")]
    public string Message { get; init; } = "An unknown core error occurred.";
}

internal sealed record CoreStartResult(bool Started, string Message);
