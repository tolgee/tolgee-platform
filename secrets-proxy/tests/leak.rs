mod common;

use std::io::Write;
use std::sync::{Arc, Mutex};

use common::fake_provider::Behaviour;
use common::*;
use secrets_proxy::app::{install_metrics, metrics_router};

#[derive(Clone, Default)]
struct LogBuffer(Arc<Mutex<Vec<u8>>>);

impl Write for LogBuffer {
    fn write(&mut self, buf: &[u8]) -> std::io::Result<usize> {
        self.0.lock().unwrap().extend_from_slice(buf);
        Ok(buf.len())
    }

    fn flush(&mut self) -> std::io::Result<()> {
        Ok(())
    }
}

fn assert_clean(what: &str, text: &str) {
    for secret in ["SECRETVALUE", SECRET_A, SECRET_B] {
        assert!(!text.contains(secret), "{what} leaks {secret}: {text}");
    }
}

#[tokio::test]
async fn no_key_in_response_log_or_metric() {
    let logs = LogBuffer::default();
    let writer = logs.clone();
    let subscriber = tracing_subscriber::fmt()
        .json()
        .with_writer(move || writer.clone())
        .finish();
    let _guard = tracing::subscriber::set_default(subscriber);

    let handle = install_metrics();
    let metrics_listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
    let metrics_addr = metrics_listener.local_addr().unwrap();
    tokio::spawn(async move {
        axum::serve(metrics_listener, metrics_router(handle))
            .await
            .unwrap()
    });

    for code in [500, 401] {
        let (base, rec) = spawn_with_fake(Behaviour::EchoKeyInError(code)).await;
        for r in &ROUTES {
            let res = request(&base, r).send().await.unwrap();
            assert_eq!(res.status().as_u16(), code, "{}", r.path);
            let headers = format!("{:?}", res.headers());
            assert_clean(&format!("{} {code} headers", r.path), &headers);
            assert_clean(
                &format!("{} {code} body", r.path),
                &res.text().await.unwrap(),
            );
        }
        let echoed = rec.requests().len();
        assert_eq!(echoed, ROUTES.len());
    }

    let log_text = String::from_utf8(logs.0.lock().unwrap().clone()).unwrap();
    assert!(log_text.contains("duration_ms"), "no call log: {log_text}");
    assert_clean("logs", &log_text);
    let metrics = reqwest::get(format!("http://{metrics_addr}/metrics"))
        .await
        .unwrap()
        .text()
        .await
        .unwrap();
    assert!(
        metrics.contains("secrets_proxy_requests_total"),
        "{metrics}"
    );
    assert_clean("metrics", &metrics);
}
