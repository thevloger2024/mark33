#![forbid(unsafe_code)]

mod protocol;
mod service;

fn main() {
    if let Err(error) = service::run() {
        eprintln!("MARK 33 core stopped: {error}");
        std::process::exit(2);
    }
}
