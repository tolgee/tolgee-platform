use axum::extract::{Request, State};
use axum::http::{HeaderValue, StatusCode};
use axum::middleware::Next;
use axum::response::{IntoResponse, Response};
use secrecy::{ExposeSecret, SecretString};
use subtle::ConstantTimeEq;

use crate::app::{AppState, error_response};

pub const HEADER: &str = "x-tolgee-proxy-secret";

pub fn authorized(header: Option<&HeaderValue>, secrets: &[SecretString]) -> bool {
    let Some(given) = header else { return false };
    secrets.iter().fold(false, |ok, secret| {
        ok | bool::from(given.as_bytes().ct_eq(secret.expose_secret().as_bytes()))
    })
}

pub async fn middleware(State(state): State<AppState>, request: Request, next: Next) -> Response {
    if authorized(request.headers().get(HEADER), &state.config.caller_secrets) {
        return next.run(request).await;
    }
    metrics::counter!("secrets_proxy_refused_callers_total").increment(1);
    error_response(StatusCode::UNAUTHORIZED, "unauthorized").into_response()
}
