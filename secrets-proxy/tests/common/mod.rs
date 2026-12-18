use std::net::SocketAddr;

use secrets_proxy::app::{AppState, router};
use secrets_proxy::config::Config;

pub const SECRET_A: &str = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
pub const SECRET_B: &str = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";

pub async fn spawn_proxy(config_toml: &str) -> SocketAddr {
    let config = Config::from_toml(config_toml).expect("valid test config");
    let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
    let addr = listener.local_addr().unwrap();
    tokio::spawn(async move {
        axum::serve(listener, router(AppState::new(config)))
            .await
            .unwrap();
    });
    addr
}
