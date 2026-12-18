use std::time::SystemTime;

use aws_credential_types::Credentials;
use aws_sigv4::http_request::{SignableBody, SignableRequest, SigningSettings, sign as sigv4_sign};
use aws_sigv4::sign::v4::SigningParams;
use axum::http::HeaderMap;

use crate::config::AwsTranslate;

const SIGNED_HEADERS: [&str; 3] = ["host", "content-type", "x-amz-target"];

pub fn sign_headers(
    url: &reqwest::Url,
    headers: HeaderMap,
    aws: &AwsTranslate,
    body: Vec<u8>,
) -> anyhow::Result<HeaderMap> {
    let mut req = axum::http::Request::post(url.as_str()).body(body)?;
    *req.headers_mut() = headers;
    sign(&mut req, aws, SystemTime::now())?;
    Ok(std::mem::take(req.headers_mut()))
}

pub fn sign(
    req: &mut axum::http::Request<Vec<u8>>,
    creds: &AwsTranslate,
    now: SystemTime,
) -> anyhow::Result<()> {
    let identity = Credentials::new(
        creds.access_key_id.expose(),
        creds.secret_access_key.expose(),
        None,
        None,
        "secrets-proxy",
    )
    .into();
    let params = SigningParams::builder()
        .identity(&identity)
        .region(&creds.region)
        .name("translate")
        .time(now)
        .settings(SigningSettings::default())
        .build()?
        .into();
    let headers = req
        .headers()
        .iter()
        .filter(|(name, _)| SIGNED_HEADERS.contains(&name.as_str()))
        .map(|(name, value)| Ok((name.as_str(), value.to_str()?)))
        .collect::<Result<Vec<_>, axum::http::header::ToStrError>>()?;
    let signable = SignableRequest::new(
        req.method().as_str(),
        req.uri().to_string(),
        headers.into_iter(),
        SignableBody::Bytes(req.body()),
    )?;
    let (instructions, _) = sigv4_sign(signable, &params)?.into_parts();
    instructions.apply_to_request_http1x(req);
    Ok(())
}
