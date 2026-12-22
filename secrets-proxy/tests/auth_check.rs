mod common;

use std::time::Duration;

use common::fake_provider::{self, Behaviour};
use common::*;
use secrets_proxy::app::AppState;
use secrets_proxy::config::Config;
use serde_json::{Value, json};

async fn check(base: &str, checks: Value) -> Value {
    let res = reqwest::Client::new()
        .post(format!("{base}/auth-check"))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .header("content-type", "application/json")
        .body(json!({ "checks": checks }).to_string())
        .send()
        .await
        .unwrap();
    assert_eq!(res.status().as_u16(), 200);
    serde_json::from_str(&res.text().await.unwrap()).unwrap()
}

fn results(response: &Value) -> Vec<&str> {
    response["results"]
        .as_array()
        .unwrap()
        .iter()
        .map(|r| r["result"].as_str().unwrap())
        .collect()
}

async fn proxy_with_ttl(ttl: Duration) -> (String, fake_provider::Recorder) {
    let (fake, rec) = fake_provider::spawn(Behaviour::Ok(json!({}))).await;
    let mut state = AppState::new(Config::from_toml(&full_config(fake)).unwrap());
    state.auth_check_ttl = ttl;
    (format!("http://{}", serve(state).await), rec)
}

#[tokio::test]
async fn reports_unknown_route_and_unknown_key() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    let res = check(
        &base,
        json!([
            { "route": "nope" },
            { "route": "openai", "model": "gpt-4.1" },
            { "route": "openai", "keyName": "missing-1", "model": "gpt-4.1" },
            { "route": "anthropic", "keyName": "openai-high-1", "model": "claude" },
            { "route": "openai", "keyName": "openai-high-1" },
            { "route": "openai", "keyName": "openai-high-1", "model": "../files" },
            { "route": "openai", "keyName": "openai-high-1", "model": "a..b" },
            { "route": "openai", "keyName": "openai-high-1", "model": "a/b" },
            { "route": "openai", "keyName": "openai-high-1", "model": "a?b" },
        ]),
    )
    .await;
    assert_eq!(
        results(&res),
        [
            "unknown_route",
            "unknown_key",
            "unknown_key",
            "unknown_key",
            "error",
            "error",
            "error",
            "error",
            "error"
        ]
    );
    assert!(rec.requests().is_empty());
}

