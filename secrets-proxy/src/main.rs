use secrets_proxy::app::{AppState, install_metrics, metrics_router, router};
use secrets_proxy::config;
use tokio::net::TcpListener;
use tokio::signal::unix::{SignalKind, signal};

#[tokio::main]
async fn main() -> anyhow::Result<()> {
    tracing_subscriber::fmt().json().init();
    let path = std::env::var("SECRETS_PROXY_CONFIG")
        .unwrap_or_else(|_| "/etc/secrets-proxy/config.toml".into());
    let config = config::load(path.as_ref())?;
    let metrics = install_metrics();

    let listener = TcpListener::bind(config.listen).await?;
    let metrics_listener = TcpListener::bind(config.metrics_listen).await?;
    tracing::info!(listen = %config.listen, metrics_listen = %config.metrics_listen, "secrets-proxy started");

    tokio::spawn(async move {
        if let Err(e) = axum::serve(metrics_listener, metrics_router(metrics)).await {
            tracing::error!(error = %e, "metrics server exited");
        }
    });
    let mut sigterm = signal(SignalKind::terminate())?;
    let mut sigint = signal(SignalKind::interrupt())?;
    axum::serve(listener, router(AppState::new(config)))
        .with_graceful_shutdown(async move {
            tokio::select! {
                _ = sigterm.recv() => {}
                _ = sigint.recv() => {}
            }
        })
        .await?;
    Ok(())
}
