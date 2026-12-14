use serde::{Deserialize, Serialize};
use serde_json::{Value, json};

pub const MAX_REQUEST_BYTES: usize = 64 * 1024;
pub const MAX_REQUEST_ID_LENGTH: usize = 128;

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase", deny_unknown_fields)]
pub struct CoreRequest {
    pub request_id: String,
    pub command: String,
    #[serde(default)]
    pub payload: Value,
}

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct CoreResponse {
    pub request_id: Option<String>,
    pub ok: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub data: Option<Value>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub error: Option<CoreError>,
}

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct CoreError {
    pub code: &'static str,
    pub message: &'static str,
}

impl CoreResponse {
    pub fn success(request_id: String, data: Value) -> Self {
        Self {
            request_id: Some(request_id),
            ok: true,
            data: Some(data),
            error: None,
        }
    }

    pub fn failure(request_id: Option<String>, code: &'static str, message: &'static str) -> Self {
        Self {
            request_id,
            ok: false,
            data: None,
            error: Some(CoreError { code, message }),
        }
    }
}

pub fn parse_request(input: &str) -> Result<CoreRequest, CoreResponse> {
    if input.len() > MAX_REQUEST_BYTES {
        return Err(CoreResponse::failure(
            None,
            "request_too_large",
            "The request exceeded the maximum allowed size.",
        ));
    }

    let request: CoreRequest = serde_json::from_str(input).map_err(|_| {
        CoreResponse::failure(None, "invalid_json", "The request is not valid JSON.")
    })?;

    if request.request_id.trim().is_empty() || request.request_id.len() > MAX_REQUEST_ID_LENGTH {
        return Err(CoreResponse::failure(
            None,
            "invalid_request_id",
            "The request ID is missing or exceeds the allowed length.",
        ));
    }

    if request.command.trim().is_empty() || request.command.len() > 64 {
        return Err(CoreResponse::failure(
            Some(request.request_id),
            "invalid_command",
            "The command is missing or exceeds the allowed length.",
        ));
    }

    Ok(request)
}

pub fn dispatch(request: CoreRequest) -> (CoreResponse, bool) {
    // W0 commands do not consume command-specific input yet. Explicitly read
    // and drop the envelope field so the JSON contract stays intact without
    // inventing command semantics or suppressing the unused-field warning.
    let _payload = request.payload;
    let CoreRequest {
        request_id,
        command,
        ..
    } = request;

    match command.as_str() {
        "health" => (
            CoreResponse::success(
                request_id,
                json!({
                    "service": "mark33-core",
                    "status": "ready",
                    "version": env!("CARGO_PKG_VERSION"),
                    "protocolVersion": 1
                }),
            ),
            false,
        ),
        "capabilities" => (
            CoreResponse::success(
                request_id,
                json!({
                    "capabilities": [
                        "core.health",
                        "core.capabilities",
                        "core.diagnostics",
                        "core.shutdown"
                    ],
                    "deviceControl": "not_configured"
                }),
            ),
            false,
        ),
        "diagnostics" => (
            CoreResponse::success(
                request_id,
                json!({
                    "connection": "disconnected",
                    "pairing": "not_paired",
                    "screenEngine": "not_configured",
                    "activeChildProcesses": 0
                }),
            ),
            false,
        ),
        "shutdown" => (
            CoreResponse::success(
                request_id,
                json!({
                    "accepted": true,
                    "status": "stopping"
                }),
            ),
            true,
        ),
        _ => (
            CoreResponse::failure(
                Some(request_id),
                "unknown_command",
                "The requested command is not supported by this core version.",
            ),
            false,
        ),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn request(command: &str) -> CoreRequest {
        CoreRequest {
            request_id: "test-request-1".to_owned(),
            command: command.to_owned(),
            payload: Value::Null,
        }
    }

    #[test]
    fn parses_valid_health_request() {
        let parsed = parse_request(r#"{"requestId":"abc-123","command":"health","payload":{}}"#)
            .expect("valid request should parse");

        assert_eq!(parsed.request_id, "abc-123");
        assert_eq!(parsed.command, "health");
    }

    #[test]
    fn rejects_unknown_request_fields() {
        let error =
            parse_request(r#"{"requestId":"abc-123","command":"health","unexpected":true}"#)
                .expect_err("unknown fields must be rejected");

        assert_eq!(error.error.expect("error details").code, "invalid_json");
    }

    #[test]
    fn rejects_malformed_json() {
        let error = parse_request("{not-json}").expect_err("invalid JSON must fail");

        assert_eq!(error.error.expect("error details").code, "invalid_json");
    }

    #[test]
    fn rejects_empty_request_id() {
        let error = parse_request(r#"{"requestId":" ","command":"health"}"#)
            .expect_err("empty request ID must fail");

        assert_eq!(
            error.error.expect("error details").code,
            "invalid_request_id"
        );
    }

    #[test]
    fn rejects_oversized_request() {
        let oversized = "x".repeat(MAX_REQUEST_BYTES + 1);
        let error = parse_request(&oversized).expect_err("oversized input must fail");

        assert_eq!(
            error.error.expect("error details").code,
            "request_too_large"
        );
    }

    #[test]
    fn health_reports_real_core_state_not_phone_connection() {
        let (response, should_exit) = dispatch(request("health"));
        let data = response.data.expect("health payload");

        assert!(response.ok);
        assert!(!should_exit);
        assert_eq!(data["service"], "mark33-core");
        assert_eq!(data["status"], "ready");
    }

    #[test]
    fn health_accepts_the_existing_non_null_payload_envelope() {
        let parsed = parse_request(
            r#"{"requestId":"abc-123","command":"health","payload":{"futureOption":true}}"#,
        )
        .expect("the established payload envelope should remain accepted");
        let (response, should_exit) = dispatch(parsed);
        let data = response.data.expect("health payload");

        assert!(response.ok);
        assert!(!should_exit);
        assert_eq!(data["service"], "mark33-core");
        assert_eq!(data["status"], "ready");
    }

    #[test]
    fn unsupported_commands_are_rejected() {
        let (response, should_exit) = dispatch(request("run_arbitrary_shell"));

        assert!(!response.ok);
        assert!(!should_exit);
        assert_eq!(
            response.error.expect("error details").code,
            "unknown_command"
        );
    }

    #[test]
    fn shutdown_is_explicit_and_acknowledged() {
        let (response, should_exit) = dispatch(request("shutdown"));

        assert!(response.ok);
        assert!(should_exit);
        assert_eq!(response.data.expect("shutdown payload")["accepted"], true);
    }
}
