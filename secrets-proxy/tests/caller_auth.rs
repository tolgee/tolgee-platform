mod common;

use common::{SECRET_A, SECRET_B, spawn_proxy};
use reqwest::StatusCode;

const ROUTES: [&str; 9] = [
    "/openai/v1/chat/completions",
    "/anthropic/v1/messages",
    "/google-ai/v1beta/models/gemini-2.0-flash:generateContent",
    "/azure-openai/openai/deployments/gpt-4o/chat/completions",
    "/deepl/v2/translate",
    "/google-translate/language/translate/v2",
    "/azure-translate/translate",
    "/aws-translate",
    "/auth-check",
];

async fn proxy() -> String {
    let addr = spawn_proxy(&format!(
        "caller_secrets = [\"{SECRET_A}\", \"{SECRET_B}\"]\n"
    ))
    .await;
    format!("http://{addr}")
}

async fn post(url: &str, secret: Option<&str>) -> reqwest::Response {
    let mut req = reqwest::Client::new().post(url);
    if let Some(secret) = secret {
        req = req.header("X-Tolgee-Proxy-Secret", secret);
    }
    req.send().await.unwrap()
}

#[tokio::test]
async fn each_listed_secret_is_accepted() {
    let base = proxy().await;
    for secret in [SECRET_A, SECRET_B] {
        let res = post(&format!("{base}/openai/v1/chat/completions"), Some(secret)).await;
        assert_ne!(res.status(), StatusCode::UNAUTHORIZED);
    }
}

#[tokio::test]
async fn refuses_wrong_empty_truncated_missing_secret() {
    let base = proxy().await;
    let wrong = "c".repeat(32);
    let truncated = &SECRET_A[..SECRET_A.len() - 1];
    for route in ROUTES {
        for secret in [Some(wrong.as_str()), Some(""), Some(truncated), None] {
            let res = post(&format!("{base}{route}"), secret).await;
            assert_eq!(res.status(), StatusCode::UNAUTHORIZED, "{route} {secret:?}");
            assert_eq!(
                res.text().await.unwrap(),
                r#"{"error":"secrets-proxy: unauthorized"}"#
            );
        }
    }
}

#[tokio::test]
async fn refused_caller_is_counted() {
    let handle = secrets_proxy::app::install_metrics();
    let base = proxy().await;
    post(&format!("{base}/aws-translate"), None).await;
    assert!(
        handle
            .render()
            .contains("secrets_proxy_refused_callers_total")
    );
}

#[tokio::test]
async fn healthz_needs_no_secret() {
    let base = proxy().await;
    for path in ["/healthz", "/readyz"] {
        let res = reqwest::get(format!("{base}{path}")).await.unwrap();
        assert_eq!(res.status(), StatusCode::OK);
        assert_eq!(res.text().await.unwrap(), "ok");
    }
}
