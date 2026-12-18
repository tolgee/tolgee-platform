use std::sync::{Arc, OnceLock};
use std::time::Duration;

use axum::http::StatusCode;
use axum::response::IntoResponse;
use axum::routing::get;
use axum::{Json, Router, middleware};
use metrics_exporter_prometheus::{PrometheusBuilder, PrometheusHandle};

use crate::caller_auth;
use crate::config::Config;

#[derive(Clone)]
pub struct AppState {
    pub config: Arc<Config>,
    pub client: reqwest::Client,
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
        }
    }
}

pub fn router(state: AppState) -> Router {
    let protected = Router::new()
        .fallback(not_found)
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
                .install_recorder()
                .expect("prometheus recorder")
        })
        .clone()
}

pub fn error_response(status: StatusCode, message: &str) -> impl IntoResponse + use<> {
    (
        status,
        Json(serde_json::json!({ "error": format!("secrets-proxy: {message}") })),
    )
}

async fn ok() -> &'static str {
    "ok"
}

async fn not_found() -> impl IntoResponse {
    error_response(StatusCode::NOT_FOUND, "not found")
}
