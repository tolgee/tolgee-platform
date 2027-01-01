mod common;

use std::time::{Duration, Instant};

use common::fake_provider::{self, Behaviour};
use common::*;
use reqwest::StatusCode;
use serde_json::json;

fn route(path: &str) -> &'static TestRoute {
    ROUTES.iter().find(|r| r.path == path).unwrap()
}

const OPENAI: &str = "/openai/v1/chat/completions";
const KEY_LIKE: [&str; 5] = [
    "authorization",
    "api-key",
    "x-api-key",
    "x-goog-api-key",
    "ocp-apim-subscription-key",
];

#[tokio::test]
async fn each_route_forwards_to_its_upstream_with_key() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({ "ok": true }))).await;
    for (i, r) in ROUTES.iter().enumerate() {
        let body = format!("{{\"n\":{i}}}");
        let google = r.path.starts_with("/google-translate");
        let mut req = request(&base, r).header("content-type", "application/json");
        if !google {
            req = req.body(body.clone());
        }
        let res = req.send().await.unwrap();
        assert_eq!(res.status(), StatusCode::OK, "{}", r.path);
        assert_eq!(res.text().await.unwrap(), r#"{"ok":true}"#, "{}", r.path);
        let got = rec.last();
        assert_eq!(
            got.method,
            if google { "GET" } else { "POST" },
            "{}",
            r.path
        );
        assert_eq!(got.path, r.upstream_path, "{}", r.path);
        assert_eq!(got.query.as_deref(), r.query, "{}", r.path);
        assert_eq!(
            got.body,
            if google {
                b"".as_slice()
            } else {
                body.as_bytes()
            },
            "{}",
            r.path
        );
        assert_eq!(got.headers["content-type"], "application/json");
        if let Some((name, value)) = r.key {
            assert_eq!(got.headers[name], value, "{}", r.path);
        }
    }
    let azure = rec.requests()[6].clone();
    assert_eq!(azure.headers["ocp-apim-subscription-region"], "westeurope");
    assert_eq!(rec.requests()[7].headers["x-amz-target"], AWS_TARGET);
}

#[tokio::test]
async fn drops_caller_secret_and_key_like_headers() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    for r in &ROUTES {
        let name_header = r.name.map(|(n, _)| n);
        let google = r.path.starts_with("/google");
        let mut req = request(&base, r).header("ocp-apim-subscription-key", "leak-ocp");
        if name_header != Some("api-key") {
            req = req.header("api-key", "leak-api-key");
        }
        if r.name.is_none() {
            req = req.header("authorization", "Bearer leak-authorization");
        }
        if !google {
            req = req.header("x-goog-api-key", "leak-goog");
        }
        assert_eq!(
            req.send().await.unwrap().status(),
            StatusCode::OK,
            "{}",
            r.path
        );
        let got = rec.last();
        for (name, value) in &got.headers {
            let value = value.to_str().unwrap();
            assert!(!value.contains("leak-"), "{}: {name} = {value}", r.path);
            assert!(!value.contains(SECRET_A), "{}: {name}", r.path);
            let signed = r.path == "/aws-translate"
                && name == "authorization"
                && value.starts_with("AWS4-HMAC-SHA256 ");
            if KEY_LIKE.contains(&name.as_str()) && !signed {
                assert_eq!(Some(name.as_str()), r.key.map(|(n, _)| n), "{}", r.path);
            }
        }
        assert!(!got.headers.contains_key("x-tolgee-proxy-secret"));
    }
}

#[tokio::test]
async fn status_429_with_retry_after_passes_through() {
    let (base, _) = spawn_with_fake(Behaviour::Status(
        429,
        format!("slow down {OPENAI_KEY}"),
        vec![
            ("retry-after", "7".into()),
            ("x-ratelimit-remaining-requests", "0".into()),
            ("set-cookie", "a=b".into()),
        ],
    ))
    .await;
    let res = request(&base, route(OPENAI)).send().await.unwrap();
    assert_eq!(res.status(), StatusCode::TOO_MANY_REQUESTS);
    assert_eq!(res.headers()["retry-after"], "7");
    assert_eq!(res.headers()["x-ratelimit-remaining-requests"], "0");
    assert!(!res.headers().contains_key("set-cookie"));
    assert_eq!(res.text().await.unwrap(), "slow down [REDACTED]");
}

