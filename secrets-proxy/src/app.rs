use std::sync::{Arc, Mutex, OnceLock};
use std::time::Duration;

use axum::http::StatusCode;
use axum::response::IntoResponse;
use axum::routing::{get, post};
use axum::{Json, Router, middleware};
use metrics_exporter_prometheus::{Matcher, PrometheusBuilder, PrometheusHandle};

use tower_http::limit::RequestBodyLimitLayer;

use crate::auth_check;
use crate::caller_auth;
use crate::config::Config;
use crate::forward;

#[derive(Clone)]
pub struct AppState {
    pub config: Arc<Config>,
    pub client: reqwest::Client,
    pub auth_check_ttl: Duration,
    pub auth_check_cache: Arc<Mutex<auth_check::Cache>>,
}

impl AppState {
    pub fn new(config: Config) -> AppState {
        let client = reqwest::Client::builder()
            .redirect(reqwest::redirect::Policy::none())
            .timeout(Duration::from_secs(180))
            .build()
            .expect("reqwest client");
        AppState {
            config: Arc::new(config),
            client,
            auth_check_ttl: Duration::from_secs(600),
            auth_check_cache: Arc::default(),
        }
    }
}

pub fn router(state: AppState) -> Router {
    let protected = Router::new()
        .route("/auth-check", post(auth_check::handle))
        .fallback(forward::handle)
        .layer(RequestBodyLimitLayer::new(forward::BODY_LIMIT))
        .layer(middleware::from_fn_with_state(
            state.clone(),
            caller_auth::middleware,
        ))
        .with_state(state);
    Router::new()
        .route("/healthz", get(ok))
        .route("/readyz", get(ok))
        .merge(protected)
}

pub fn metrics_router(handle: PrometheusHandle) -> Router {
    Router::new().route("/metrics", get(move || async move { handle.render() }))
}

pub fn install_metrics() -> PrometheusHandle {
    static HANDLE: OnceLock<PrometheusHandle> = OnceLock::new();
    HANDLE
        .get_or_init(|| {
            PrometheusBuilder::new()
                .set_buckets_for_metric(
                    Matcher::Full("secrets_proxy_request_duration_seconds".into()),
                    &[
                        0.1, 0.25, 0.5, 1.0, 2.5, 5.0, 10.0, 30.0, 60.0, 120.0, 180.0,
                    ],
                )
                .expect("histogram buckets")
                .install_recorder()
                .expect("prometheus recorder")
        })
        .clone()
}

pub fn error_response(status: StatusCode, message: &str) -> impl IntoResponse + use<> {
    (status, Json(error_body(message)))
}

pub fn error_body(message: &str) -> serde_json::Value {
    serde_json::json!({ "error": format!("secrets-proxy: {message}") })
}

async fn ok() -> &'static str {
    "ok"
}
