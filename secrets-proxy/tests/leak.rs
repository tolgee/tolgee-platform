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
    for secret in [
        "SECRETVALUE",
        SECRET_A,
        SECRET_B,
        AWS_ACCESS_KEY_ID,
        AWS_SECRET_ACCESS_KEY,
    ] {
        assert!(!text.contains(secret), "{what} leaks {secret}: {text}");
    }
}

fn capture_logs() -> (LogBuffer, tracing::subscriber::DefaultGuard) {
    let logs = LogBuffer::default();
    let writer = logs.clone();
    let subscriber = tracing_subscriber::fmt()
        .json()
        .with_writer(move || writer.clone())
        .finish();
    (logs, tracing::subscriber::set_default(subscriber))
}

#[tokio::test]
async fn key_sent_as_name_is_not_logged() {
    let (logs, _guard) = capture_logs();
    let lowercase_key = "deepl-name-shaped-key";
    let (fake, rec) = common::fake_provider::spawn(Behaviour::Ok(serde_json::json!({}))).await;
    let config = full_config(fake).replace(DEEPL_KEY, lowercase_key);
    let base = format!("http://{}", spawn_proxy(&config).await);
    for name in [DEEPL_KEY, lowercase_key] {
        let res = reqwest::Client::new()
            .post(format!("{base}/openai/v1/chat/completions"))
            .header("x-tolgee-proxy-secret", SECRET_A)
            .header("authorization", format!("Bearer {name}"))
            .send()
            .await
            .unwrap();
        assert_eq!(res.status().as_u16(), 401);
    }
    assert!(rec.requests().is_empty());
    let log_text = String::from_utf8(logs.0.lock().unwrap().clone()).unwrap();
    assert!(log_text.contains("unknown key name"), "{log_text}");
    assert_clean("logs", &log_text);
    assert!(!log_text.contains(lowercase_key), "{log_text}");
}

#[tokio::test]
async fn no_key_in_response_log_or_metric() {
    let (logs, _guard) = capture_logs();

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
        let aws = ROUTES
            .iter()
            .position(|r| r.path == "/aws-translate")
            .unwrap();
        let aws_auth = rec.requests()[aws].headers["authorization"]
            .to_str()
            .unwrap()
            .to_string();
        assert!(
            aws_auth.contains(AWS_ACCESS_KEY_ID),
            "fake got no signed key id"
        );

        let checks = serde_json::json!({ "checks": [
            { "route": "openai", "keyName": "openai-high-1", "model": "gpt-4.1" },
            { "route": "anthropic", "keyName": "anthropic-high-1", "model": "claude" },
            { "route": "google-ai", "keyName": "google-ai-1", "model": "gemini" },
            { "route": "azure-openai", "keyName": "azure-openai-1", "model": "gpt-4o" },
            { "route": "deepl" },
            { "route": "google-translate" },
            { "route": "azure-translate" },
            { "route": "aws-translate" },
        ]});
        let res = reqwest::Client::new()
            .post(format!("{base}/auth-check"))
            .header("x-tolgee-proxy-secret", SECRET_A)
            .header("content-type", "application/json")
            .body(checks.to_string())
            .send()
            .await
            .unwrap();
        assert_eq!(res.status().as_u16(), 200);
        assert_clean(
            &format!("auth-check {code} headers"),
            &format!("{:?}", res.headers()),
        );
        let body = res.text().await.unwrap();
        assert_clean(&format!("auth-check {code} body"), &body);
        assert_eq!(body.matches("\"result\"").count(), 8, "{body}");
        assert_eq!(rec.requests().len(), 2 * ROUTES.len());
    }

    let log_text = String::from_utf8(logs.0.lock().unwrap().clone()).unwrap();
    assert!(log_text.contains("duration_ms"), "no call log: {log_text}");
    assert!(
        log_text.contains("auth check probe"),
        "no probe log: {log_text}"
    );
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

#[tokio::test]
async fn streamed_success_logs_its_size() {
    let (logs, _guard) = capture_logs();
    let (base, _rec) = spawn_with_fake(Behaviour::Ok(serde_json::json!({ "a": 1 }))).await;
    let body = reqwest::Client::new()
        .post(format!("{base}/openai/v1/chat/completions"))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .header("authorization", "Bearer openai-low-1")
        .send()
        .await
        .unwrap()
        .bytes()
        .await
        .unwrap();
    let expected = format!("\"response_bytes\":{}", body.len());
    for _ in 0..50 {
        if String::from_utf8_lossy(&logs.0.lock().unwrap()).contains(&expected) {
            return;
        }
        tokio::time::sleep(std::time::Duration::from_millis(20)).await;
    }
    panic!(
        "{expected} not logged: {}",
        String::from_utf8_lossy(&logs.0.lock().unwrap())
    );
}