#[tokio::test]
async fn status_500_body_redacted() {
    let (base, _) = spawn_with_fake(Behaviour::Status(
        500,
        format!("boom {DEEPL_KEY} {SECRET_B} {OPENAI_LOW_KEY}"),
        vec![],
    ))
    .await;
    let res = request(&base, route("/deepl/v2/translate"))
        .send()
        .await
        .unwrap();
    assert_eq!(res.status(), StatusCode::INTERNAL_SERVER_ERROR);
    assert_eq!(
        res.text().await.unwrap(),
        "boom [REDACTED] [REDACTED] [REDACTED]"
    );
}

#[tokio::test]
async fn status_401_body_replaced() {
    let handle = secrets_proxy::app::install_metrics();
    let (base, _) = spawn_with_fake(Behaviour::Status(
        401,
        "bad key".into(),
        vec![("content-encoding", "gzip".into())],
    ))
    .await;
    let res = request(&base, route(OPENAI)).send().await.unwrap();
    assert_eq!(res.status(), StatusCode::UNAUTHORIZED);
    assert!(!res.headers().contains_key("content-encoding"));
    assert_eq!(
        res.text().await.unwrap(),
        r#"{"error":"secrets-proxy: upstream rejected the key"}"#
    );
    let metrics = handle.render();
    assert!(
        metrics.contains(
            r#"secrets_proxy_upstream_key_rejected_total{route="openai",key_name="openai-high-1"} 1"#
        ),
        "{metrics}"
    );
}

#[tokio::test]
async fn encoded_error_body_replaced() {
    let (base, _) = spawn_with_fake(Behaviour::Status(
        500,
        "compressed".into(),
        vec![("content-encoding", "gzip".into())],
    ))
    .await;
    let res = request(&base, route(OPENAI)).send().await.unwrap();
    assert_eq!(res.status(), StatusCode::INTERNAL_SERVER_ERROR);
    assert!(!res.headers().contains_key("content-encoding"));
    assert_eq!(
        res.text().await.unwrap(),
        r#"{"error":"secrets-proxy: upstream error body not readable"}"#
    );
}

#[tokio::test]
async fn redirect_not_followed() {
    let (base, rec) = spawn_with_fake(Behaviour::Redirect("http://127.0.0.1:1/elsewhere")).await;
    let res = request(&base, route(OPENAI)).send().await.unwrap();
    assert_eq!(res.status(), StatusCode::FOUND);
    assert!(!res.headers().contains_key("location"));
    assert_eq!(rec.requests().len(), 1);
}

#[tokio::test]
async fn error_body_over_1mb_replaced() {
    let (base, _) =
        spawn_with_fake(Behaviour::Status(500, "x".repeat(1024 * 1024 + 1), vec![])).await;
    let res = request(&base, route(OPENAI)).send().await.unwrap();
    assert_eq!(res.status(), StatusCode::INTERNAL_SERVER_ERROR);
    assert_eq!(
        res.text().await.unwrap(),
        r#"{"error":"secrets-proxy: upstream error body too large"}"#
    );
}

#[tokio::test]
async fn success_body_streams_through() {
    let body = "y".repeat(3 * 1024 * 1024);
    let (base, _) = spawn_with_fake(Behaviour::Status(
        200,
        body.clone(),
        vec![("x-request-id", "req-1".into())],
    ))
    .await;
    let res = request(&base, route(OPENAI)).send().await.unwrap();
    assert_eq!(res.status(), StatusCode::OK);
    assert_eq!(res.headers()["x-request-id"], "req-1");
    assert_eq!(res.text().await.unwrap(), body);
}