#[tokio::test]
async fn ok_rejected_rate_limited_model_missing() {
    let openai = json!({ "route": "openai", "keyName": "openai-high-1", "model": "gpt-4.1" });
    let google = json!({ "route": "google-ai", "keyName": "google-ai-1", "model": "gemini" });
    let deepl = json!({ "route": "deepl" });
    let translate = json!({ "route": "google-translate" });
    let fine_tuned =
        json!({ "route": "openai", "keyName": "openai-high-1", "model": "ft:gpt-4o:org::abc" });
    let cases = [
        (200, "", &openai, "ok"),
        (401, "", &openai, "rejected"),
        (403, "", &openai, "rejected"),
        (404, "", &openai, "model_missing"),
        (429, "", &openai, "rate_limited"),
        (500, "", &openai, "error"),
        (400, r#"{"reason":"API_KEY_INVALID"}"#, &google, "rejected"),
        (400, r#"{"reason":"OTHER"}"#, &google, "error"),
        (404, "", &deepl, "error"),
        (
            400,
            r#"{"reason":"API_KEY_INVALID"}"#,
            &translate,
            "rejected",
        ),
        (200, "", &fine_tuned, "ok"),
    ];
    for (code, body, request, expected) in cases {
        let (base, _) = spawn_with_fake(Behaviour::Status(code, body.into(), vec![])).await;
        let res = check(&base, json!([request])).await;
        assert_eq!(results(&res), [expected], "{code} {request}");
    }
}

#[tokio::test]
async fn azure_openai_404_is_error_not_model_missing() {
    let (base, _) = spawn_with_fake(Behaviour::Status(404, "".into(), vec![])).await;
    let azure = json!({ "route": "azure-openai", "keyName": "azure-openai-1", "model": "gpt-4o" });
    assert_eq!(results(&check(&base, json!([azure])).await), ["error"]);
}

#[tokio::test]
async fn each_mt_route_probes_its_endpoint() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    let probes = [
        (
            json!({ "route": "openai", "keyName": "openai-high-1", "model": "gpt-4.1" }),
            "GET",
            "/v1/models/gpt-4.1",
            None,
            ("authorization", format!("Bearer {OPENAI_KEY}")),
        ),
        (
            json!({ "route": "anthropic", "keyName": "anthropic-high-1", "model": "claude-x" }),
            "GET",
            "/v1/models/claude-x",
            None,
            ("x-api-key", ANTHROPIC_KEY.into()),
        ),
        (
            json!({ "route": "google-ai", "keyName": "google-ai-1", "model": "gemini-2.5-pro" }),
            "GET",
            "/v1beta/models/gemini-2.5-pro",
            None,
            ("x-goog-api-key", GOOGLE_AI_KEY.into()),
        ),
        (
            json!({ "route": "azure-openai", "keyName": "azure-openai-1", "model": "gpt-4o" }),
            "GET",
            "/openai/models",
            Some("api-version=2024-10-21"),
            ("api-key", AZURE_OPENAI_KEY.into()),
        ),
        (
            json!({ "route": "deepl" }),
            "GET",
            "/v2/usage",
            None,
            ("authorization", format!("DeepL-Auth-Key {DEEPL_KEY}")),
        ),
        (
            json!({ "route": "google-translate" }),
            "GET",
            "/language/translate/v2/languages",
            None,
            ("x-goog-api-key", GOOGLE_TRANSLATE_KEY.into()),
        ),
        (
            json!({ "route": "azure-translate" }),
            "POST",
            "/detect",
            Some("api-version=3.0"),
            ("ocp-apim-subscription-key", AZURE_TRANSLATE_KEY.into()),
        ),
        (
            json!({ "route": "aws-translate" }),
            "POST",
            "/",
            None,
            (
                "x-amz-target",
                "AWSShineFrontendService_20170701.ListLanguages".into(),
            ),
        ),
    ];
    for (request, method, path, query, (header, value)) in probes {
        let res = check(&base, json!([request])).await;
        assert_eq!(results(&res), ["ok"], "{request}");
        let got = rec.last();
        assert_eq!(got.method, method, "{request}");
        assert_eq!(got.path, path, "{request}");
        assert_eq!(got.query.as_deref(), query, "{request}");
        assert_eq!(got.headers[header], value.as_str(), "{request}");
    }
    let requests = rec.requests();
    assert!(requests[1].headers.contains_key("anthropic-version"));
    assert_eq!(requests[6].body, r#"[{"Text":"a"}]"#.as_bytes());
    assert_eq!(
        requests[6].headers["ocp-apim-subscription-region"],
        "westeurope"
    );
    assert_eq!(requests[7].body, "{}".as_bytes());
    assert_eq!(
        requests[7].headers["content-type"],
        "application/x-amz-json-1.1"
    );
    let aws_auth = requests[7].headers["authorization"].to_str().unwrap();
    assert!(aws_auth.starts_with("AWS4-HMAC-SHA256 "), "{aws_auth}");
    assert!(aws_auth.contains(AWS_ACCESS_KEY_ID), "{aws_auth}");
}

#[tokio::test]
async fn repeat_within_ttl_hits_provider_once() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    for _ in 0..2 {
        assert_eq!(
            results(&check(&base, json!([{ "route": "deepl" }])).await),
            ["ok"]
        );
    }
    assert_eq!(rec.requests().len(), 1);
    let azure =
        |model| json!({ "route": "azure-openai", "keyName": "azure-openai-1", "model": model });
    let res = check(&base, json!([azure("gpt-4o"), azure("gpt-4.1")])).await;
    assert_eq!(results(&res), ["ok", "ok"]);
    assert_eq!(rec.requests().len(), 2);
}

#[tokio::test]
async fn expired_entry_is_probed_again() {
    let (base, rec) = proxy_with_ttl(Duration::from_millis(50)).await;
    check(&base, json!([{ "route": "deepl" }])).await;
    tokio::time::sleep(Duration::from_millis(100)).await;
    check(&base, json!([{ "route": "deepl" }])).await;
    assert_eq!(rec.requests().len(), 2);
}

#[tokio::test]
async fn refused_without_secret() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    let res = reqwest::Client::new()
        .post(format!("{base}/auth-check"))
        .header("content-type", "application/json")
        .body(json!({ "checks": [{ "route": "deepl" }] }).to_string())
        .send()
        .await
        .unwrap();
    assert_eq!(res.status().as_u16(), 401);
    assert!(rec.requests().is_empty());
}

#[tokio::test]
async fn results_keep_request_order() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    let checks = json!([
        { "route": "deepl" },
        { "route": "openai", "keyName": "openai-high-1", "model": "gpt-4.1" },
        { "route": "nope" },
        { "route": "deepl" },
        { "route": "openai", "keyName": "openai-low-1", "model": "gpt-4.1" },
    ]);
    let res = check(&base, checks.clone()).await;
    assert_eq!(res["results"].as_array().unwrap().len(), 5);
    for (got, sent) in res["results"]
        .as_array()
        .unwrap()
        .iter()
        .zip(checks.as_array().unwrap())
    {
        let mut expected = sent.clone();
        expected["result"] = got["result"].clone();
        assert_eq!(got, &expected);
    }
    assert_eq!(results(&res), ["ok", "ok", "unknown_route", "ok", "ok"]);
    assert_eq!(rec.requests().len(), 3);
}

#[tokio::test]
async fn transient_failures_are_not_cached() {
    let (fake, rec) = fake_provider::spawn_sequence(vec![
        Behaviour::Status(500, String::new(), vec![]),
        Behaviour::Status(429, String::new(), vec![]),
        Behaviour::Ok(json!({})),
    ])
    .await;
    let base = format!("http://{}", spawn_proxy(&full_config(fake)).await);
    for expected in ["error", "rate_limited", "ok", "ok"] {
        assert_eq!(
            results(&check(&base, json!([{ "route": "deepl" }])).await),
            [expected]
        );
    }
    assert_eq!(rec.requests().len(), 3);
}

#[tokio::test]
async fn more_than_200_checks_is_400() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    let checks: Vec<Value> = (0..201).map(|_| json!({ "route": "deepl" })).collect();
    let res = reqwest::Client::new()
        .post(format!("{base}/auth-check"))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .header("content-type", "application/json")
        .body(json!({ "checks": checks }).to_string())
        .send()
        .await
        .unwrap();
    assert_eq!(res.status().as_u16(), 400);
    assert_eq!(
        res.text().await.unwrap(),
        r#"{"error":"secrets-proxy: bad request"}"#
    );
    assert!(rec.requests().is_empty());
    assert_eq!(
        results(&check(&base, json!(checks[..200])).await).len(),
        200
    );
}
