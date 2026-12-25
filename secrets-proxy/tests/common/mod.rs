#![allow(dead_code)]

pub mod fake_provider;

use std::net::SocketAddr;

use secrets_proxy::app::{AppState, router};
use secrets_proxy::config::Config;

pub const SECRET_A: &str = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
pub const SECRET_B: &str = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";

pub const OPENAI_KEY: &str = "sk-openai-high-SECRETVALUE";
pub const OPENAI_LOW_KEY: &str = "sk-openai-low-SECRETVALUE";
pub const ANTHROPIC_KEY: &str = "sk-ant-SECRETVALUE";
pub const GOOGLE_AI_KEY: &str = "AIza-google-ai-SECRETVALUE";
pub const AZURE_OPENAI_KEY: &str = "azure-openai-SECRETVALUE";
pub const DEEPL_KEY: &str = "deepl-SECRETVALUE:fx";
pub const GOOGLE_TRANSLATE_KEY: &str = "AIza-google-translate-SECRETVALUE";
pub const AZURE_TRANSLATE_KEY: &str = "azure-translate-SECRETVALUE";
pub const AWS_ACCESS_KEY_ID: &str = "AKIA-SECRETVALUE";
pub const AWS_SECRET_ACCESS_KEY: &str = "aws-secret-SECRETVALUE";
pub const AWS_TARGET: &str = "AWSShineFrontendService_20170701.TranslateText";

pub struct TestRoute {
    pub path: &'static str,
    pub query: Option<&'static str>,
    pub upstream_path: &'static str,
    pub name: Option<(&'static str, &'static str)>,
    pub key: Option<(&'static str, &'static str)>,
}

pub const ROUTES: [TestRoute; 8] = [
    TestRoute {
        path: "/openai/v1/chat/completions",
        query: None,
        upstream_path: "/v1/chat/completions",
        name: Some(("authorization", "Bearer openai-high-1")),
        key: Some(("authorization", "Bearer sk-openai-high-SECRETVALUE")),
    },
    TestRoute {
        path: "/anthropic/v1/messages",
        query: None,
        upstream_path: "/v1/messages",
        name: Some(("x-api-key", "anthropic-high-1")),
        key: Some(("x-api-key", ANTHROPIC_KEY)),
    },
    TestRoute {
        path: "/google-ai/v1beta/models/gemini-2.5-pro:generateContent",
        query: None,
        upstream_path: "/v1beta/models/gemini-2.5-pro:generateContent",
        name: Some(("x-goog-api-key", "google-ai-1")),
        key: Some(("x-goog-api-key", GOOGLE_AI_KEY)),
    },
    TestRoute {
        path: "/azure-openai/openai/deployments/gpt-4o/chat/completions",
        query: Some("api-version=2024-10-21"),
        upstream_path: "/openai/deployments/gpt-4o/chat/completions",
        name: Some(("api-key", "azure-openai-1")),
        key: Some(("api-key", AZURE_OPENAI_KEY)),
    },
    TestRoute {
        path: "/deepl/v2/translate",
        query: None,
        upstream_path: "/v2/translate",
        name: None,
        key: Some(("authorization", "DeepL-Auth-Key deepl-SECRETVALUE:fx")),
    },
    TestRoute {
        path: "/google-translate/language/translate/v2",
        query: Some("format=text&q=hello&source=en&target=de"),
        upstream_path: "/language/translate/v2",
        name: None,
        key: Some(("x-goog-api-key", GOOGLE_TRANSLATE_KEY)),
    },
    TestRoute {
        path: "/azure-translate/translate",
        query: Some("api-version=3.0&to=cs"),
        upstream_path: "/translate",
        name: None,
        key: Some(("ocp-apim-subscription-key", AZURE_TRANSLATE_KEY)),
    },
    TestRoute {
        path: "/aws-translate",
        query: None,
        upstream_path: "/",
        name: None,
        key: None,
    },
];

pub fn full_config(fake: SocketAddr) -> String {
    let up = format!("http://{fake}");
    format!(
        r#"
caller_secrets = ["{SECRET_A}", "{SECRET_B}"]
allow_http_upstreams = true
[openai.keys]
openai-high-1 = "{OPENAI_KEY}"
openai-low-1 = "{OPENAI_LOW_KEY}"
[anthropic.keys]
anthropic-high-1 = "{ANTHROPIC_KEY}"
[google_ai.keys]
google-ai-1 = "{GOOGLE_AI_KEY}"
[azure_openai.keys.azure-openai-1]
endpoint = "{up}"
key = "{AZURE_OPENAI_KEY}"
[deepl]
key = "{DEEPL_KEY}"
[google_translate]
key = "{GOOGLE_TRANSLATE_KEY}"
[azure_translate]
key = "{AZURE_TRANSLATE_KEY}"
region = "westeurope"
[aws_translate]
access_key_id = "{AWS_ACCESS_KEY_ID}"
secret_access_key = "{AWS_SECRET_ACCESS_KEY}"
region = "eu-central-1"
[upstreams]
openai = "{up}"
anthropic = "{up}"
google_ai = "{up}"
deepl_pro = "http://127.0.0.1:1"
deepl_free = "{up}"
google_translate = "{up}"
azure_translate = "{up}"
aws_translate = "{up}"
"#
    )
}

pub fn request(base: &str, route: &TestRoute) -> reqwest::RequestBuilder {
    let url = match route.query {
        Some(q) => format!("{base}{}?{q}", route.path),
        None => format!("{base}{}", route.path),
    };
    let client = reqwest::Client::new();
    let mut req = if route.path.starts_with("/google-translate") {
        client.get(url)
    } else {
        client.post(url)
    }
    .header("x-tolgee-proxy-secret", SECRET_A);
    if let Some((name, value)) = route.name {
        req = req.header(name, value);
    }
    if route.path == "/aws-translate" {
        req = req.header("x-amz-target", AWS_TARGET);
    }
    req
}

pub async fn spawn_proxy(config_toml: &str) -> SocketAddr {
    let config = Config::from_toml(config_toml).expect("valid test config");
    serve(AppState::new(config)).await
}

pub async fn serve(state: AppState) -> SocketAddr {
    let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
    let addr = listener.local_addr().unwrap();
    tokio::spawn(async move {
        axum::serve(listener, router(state)).await.unwrap();
    });
    addr
}

pub async fn spawn_with_fake(
    behaviour: fake_provider::Behaviour,
) -> (String, fake_provider::Recorder) {
    let (fake, recorder) = fake_provider::spawn(behaviour).await;
    let addr = spawn_proxy(&full_config(fake)).await;
    (format!("http://{addr}"), recorder)
}
