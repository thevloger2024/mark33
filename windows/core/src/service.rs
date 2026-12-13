use std::io::{self, BufRead, BufReader, BufWriter, Write};

use crate::protocol::{dispatch, parse_request, CoreResponse, MAX_REQUEST_BYTES};

pub fn run() -> io::Result<()> {
    let stdin = io::stdin();
    let stdout = io::stdout();
    let mut reader = BufReader::new(stdin.lock());
    let mut writer = BufWriter::new(stdout.lock());
    let mut line = Vec::with_capacity(1024);

    loop {
        if !read_bounded_line(&mut reader, &mut line)? {
            break;
        }

        let (response, should_exit) = match std::str::from_utf8(&line) {
            Ok(text) => match parse_request(text) {
                Ok(request) => dispatch(request),
                Err(error) => (error, false),
            },
            Err(_) => (
                CoreResponse::failure(
                    None,
                    "invalid_utf8",
                    "The request must be valid UTF-8.",
                ),
                false,
            ),
        };

        serde_json::to_writer(&mut writer, &response)
            .map_err(io::Error::other)?;
        writer.write_all(b"\n")?;
        writer.flush()?;

        if should_exit {
            break;
        }
    }

    Ok(())
}

fn read_bounded_line<R: BufRead>(reader: &mut R, output: &mut Vec<u8>) -> io::Result<bool> {
    output.clear();

    loop {
        let (bytes_to_consume, reached_newline, chunk) = {
            let available = reader.fill_buf()?;
            if available.is_empty() {
                return Ok(!output.is_empty());
            }

            let newline = available.iter().position(|byte| *byte == b'\n');
            let count = newline.map_or(available.len(), |position| position + 1);
            (count, newline.is_some(), available[..count].to_vec())
        };

        reader.consume(bytes_to_consume);

        if output.len() + chunk.len() > MAX_REQUEST_BYTES + 2 {
            return Err(io::Error::new(
                io::ErrorKind::InvalidData,
                "IPC request exceeded the configured line limit",
            ));
        }

        output.extend_from_slice(&chunk);

        if reached_newline {
            if output.last() == Some(&b'\n') {
                output.pop();
            }
            if output.last() == Some(&b'\r') {
                output.pop();
            }
            return Ok(true);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reads_multiple_lines_without_losing_buffered_bytes() {
        let input = b"first\nsecond\n";
        let mut reader = BufReader::new(&input[..]);
        let mut output = Vec::new();

        assert!(read_bounded_line(&mut reader, &mut output).expect("first line"));
        assert_eq!(output, b"first");

        assert!(read_bounded_line(&mut reader, &mut output).expect("second line"));
        assert_eq!(output, b"second");

        assert!(!read_bounded_line(&mut reader, &mut output).expect("EOF"));
    }

    #[test]
    fn reads_final_line_without_trailing_newline() {
        let input = b"last-line";
        let mut reader = BufReader::new(&input[..]);
        let mut output = Vec::new();

        assert!(read_bounded_line(&mut reader, &mut output).expect("final line"));
        assert_eq!(output, b"last-line");
        assert!(!read_bounded_line(&mut reader, &mut output).expect("EOF"));
    }


    #[test]
    fn accepts_maximum_payload_with_crlf_delimiter() {
        let mut input = vec![b'a'; MAX_REQUEST_BYTES];
        input.extend_from_slice(b"\r\n");
        let mut reader = BufReader::new(&input[..]);
        let mut output = Vec::new();

        assert!(read_bounded_line(&mut reader, &mut output).expect("maximum CRLF line"));
        assert_eq!(output.len(), MAX_REQUEST_BYTES);
        assert!(output.iter().all(|byte| *byte == b'a'));
    }

    #[test]
    fn returns_final_oversized_unterminated_line_for_schema_rejection() {
        let input = vec![b'a'; MAX_REQUEST_BYTES + 1];
        let mut reader = BufReader::new(&input[..]);
        let mut output = Vec::new();

        assert!(read_bounded_line(&mut reader, &mut output).expect("bounded final line"));
        assert_eq!(output.len(), MAX_REQUEST_BYTES + 1);

        let text = std::str::from_utf8(&output).expect("test data is UTF-8");
        let response = parse_request(text).expect_err("oversized final line must be rejected");
        assert_eq!(response.error.expect("error details").code, "request_too_large");
    }

    #[test]
    fn rejects_line_that_exceeds_limit() {
        let input = vec![b'a'; MAX_REQUEST_BYTES + 3];
        let mut reader = BufReader::new(&input[..]);
        let mut output = Vec::new();

        let error = read_bounded_line(&mut reader, &mut output)
            .expect_err("oversized IPC line must fail");

        assert_eq!(error.kind(), io::ErrorKind::InvalidData);
    }
}
