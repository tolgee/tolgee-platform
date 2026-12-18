use std::sync::atomic::Ordering;

use axum::body::Body;
use axum::extract::{Request, State};
use axum::http::header::{CONTENT_ENCODING, CONTENT_LENGTH, CONTENT_TYPE};
use axum::http::{HeaderMap, HeaderName, HeaderValue, StatusCode};
use axum::response::{IntoResponse, Response};
use futures_util::StreamExt;

use crate::app::{AppState, error_body, error_response};
use crate::aws;
use crate::config::{Config, valid_key_name};
use crate::metrics::CallLog;
use crate::routes::{self, Reject, RouteId};
use crate::upstream::{NoKey, find, read_capped, upstream};

pub const BODY_LIMIT: usize = 50 * 1024 * 1024;
const AWS_TARGET: &str = "AWSShineFrontendService_20170701.TranslateText";
const FORWARDED_HEADERS: [&str; 3] = ["content-type", "accept", "content-length"];
const RESPONSE_HEADERS: [&str; 5] = [
    "content-type",
    "content-encoding",
    "content-length",
    "retry-after",
    "retry-after-ms",
];
const RESPONSE_HEADER_PREFIXES: [&str; 3] =
    ["x-ratelimit-", "anthropic-ratelimit-", "x-request-id"];

pub async fn handle(State(state): State<AppState>, request: Request) -> Response {
    let mut log = CallLog::start();
    match send(&state, request, &mut log).await {
        Ok(upstream) => respond(&state.config, upstream, log).await,
        Err(response) => {
            log.status = response.status().as_u16();
            response
        }
    }
}

fn error(status: StatusCode, message: &str) -> Response {
    error_response(status, message).into_response()
}

fn not_found() -> Response {
    error(StatusCode::NOT_FOUND, "not found")
}

async fn send(
    state: &AppState,
    request: Request,
    log: &mut CallLog,
) -> Result<reqwest::Response, Response> {
    let uri = request.uri();
    let method_override = method_override(request.headers());
    let matched = routes::resolve(
        request.method(),
        method_override.as_deref(),
        uri.path(),
        uri.query(),
    )
    .map_err(|r| match r {
        Reject::NotFound => not_found(),
        Reject::BadRequest => error(StatusCode::BAD_REQUEST, "bad request"),
    })?;
    let route = matched.route;
    log.route = route.as_str();
    let name = key_name(route, request.headers());
    let (base, key_headers) = upstream(&state.config, route, name).map_err(|e| match e {
        NoKey::Route => not_found(),
        NoKey::Name => unknown_key_name(&state.config, route, name),
    })?;
    if let Some(name) = name {
        log.key_name = name.to_string();
    }
    let mut url = reqwest::Url::parse(&format!("{base}{}", matched.upstream_path))
        .map_err(|_| upstream_unreachable())?;
    if !matched.query.is_empty() {
        url.query_pairs_mut().extend_pairs(&matched.query);
    }
    let mut headers = outgoing_headers(route, request.headers(), key_headers)?;

    let is_get = request.method() == axum::http::Method::GET;
    if is_get {
        headers.remove(CONTENT_LENGTH);
    }
    let body = request.into_body();
    let builder = match &state.config.aws_translate {
        Some(aws) if route == RouteId::AwsTranslate => {
            let bytes = axum::body::to_bytes(body, BODY_LIMIT)
                .await
                .map_err(|_| error(StatusCode::PAYLOAD_TOO_LARGE, "request body too large"))?;
            log.request_bytes
                .store(bytes.len() as u64, Ordering::Relaxed);
            let signed = aws::sign_headers(&url, headers, aws, bytes.to_vec())
                .map_err(|_| upstream_unreachable())?;
            state.client.post(url).headers(signed).body(bytes)
        }
        _ if is_get => state.client.get(url).headers(headers),
        _ => {
            let counter = log.request_bytes.clone();
            let stream = body.into_data_stream().map(move |chunk| {
                if let Ok(bytes) = &chunk {
                    counter.fetch_add(bytes.len() as u64, Ordering::Relaxed);
                }
                chunk
            });
            state
                .client
                .post(url)
                .headers(headers)
                .body(reqwest::Body::wrap_stream(stream))
        }
    };
    builder.send().await.map_err(|e| {
        if e.is_timeout() {
            error(StatusCode::GATEWAY_TIMEOUT, "upstream timeout")
        } else {
            upstream_unreachable()
        }
    })
}

fn upstream_unreachable() -> Response {
    error(StatusCode::BAD_GATEWAY, "upstream unreachable")
}

fn method_override(headers: &HeaderMap) -> Option<String> {
    let values: Vec<_> = headers
        .get_all("x-http-method-override")
        .iter()
        .map(|v| String::from_utf8_lossy(v.as_bytes()))
        .collect();
    (!values.is_empty()).then(|| values.join(","))
}

