mod common;

use std::time::{Duration, UNIX_EPOCH};

use common::fake_provider::Behaviour;
use common::*;
use hmac::{Hmac, Mac};
use reqwest::StatusCode;
use secrets_proxy::config::Config;
use sha2::{Digest, Sha256};

fn hex(bytes: impl AsRef<[u8]>) -> String {
    bytes.as_ref().iter().map(|b| format!("{b:02x}")).collect()
}

fn hmac(key: &[u8], data: &str) -> Vec<u8> {
    let mut mac = Hmac::<Sha256>::new_from_slice(key).unwrap();
    mac.update(data.as_bytes());
    mac.finalize().into_bytes().to_vec()
}

#[tokio::test]
async fn signature_covers_host_taken_from_the_url() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(serde_json::json!({}))).await;
    let res = request(&base, &ROUTES[7])
        .header("authorization", "AWS4-HMAC-SHA256 Credential=caller/x")
        .header("content-type", "application/x-amz-json-1.1")
        .body("{}")
        .send()
        .await
        .unwrap();
    assert_eq!(res.status(), StatusCode::OK);
    let got = rec.last();
    let auth = got.headers["authorization"].to_str().unwrap();
    assert!(
        auth.starts_with(&format!("AWS4-HMAC-SHA256 Credential={AWS_ACCESS_KEY_ID}/")),
        "{auth}"
    );
    assert!(
        auth.contains("/eu-central-1/translate/aws4_request"),
        "{auth}"
    );
    assert!(
        auth.contains("SignedHeaders=content-type;host;x-amz-date;x-amz-target"),
        "{auth}"
    );
    assert!(got.headers.contains_key("x-amz-date"));
    assert!(!got.headers.contains_key("x-amz-security-token"));
    assert_eq!(got.headers["host"].to_str().unwrap().split(':').count(), 2);
}

#[tokio::test]
async fn rejects_other_targets() {
    let (base, rec) = spawn_with_fake(Behaviour::Ok(serde_json::json!({}))).await;
    let res = reqwest::Client::new()
        .post(format!("{base}/aws-translate"))
        .header("x-tolgee-proxy-secret", SECRET_A)
        .header(
            "x-amz-target",
            "AWSShineFrontendService_20170701.DeleteTerminology",
        )
        .send()
        .await
        .unwrap();
    assert_eq!(res.status(), StatusCode::BAD_REQUEST);
    assert!(rec.requests().is_empty());
}

#[test]
fn signature_matches_reference() {
    let config = Config::from_toml(&full_config("127.0.0.1:1".parse().unwrap())).unwrap();
    let creds = config.aws_translate.as_ref().unwrap();
    let body = br#"{"Text":"hi","SourceLanguageCode":"en","TargetLanguageCode":"cs"}"#.to_vec();
    let mut req = axum::http::Request::post("https://translate.eu-central-1.amazonaws.com/")
        .header("host", "translate.eu-central-1.amazonaws.com")
        .header("content-type", "application/x-amz-json-1.1")
        .header("x-amz-target", AWS_TARGET)
        .body(body.clone())
        .unwrap();
    let (date, stamp) = ("20240102T030405Z", "20240102");
    let now = UNIX_EPOCH + Duration::from_secs(1_704_164_645);
    secrets_proxy::aws::sign(&mut req, creds, now).unwrap();

    let canonical = format!(
        "POST\n/\n\ncontent-type:application/x-amz-json-1.1\nhost:translate.eu-central-1.amazonaws.com\nx-amz-date:{date}\nx-amz-target:{AWS_TARGET}\n\ncontent-type;host;x-amz-date;x-amz-target\n{}",
        hex(Sha256::digest(&body))
    );
    let scope = format!("{stamp}/eu-central-1/translate/aws4_request");
    let to_sign = format!(
        "AWS4-HMAC-SHA256\n{date}\n{scope}\n{}",
        hex(Sha256::digest(canonical.as_bytes()))
    );
    let mut key = hmac(format!("AWS4{AWS_SECRET_ACCESS_KEY}").as_bytes(), stamp);
    for part in ["eu-central-1", "translate", "aws4_request"] {
        key = hmac(&key, part);
    }
    let expected = format!(
        "AWS4-HMAC-SHA256 Credential={AWS_ACCESS_KEY_ID}/{scope}, SignedHeaders=content-type;host;x-amz-date;x-amz-target, Signature={}",
        hex(hmac(&key, &to_sign))
    );
    assert_eq!(req.headers()["authorization"], expected.as_str());
    assert_eq!(req.headers()["x-amz-date"], date);
}
