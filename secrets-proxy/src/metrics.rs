use std::sync::Arc;
use std::sync::atomic::{AtomicU64, Ordering};
use std::time::Instant;

pub struct CallLog {
    pub route: &'static str,
    pub key_name: String,
    pub status: u16,
    pub request_bytes: Arc<AtomicU64>,
    pub response_bytes: u64,
    start: Instant,
}

impl CallLog {
    pub fn start() -> CallLog {
        CallLog {
            route: "",
            key_name: String::new(),
            status: 0,
            request_bytes: Arc::default(),
            response_bytes: 0,
            start: Instant::now(),
        }
    }
}

impl Drop for CallLog {
    fn drop(&mut self) {
        let elapsed = self.start.elapsed();
        let status = self.status.to_string();
        metrics::counter!(
            "secrets_proxy_requests_total",
            "route" => self.route,
            "key_name" => self.key_name.clone(),
            "status" => status.clone()
        )
        .increment(1);
        metrics::histogram!("secrets_proxy_request_duration_seconds", "route" => self.route, "status" => status)
            .record(elapsed.as_secs_f64());
        tracing::info!(
            route = self.route,
            key_name = %self.key_name,
            status = self.status,
            duration_ms = elapsed.as_millis() as u64,
            request_bytes = self.request_bytes.load(Ordering::Relaxed),
            response_bytes = self.response_bytes,
            "proxied call"
        );
    }
}
