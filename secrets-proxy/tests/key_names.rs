mod common;

use common::fake_provider::Behaviour;
use common::*;
use reqwest::StatusCode;
use serde_json::json;

const OPENAI: &str = "/openai/v1/chat/completions";

async fn call(base: &str, auth: Option<&str>) -> reqwest::Response {
    let mut req = reqwest::Client::new()
        .post(format!("{base}{OPENAI}"))
        .header("x-tolgee-proxy-secret", SECRET_A);
    if let Some(auth) = auth {
        req = req.header("authorization", auth);
    }
    req.send().await.unwrap()
}

async fn assert_refused(res: reqwest::Response) {
    assert_eq!(res.status(), StatusCode::UNAUTHORIZED);
    assert_eq!(
        res.text().await.unwrap(),
        r#"{"error":"secrets-proxy: unknown key name"}"#
    );
}

#[tokio::test]
async fn each_name_gets_its_own_key() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    for (name, key) in [
        ("openai-high-1", OPENAI_KEY),
        ("openai-low-1", OPENAI_LOW_KEY),
    ] {
        let res = call(&base, Some(&format!("Bearer {name}"))).await;
        assert_eq!(res.status(), StatusCode::OK);
        assert_eq!(rec.last().headers["authorization"], format!("Bearer {key}"));
    }
}

#[tokio::test]
async fn calls_are_counted_per_key_name() {
    let handle = secrets_proxy::app::install_metrics();
    let (base, _rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    call(&base, Some("Bearer openai-low-1"))
        .await
        .bytes()
        .await
        .unwrap();
    let metrics = handle.render();
    assert!(
        metrics.contains(
            r#"secrets_proxy_requests_total{route="openai",key_name="openai-low-1",status="200"}"#
        ),
        "{metrics}"
    );
}

#[tokio::test]
async fn unknown_name_is_401_and_not_forwarded() {
    let handle = secrets_proxy::app::install_metrics();
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    assert_refused(call(&base, Some("Bearer openai-nope-1")).await).await;
    assert!(rec.requests().is_empty());
    let metrics = handle.render();
    assert!(
        metrics.contains(r#"secrets_proxy_unknown_key_name_total{route="openai"}"#),
        "{metrics}"
    );
    assert!(
        !metrics.contains("secrets_proxy_upstream_key_rejected_total"),
        "{metrics}"
    );
}

#[tokio::test]
async fn other_providers_name_is_refused() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    assert_refused(call(&base, Some("Bearer anthropic-high-1")).await).await;
    assert!(rec.requests().is_empty());
}

#[tokio::test]
async fn missing_name_header_is_401() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    assert_refused(call(&base, None).await).await;
    assert_refused(call(&base, Some("openai-high-1")).await).await;
    assert!(rec.requests().is_empty());
}