#[tokio::test]
async fn deepl_fx_key_goes_to_free_host() {
    let (fake, rec) = fake_provider::spawn(Behaviour::Ok(json!({}))).await;
    for (key, pro, free) in [
        (
            "k:fx",
            "http://127.0.0.1:1".to_string(),
            format!("http://{fake}"),
        ),
        (
            "k",
            format!("http://{fake}"),
            "http://127.0.0.1:1".to_string(),
        ),
    ] {
        let addr = spawn_proxy(&format!(
            "caller_secrets = [\"{SECRET_A}\"]\n[deepl]\nkey = \"{key}\"\n[upstreams]\ndeepl_pro = \"{pro}\"\ndeepl_free = \"{free}\"\n"
        ))
        .await;
        let res = request(&format!("http://{addr}"), route("/deepl/v2/translate"))
            .send()
            .await
            .unwrap();
        assert_eq!(res.status(), StatusCode::OK, "{key}");
        assert_eq!(
            rec.last().headers["authorization"],
            format!("DeepL-Auth-Key {key}")
        );
    }
}

#[tokio::test]
async fn unreachable_upstream_is_502() {
    let addr = spawn_proxy(&format!(
        "caller_secrets = [\"{SECRET_A}\"]\n[deepl]\nkey = \"k\"\n[upstreams]\ndeepl_pro = \"http://127.0.0.1:1\"\n"
    ))
    .await;
    let res = request(&format!("http://{addr}"), route("/deepl/v2/translate"))
        .send()
        .await
        .unwrap();
    assert_eq!(res.status(), StatusCode::BAD_GATEWAY);
    assert_eq!(
        res.text().await.unwrap(),
        r#"{"error":"secrets-proxy: upstream unreachable"}"#
    );
}

#[tokio::test]
async fn caller_disconnect_cancels_upstream() {
    let (base, rec) = spawn_with_fake(Behaviour::Delay(Duration::from_secs(5))).await;
    let start = Instant::now();
    let call = request(&base, route(OPENAI)).send();
    assert!(
        tokio::time::timeout(Duration::from_millis(100), call)
            .await
            .is_err()
    );
    while !rec.cancelled() && start.elapsed() < Duration::from_secs(3) {
        tokio::time::sleep(Duration::from_millis(20)).await;
    }
    assert_eq!(rec.requests().len(), 1);
    assert!(rec.cancelled(), "upstream call was not cancelled");
}

#[tokio::test]
async fn body_over_50mb_is_413() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    let addr = base.trim_start_matches("http://").to_string();
    // the proxy answers 413 from content-length without reading the body and closes the
    // connection; a client still writing 50 MB then gets a reset, so send only a short body
    let response = tokio::task::spawn_blocking(move || {
        use std::io::{Read, Write};
        let mut stream = std::net::TcpStream::connect(addr).unwrap();
        write!(
            stream,
            "POST {OPENAI} HTTP/1.1\r\nhost: proxy\r\nx-tolgee-proxy-secret: {SECRET_A}\r\n\
             authorization: Bearer openai-high-1\r\ncontent-length: {}\r\n\r\naaaa",
            50 * 1024 * 1024 + 1
        )
        .unwrap();
        let mut response = vec![0; 64];
        let n = stream.read(&mut response).unwrap();
        String::from_utf8_lossy(&response[..n]).into_owned()
    })
    .await
    .unwrap();
    assert!(response.starts_with("HTTP/1.1 413 "), "{response}");
    assert!(rec.requests().is_empty());
}

#[tokio::test]
async fn path_trick_is_400_and_missing_section_is_404() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    let res = reqwest::Client::new()
        .post(format!("{base}/openai//v1/chat/completions"))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .send()
        .await
        .unwrap();
    assert_eq!(res.status(), StatusCode::BAD_REQUEST);
    assert_eq!(
        res.text().await.unwrap(),
        r#"{"error":"secrets-proxy: bad request"}"#
    );

    let addr = spawn_proxy(&format!("caller_secrets = [\"{SECRET_A}\"]\n")).await;
    for r in &ROUTES {
        let res = request(&format!("http://{addr}"), r).send().await.unwrap();
        assert_eq!(res.status(), StatusCode::NOT_FOUND, "{}", r.path);
        assert_eq!(
            res.text().await.unwrap(),
            r#"{"error":"secrets-proxy: not found"}"#
        );
    }
    assert!(rec.requests().is_empty());
}

