use std::collections::{HashMap, HashSet};
use std::time::{Duration, Instant};

use axum::Json;
use axum::extract::State;
use axum::http::{HeaderMap, HeaderValue, StatusCode};
use axum::response::{IntoResponse, Response};
use futures_util::future::join_all;
use serde::{Deserialize, Serialize};

use crate::app::{AppState, error_response};
use crate::aws;
use crate::config::Config;
use crate::routes::{self, RouteId};
use crate::upstream::{self, NoKey, find, read_capped};

const CACHE_LIMIT: usize = 1000;
const MAX_CHECKS: usize = 200;
const PROBE_TIMEOUT: Duration = Duration::from_secs(10);

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize)]
#[serde(rename_all = "snake_case")]
pub enum CheckResult {
    Ok,
    UnknownRoute,
    UnknownKey,
    Rejected,
    RateLimited,
    ModelMissing,
    Error,
}

pub type Cache = HashMap<CacheKey, (Instant, CheckResult)>;
type CacheKey = (RouteId, Option<String>, Option<String>);

#[derive(Deserialize)]
pub struct AuthCheckRequest {
    checks: Vec<Check>,
}

#[derive(Deserialize, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Check {
    route: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    key_name: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    model: Option<String>,
}

#[derive(Serialize)]
pub struct CheckOutcome {
    #[serde(flatten)]
    check: Check,
    result: CheckResult,
}

#[derive(Serialize)]
pub struct AuthCheckResponse {
    results: Vec<CheckOutcome>,
}

enum Plan {
    Done(CheckResult),
    Probe(CacheKey),
}

pub async fn handle(
    State(state): State<AppState>,
    Json(request): Json<AuthCheckRequest>,
) -> Response {
    if request.checks.len() > MAX_CHECKS {
        return error_response(StatusCode::BAD_REQUEST, "bad request").into_response();
    }
    let plans: Vec<Plan> = request.checks.iter().map(|c| plan(&state, c)).collect();
    let probes: HashSet<&CacheKey> = plans
        .iter()
        .filter_map(|p| match p {
            Plan::Probe(key) => Some(key),
            Plan::Done(_) => None,
        })
        .collect();
    let probed: HashMap<&CacheKey, CheckResult> = join_all(probes.into_iter().map(|key| {
        let state = &state;
        async move { (key, cached_probe(state, key).await) }
    }))
    .await
    .into_iter()
    .collect();
    let results = request
        .checks
        .into_iter()
        .zip(&plans)
        .map(|(check, plan)| CheckOutcome {
            check,
            result: match plan {
                Plan::Done(result) => *result,
                Plan::Probe(key) => probed[key],
            },
        })
        .collect();
    Json(AuthCheckResponse { results }).into_response()
}

fn plan(state: &AppState, check: &Check) -> Plan {
    let Some(route) = RouteId::from_str(&check.route) else {
        return Plan::Done(CheckResult::UnknownRoute);
    };
    let llm = route.is_llm();
    let name = if llm { check.key_name.as_deref() } else { None };
    match upstream::upstream(&state.config, route, name) {
        Err(NoKey::Route) => return Plan::Done(CheckResult::UnknownRoute),
        Err(NoKey::Name) => return Plan::Done(CheckResult::UnknownKey),
        Ok(_) => {}
    }
    let model = match check.model.as_deref() {
        _ if !llm => None,
        Some(_) if route == RouteId::AzureOpenAi => None,
        Some(m) if valid_model(&state.config, m) => Some(m),
        _ => return Plan::Done(CheckResult::Error),
    };
    Plan::Probe((route, name.map(str::to_string), model.map(str::to_string)))
}

fn valid_model(config: &Config, model: &str) -> bool {
    routes::is_name(model)
        && !model.contains("..")
        && !config.secret_values().iter().any(|s| model.contains(s))
}

