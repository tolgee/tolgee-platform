#![allow(dead_code)]

#[path = "../tests/common/fake_provider.rs"]
mod fake_provider;

#[tokio::main]
async fn main() {
    let port = std::env::var("PORT").unwrap_or_else(|_| "8081".into());
    let listener = tokio::net::TcpListener::bind(format!("0.0.0.0:{port}"))
        .await
        .unwrap();
    let (app, _) = fake_provider::router(fake_provider::Behaviour::Ok(
        serde_json::json!({ "ok": true }),
    ));
    axum::serve(listener, app).await.unwrap();
}