#[tokio::test]
async fn content_length_forwarded_and_accept_encoding_dropped() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    let body = "z".repeat(12345);
    for r in ROUTES
        .iter()
        .filter(|r| !r.path.starts_with("/google-translate"))
    {
        let res = request(&base, r)
            .header("accept-encoding", "gzip")
            .body(body.clone())
            .send()
            .await
            .unwrap();
        assert_eq!(res.status(), StatusCode::OK, "{}", r.path);
        let got = rec.last();
        assert_eq!(got.headers["content-length"], "12345", "{}", r.path);
        assert!(!got.headers.contains_key("transfer-encoding"), "{}", r.path);
        assert!(!got.headers.contains_key("accept-encoding"), "{}", r.path);
        assert_eq!(got.body.len(), 12345);
    }
}

#[tokio::test]
async fn google_translate_get_reaches_upstream_with_query_and_key_only() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    let r = route("/google-translate/language/translate/v2");
    let res = request(&base, r).send().await.unwrap();
    assert_eq!(res.status(), StatusCode::OK);
    let got = rec.last();
    assert_eq!(got.method, "GET");
    assert_eq!(got.query.as_deref(), r.query);
    assert_eq!(got.headers["x-goog-api-key"], GOOGLE_TRANSLATE_KEY);
    assert!(!got.headers.contains_key("x-tolgee-proxy-secret"));
    let post = reqwest::Client::new()
        .post(format!("{base}{}", r.path))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .send()
        .await
        .unwrap();
    assert_eq!(post.status(), StatusCode::NOT_FOUND);
}

#[tokio::test]
async fn replays_the_requests_the_platform_sdks_send() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    let client = reqwest::Client::new();
    let aws = client
        .post(format!("{base}/aws-translate/"))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .header("x-amz-target", AWS_TARGET)
        .header("content-type", "application/x-amz-json-1.1")
        .body(
            r#"{"Text":"Hello","SourceLanguageCode":"en","TargetLanguageCode":"de","Settings":{}}"#,
        )
        .send()
        .await
        .unwrap();
    assert_eq!(aws.status(), StatusCode::OK);
    let got = rec.last();
    assert_eq!((got.method.as_str(), got.path.as_str()), ("POST", "/"));
    assert_eq!(got.headers["x-amz-target"], AWS_TARGET);

    let google = client
        .get(format!(
            "{base}/google-translate/language/translate/v2?format=text&q=Hello&source=en&target=de"
        ))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .header("accept-encoding", "gzip")
        .header("user-agent", "gcloud-java/2.63.0")
        .send()
        .await
        .unwrap();
    assert_eq!(google.status(), StatusCode::OK);
    let got = rec.last();
    assert_eq!(got.method, "GET");
    assert_eq!(
        got.query.as_deref(),
        Some("format=text&q=Hello&source=en&target=de")
    );

    let long = client
        .post(format!("{base}/google-translate/language/translate/v2"))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .header("x-http-method-override", "GET")
        .header("content-type", "application/x-www-form-urlencoded")
        .header("content-encoding", "gzip")
        .header("accept-encoding", "gzip")
        .header("user-agent", "gcloud-java/2.63.0")
        .body(reqwest::Body::wrap_stream(futures_util::stream::iter([
            Ok::<_, std::io::Error>(GZIP_FORM.to_vec()),
        ])))
        .send()
        .await
        .unwrap();
    assert_eq!(long.status(), StatusCode::OK);
    let got = rec.last();
    assert_eq!((got.method.as_str(), got.query.as_deref()), ("POST", None));
    assert_eq!(got.headers["x-http-method-override"], "GET");
    assert_eq!(got.body.as_ref(), GZIP_FORM);
}

