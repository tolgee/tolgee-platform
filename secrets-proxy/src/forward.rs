use std::collections::BTreeMap;
use std::sync::atomic::Ordering;
use std::time::SystemTime;

use axum::body::Body;
use axum::extract::{Request, State};
use axum::http::header::{CONTENT_ENCODING, CONTENT_LENGTH, CONTENT_TYPE};
use axum::http::{HeaderMap, HeaderName, HeaderValue, StatusCode};
use axum::response::{IntoResponse, Response};
use futures_util::StreamExt;

use crate::app::{AppState, error_response};
use crate::aws;
use crate::config::{ApiKey, AwsTranslate, Config, NamedKeys, Upstreams, valid_key_name};
use crate::metrics::CallLog;
use crate::routes::{self, Reject, RouteId};

pub const BODY_LIMIT: usize = 50 * 1024 * 1024;
const ERROR_BODY_LIMIT: usize = 1024 * 1024;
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
    let mut overrides = request.headers().get_all("x-http-method-override").iter();
    let method_override = overrides.next().map(|v| {
        if overrides.next().is_some() {
            return "\0";
        }
        v.to_str().unwrap_or("\0")
    });
    let matched = routes::resolve(request.method(), method_override, uri.path(), uri.query())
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
    let unreachable = || error(StatusCode::BAD_GATEWAY, "upstream unreachable");
    let mut url = reqwest::Url::parse(&format!("{base}{}", matched.upstream_path))
        .map_err(|_| unreachable())?;
    if !matched.query.is_empty() {
        url.query_pairs_mut().extend_pairs(&matched.query);
    }

    let mut headers = HeaderMap::new();
    for (name, value) in request.headers() {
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
        let mut value = HeaderValue::try_from(value).map_err(|_| unreachable())?;
        value.set_sensitive(true);
        headers.insert(name, value);
    }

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
            let signed = sign_aws(&url, headers, aws, bytes.to_vec()).map_err(|_| unreachable())?;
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
            unreachable()
        }
    })
}

pub fn sign_aws(
    url: &reqwest::Url,
    mut headers: HeaderMap,
    aws: &AwsTranslate,
    body: Vec<u8>,
) -> anyhow::Result<HeaderMap> {
    let host = match url.port() {
        Some(port) => format!("{}:{port}", url.host_str().unwrap_or_default()),
        None => url.host_str().unwrap_or_default().to_string(),
    };
    headers.insert("host", HeaderValue::try_from(host)?);
    let mut req = axum::http::Request::post(url.as_str()).body(body)?;
    *req.headers_mut() = headers;
    aws::sign(&mut req, aws, SystemTime::now())?;
    Ok(std::mem::take(req.headers_mut()))
}

fn route_headers(route: RouteId) -> &'static [&'static str] {
    match route {
        RouteId::Anthropic => &["anthropic-version", "anthropic-beta"],
        RouteId::AwsTranslate => &["x-amz-target"],
        RouteId::GoogleTranslate => &["x-http-method-override", "content-encoding"],
        _ => &[],
    }
}

pub type Upstream = (String, Vec<(&'static str, String)>);

pub enum NoKey {
    Route,
    Name,
}

pub fn upstream(config: &Config, route: RouteId, name: Option<&str>) -> Result<Upstream, NoKey> {
    let base = |pick: fn(&Upstreams) -> &Option<String>, default: &str| {
        config
            .upstreams
            .as_ref()
            .and_then(|u| pick(u).clone())
            .unwrap_or_else(|| default.to_string())
    };
    Ok(match route {
        RouteId::OpenAi => (
            base(|u| &u.openai, "https://api.openai.com"),
            vec![(
                "authorization",
                format!("Bearer {}", named(name, config.openai.as_ref())?),
            )],
        ),
        RouteId::Anthropic => (
            base(|u| &u.anthropic, "https://api.anthropic.com"),
            vec![(
                "x-api-key",
                named(name, config.anthropic.as_ref())?.to_string(),
            )],
        ),
        RouteId::GoogleAi => (
            base(
                |u| &u.google_ai,
                "https://generativelanguage.googleapis.com",
            ),
            vec![(
                "x-goog-api-key",
                named(name, config.google_ai.as_ref())?.to_string(),
            )],
        ),
        RouteId::AzureOpenAi => {
            let section = config.azure_openai.as_ref().ok_or(NoKey::Route)?;
            let entry = lookup(&section.keys, name)?;
            (
                entry.endpoint.trim_end_matches('/').to_string(),
                vec![("api-key", entry.key.expose().to_string())],
            )
        }
        RouteId::Deepl => {
            let key = config.deepl.as_ref().ok_or(NoKey::Route)?.key.expose();
            let base = if key.ends_with(":fx") {
                base(|u| &u.deepl_free, "https://api-free.deepl.com")
            } else {
                base(|u| &u.deepl_pro, "https://api.deepl.com")
            };
            (
                base,
                vec![("authorization", format!("DeepL-Auth-Key {key}"))],
            )
        }
        RouteId::GoogleTranslate => {
            let key = config.google_translate.as_ref().ok_or(NoKey::Route)?;
            (
                base(
                    |u| &u.google_translate,
                    "https://translation.googleapis.com",
                ),
                vec![("x-goog-api-key", key.key.expose().to_string())],
            )
        }
        RouteId::AzureTranslate => {
            let section = config.azure_translate.as_ref().ok_or(NoKey::Route)?;
            let mut key_headers = vec![(
                "ocp-apim-subscription-key",
                section.key.expose().to_string(),
            )];
            if let Some(region) = &section.region {
                key_headers.push(("ocp-apim-subscription-region", region.clone()));
            }
            (
                base(
                    |u| &u.azure_translate,
                    "https://api.cognitive.microsofttranslator.com",
                ),
                key_headers,
            )
        }
        RouteId::AwsTranslate => {
            let section = config.aws_translate.as_ref().ok_or(NoKey::Route)?;
            (
                base(
                    |u| &u.aws_translate,
                    &format!("https://translate.{}.amazonaws.com", section.region),
                ),
                vec![],
            )
        }
    })
}

fn named<'a>(name: Option<&str>, section: Option<&'a NamedKeys>) -> Result<&'a str, NoKey> {
    lookup(&section.ok_or(NoKey::Route)?.keys, name).map(ApiKey::expose)
}

fn lookup<'a, T>(keys: &'a BTreeMap<String, T>, name: Option<&str>) -> Result<&'a T, NoKey> {
    name.and_then(|n| keys.get(n)).ok_or(NoKey::Name)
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
        serde_json::json!({ "error": format!("secrets-proxy: {message}") })
            .to_string()
            .into_bytes()
    });
    log.response_bytes = body.len() as u64;
    (status, headers, body).into_response()
}

fn allowed_response_header(name: &HeaderName) -> bool {
    let name = name.as_str();
    RESPONSE_HEADERS.contains(&name) || RESPONSE_HEADER_PREFIXES.iter().any(|p| name.starts_with(p))
}

pub async fn read_capped(upstream: &mut reqwest::Response) -> reqwest::Result<Option<Vec<u8>>> {
    let mut body = Vec::new();
    while let Some(chunk) = upstream.chunk().await? {
        body.extend_from_slice(&chunk);
        if body.len() > ERROR_BODY_LIMIT {
            return Ok(None);
        }
    }
    Ok(Some(body))
}

fn find(haystack: &[u8], needle: &[u8]) -> Option<usize> {
    haystack.windows(needle.len()).position(|w| w == needle)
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