async fn cached_probe(state: &AppState, key: &CacheKey) -> CheckResult {
    let cached = state.auth_check_cache.lock().unwrap().get(key).copied();
    if let Some((at, result)) = cached
        && at.elapsed() < state.auth_check_ttl
    {
        return result;
    }
    let (route, name, model) = key;
    let result = tokio::time::timeout(PROBE_TIMEOUT, probe(state, key))
        .await
        .unwrap_or(CheckResult::Error);
    tracing::info!(route = route.as_str(), key_name = ?name, model = ?model, result = ?result, "auth check probe");
    if result != CheckResult::Ok {
        tracing::warn!(route = route.as_str(), key_name = ?name, model = ?model, result = ?result, "auth check failed");
    }
    if matches!(result, CheckResult::Error | CheckResult::RateLimited) {
        return result;
    }
    let mut cache = state.auth_check_cache.lock().unwrap();
    if cache.len() >= CACHE_LIMIT {
        cache.clear();
    }
    cache.insert(key.clone(), (Instant::now(), result));
    result
}

async fn probe(state: &AppState, (route, name, model): &CacheKey) -> CheckResult {
    let Ok((base, key_headers)) = upstream::upstream(&state.config, *route, name.as_deref()) else {
        return CheckResult::Error;
    };
    let mut headers = HeaderMap::new();
    for (header, value) in key_headers {
        let Ok(mut value) = HeaderValue::try_from(value) else {
            return CheckResult::Error;
        };
        value.set_sensitive(true);
        headers.insert(header, value);
    }
    let (post, path, body, content_type): (bool, String, &str, &str) = match route {
        RouteId::OpenAi | RouteId::Anthropic => (
            false,
            format!("/v1/models/{}", model.as_deref().unwrap_or_default()),
            "",
            "",
        ),
        RouteId::GoogleAi => (
            false,
            format!("/v1beta/models/{}", model.as_deref().unwrap_or_default()),
            "",
            "",
        ),
        // shortcut: checks the key only, not that the deployment exists; probe the deployment if misconfigured deployments become a real failure mode
        RouteId::AzureOpenAi => (
            false,
            "/openai/models?api-version=2024-10-21".into(),
            "",
            "",
        ),
        RouteId::Deepl => (false, "/v2/usage".into(), "", ""),
        RouteId::GoogleTranslate => (false, "/language/translate/v2/languages".into(), "", ""),
        RouteId::AzureTranslate => (
            true,
            "/detect?api-version=3.0".into(),
            r#"[{"Text":"a"}]"#,
            "application/json",
        ),
        RouteId::AwsTranslate => (true, "/".into(), "{}", "application/x-amz-json-1.1"),
    };
    if *route == RouteId::Anthropic {
        headers.insert("anthropic-version", HeaderValue::from_static("2023-06-01"));
    }
    if !content_type.is_empty() {
        headers.insert("content-type", HeaderValue::from_static(content_type));
    }
    let Ok(url) = reqwest::Url::parse(&format!("{base}{path}")) else {
        return CheckResult::Error;
    };
    let request = match &state.config.aws_translate {
        Some(aws) if *route == RouteId::AwsTranslate => {
            headers.insert(
                "x-amz-target",
                HeaderValue::from_static("AWSShineFrontendService_20170701.ListLanguages"),
            );
            match aws::sign_headers(&url, headers, aws, body.into()) {
                Ok(signed) => state.client.post(url).headers(signed),
                Err(_) => return CheckResult::Error,
            }
        }
        _ if post => state.client.post(url).headers(headers),
        _ => state.client.get(url).headers(headers),
    };
    let Ok(mut response) = request.body(body).send().await else {
        return CheckResult::Error;
    };
    match response.status().as_u16() {
        200 => CheckResult::Ok,
        401 | 403 => CheckResult::Rejected,
        404 if route.is_llm() && *route != RouteId::AzureOpenAi => CheckResult::ModelMissing,
        429 => CheckResult::RateLimited,
        400 if *route == RouteId::GoogleAi => match read_capped(&mut response).await {
            Ok(Some(body)) if find(&body, b"API_KEY_INVALID").is_some() => CheckResult::Rejected,
            _ => CheckResult::Error,
        },
        _ => CheckResult::Error,
    }
}