fn outgoing_headers(
    route: RouteId,
    incoming: &HeaderMap,
    key_headers: Vec<(&'static str, String)>,
) -> Result<HeaderMap, Response> {
    let mut headers = HeaderMap::new();
    for (name, value) in incoming {
        if FORWARDED_HEADERS.contains(&name.as_str())
            || route_headers(route).contains(&name.as_str())
        {
            headers.append(name.clone(), value.clone());
        }
    }
    if route == RouteId::AwsTranslate
        && !headers
            .get_all("x-amz-target")
            .iter()
            .map(HeaderValue::as_bytes)
            .eq([AWS_TARGET.as_bytes()])
    {
        return Err(error(StatusCode::BAD_REQUEST, "bad request"));
    }
    for (name, value) in key_headers {
        let mut value = HeaderValue::try_from(value).map_err(|_| upstream_unreachable())?;
        value.set_sensitive(true);
        headers.insert(name, value);
    }
    Ok(headers)
}

fn route_headers(route: RouteId) -> &'static [&'static str] {
    match route {
        RouteId::Anthropic => &["anthropic-version", "anthropic-beta"],
        RouteId::AwsTranslate => &["x-amz-target"],
        RouteId::GoogleTranslate => &["x-http-method-override", "content-encoding"],
        _ => &[],
    }
}

fn key_name(route: RouteId, headers: &HeaderMap) -> Option<&str> {
    let (header, prefix) = match route {
        RouteId::OpenAi => ("authorization", "Bearer "),
        RouteId::Anthropic => ("x-api-key", ""),
        RouteId::GoogleAi => ("x-goog-api-key", ""),
        RouteId::AzureOpenAi => ("api-key", ""),
        _ => return None,
    };
    headers
        .get(header)
        .and_then(|v| v.to_str().ok())
        .and_then(|v| v.strip_prefix(prefix))
}

fn unknown_key_name(config: &Config, route: RouteId, name: Option<&str>) -> Response {
    metrics::counter!("secrets_proxy_unknown_key_name_total", "route" => route.as_str())
        .increment(1);
    // a caller may send a real key where the name belongs; only log what is shaped like a name
    let shown = name
        .filter(|n| valid_key_name(n) && !config.secret_values().iter().any(|s| n.contains(s)))
        .unwrap_or("<invalid>");
    tracing::error!(route = route.as_str(), key_name = shown, "unknown key name");
    error(StatusCode::UNAUTHORIZED, "unknown key name")
}

async fn respond(config: &Config, mut upstream: reqwest::Response, mut log: CallLog) -> Response {
    let status = upstream.status();
    log.status = status.as_u16();
    let secrets = config.secret_values();
    let mut headers: HeaderMap = upstream
        .headers()
        .iter()
        .filter(|(name, value)| {
            allowed_response_header(name)
                && !secrets
                    .iter()
                    .any(|s| find(value.as_bytes(), s.as_bytes()).is_some())
        })
        .map(|(name, value)| (name.clone(), value.clone()))
        .collect();
    if matches!(status.as_u16(), 401 | 403) {
        metrics::counter!(
            "secrets_proxy_upstream_key_rejected_total",
            "route" => log.route,
            "key_name" => log.key_name.clone()
        )
        .increment(1);
    }
    if status.is_success() {
        // rustc does not see that CallLog's Drop reads response_bytes
        #[allow(unused_assignments)]
        let stream = upstream.bytes_stream().map(move |chunk| {
            if let Ok(bytes) = &chunk {
                log.response_bytes += bytes.len() as u64;
            }
            chunk
        });
        return (status, headers, Body::from_stream(stream)).into_response();
    }

    headers.remove(CONTENT_LENGTH);
    let body = if status == StatusCode::UNAUTHORIZED {
        Err("upstream rejected the key")
    } else if headers
        .get(CONTENT_ENCODING)
        .is_some_and(|v| v != "identity")
    {
        Err("upstream error body not readable")
    } else {
        match read_capped(&mut upstream).await {
            Ok(Some(body)) => Ok(redact(&body, &secrets)),
            Ok(None) => Err("upstream error body too large"),
            Err(_) => Err("upstream error body not readable"),
        }
    };
    let body = body.unwrap_or_else(|message| {
        headers.remove(CONTENT_ENCODING);
        headers.insert(CONTENT_TYPE, HeaderValue::from_static("application/json"));
        error_body(message).to_string().into_bytes()
    });
    log.response_bytes = body.len() as u64;
    (status, headers, body).into_response()
}

fn allowed_response_header(name: &HeaderName) -> bool {
    let name = name.as_str();
    RESPONSE_HEADERS.contains(&name) || RESPONSE_HEADER_PREFIXES.iter().any(|p| name.starts_with(p))
}

pub fn redact(body: &[u8], keys: &[&str]) -> Vec<u8> {
    let mut keys = keys.to_vec();
    keys.sort_by_key(|k| std::cmp::Reverse(k.len()));
    let mut body = body.to_vec();
    for key in keys.iter().map(|k| k.as_bytes()).filter(|k| !k.is_empty()) {
        let mut out = Vec::with_capacity(body.len());
        let mut rest = body.as_slice();
        while let Some(at) = find(rest, key) {
            out.extend_from_slice(&rest[..at]);
            out.extend_from_slice(b"[REDACTED]");
            rest = &rest[at + key.len()..];
        }
        out.extend_from_slice(rest);
        body = out;
    }
    body
}