#[tokio::test]
async fn google_translate_refuses_repeated_method_override() {
    let (base, _rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    let res = reqwest::Client::new()
        .post(format!("{base}/google-translate/language/translate/v2"))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .header("x-http-method-override", "GET")
        .header("x-http-method-override", "DELETE")
        .send()
        .await
        .unwrap();
    assert_eq!(res.status(), StatusCode::NOT_FOUND);
}

const GZIP_FORM: &[u8] = &[
    0x1f, 0x8b, 0x08, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0xff, 0xc3, 0x28, 0x80,
];

#[tokio::test]
async fn google_translate_override_post_streams_the_body_upstream_unchanged() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    let body: Vec<u8> = GZIP_FORM.iter().copied().cycle().take(100_000).collect();
    let chunks: Vec<Result<Vec<u8>, std::io::Error>> =
        body.chunks(7_000).map(|c| Ok(c.to_vec())).collect();
    let res = reqwest::Client::new()
        .post(format!("{base}/google-translate/language/translate/v2"))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .header("x-goog-api-key", "should-be-dropped")
        .header("x-http-method-override", "get")
        .header("content-type", "application/x-www-form-urlencoded")
        .header("content-encoding", "gzip")
        .body(reqwest::Body::wrap_stream(futures_util::stream::iter(
            chunks,
        )))
        .send()
        .await
        .unwrap();
    assert_eq!(res.status(), StatusCode::OK);
    let got = rec.last();
    assert_eq!(got.method, "POST");
    assert_eq!(got.path, "/language/translate/v2");
    assert_eq!(got.query, None);
    assert_eq!(got.headers["x-http-method-override"], "get");
    assert_eq!(got.headers["content-encoding"], "gzip");
    assert_eq!(
        got.headers["content-type"],
        "application/x-www-form-urlencoded"
    );
    assert_eq!(got.headers["x-goog-api-key"], GOOGLE_TRANSLATE_KEY);
    assert!(!got.headers.contains_key("x-tolgee-proxy-secret"));
    assert_eq!(got.body.as_ref(), body.as_slice());
}

#[tokio::test]
async fn replays_the_llm_requests_the_platform_sends() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(json!({}))).await;
    let client = reqwest::Client::new();
    let json_body = r#"{"messages":[]}"#;

    let openai = client
        .post(format!("{base}/openai/v1/chat/completions"))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .header("content-type", "application/json")
        .header("authorization", "Bearer openai-high-1")
        .header("api-key", "openai-high-1")
        .body(json_body)
        .send()
        .await
        .unwrap();
    assert_eq!(openai.status(), StatusCode::OK);
    let got = rec.last();
    assert_eq!(got.path, "/v1/chat/completions");
    assert_eq!(
        got.headers["authorization"],
        "Bearer sk-openai-high-SECRETVALUE"
    );
    assert!(!got.headers.contains_key("api-key"));

    let azure = client
        .post(format!(
            "{base}/azure-openai/openai/deployments/gpt-4o/chat/completions?api-version=2025-01-01-preview"
        ))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .header("content-type", "application/json")
        .header("authorization", "Bearer azure-openai-1")
        .header("api-key", "azure-openai-1")
        .body(json_body)
        .send()
        .await
        .unwrap();
    assert_eq!(azure.status(), StatusCode::OK);
    let got = rec.last();
    assert_eq!(got.path, "/openai/deployments/gpt-4o/chat/completions");
    assert_eq!(got.query.as_deref(), Some("api-version=2025-01-01-preview"));
    assert_eq!(got.headers["api-key"], AZURE_OPENAI_KEY);
    assert!(!got.headers.contains_key("authorization"));

    let anthropic = client
        .post(format!("{base}/anthropic/v1/messages"))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .header("content-type", "application/json")
        .header("anthropic-version", "2023-06-01")
        .header("anthropic-beta", "mcp-client-2025-04-04")
        .header("x-api-key", "anthropic-high-1")
        .body(json_body)
        .send()
        .await
        .unwrap();
    assert_eq!(anthropic.status(), StatusCode::OK);
    let got = rec.last();
    assert_eq!(got.path, "/v1/messages");
    assert_eq!(got.headers["x-api-key"], ANTHROPIC_KEY);
    assert_eq!(got.headers["anthropic-version"], "2023-06-01");
    assert!(!got.headers.contains_key("anthropic-beta"));

    let google = client
        .post(format!(
            "{base}/google-ai/v1beta/models/gemini-2.0-flash:generateContent"
        ))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .header("content-type", "application/json")
        .header("x-goog-api-key", "google-ai-1")
        .body(json_body)
        .send()
        .await
        .unwrap();
    assert_eq!(google.status(), StatusCode::OK);
    let got = rec.last();
    assert_eq!(got.path, "/v1beta/models/gemini-2.0-flash:generateContent");
    assert_eq!(got.query, None);
    assert_eq!(got.headers["x-goog-api-key"], GOOGLE_AI_KEY);
}
