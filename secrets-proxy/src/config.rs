use std::collections::BTreeMap;
use std::net::SocketAddr;
use std::path::Path;

use anyhow::{Context, bail};
use secrecy::{ExposeSecret, SecretString};
use serde::Deserialize;

#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct Config {
    pub caller_secrets: Vec<SecretString>,
    #[serde(default = "default_listen")]
    pub listen: SocketAddr,
    #[serde(default = "default_metrics_listen")]
    pub metrics_listen: SocketAddr,
    #[serde(default)]
    pub allow_http_upstreams: bool,
    pub openai: Option<NamedKeys>,
    pub anthropic: Option<NamedKeys>,
    pub google_ai: Option<NamedKeys>,
    pub azure_openai: Option<AzureOpenAi>,
    pub deepl: Option<SingleKey>,
    pub google_translate: Option<SingleKey>,
    pub azure_translate: Option<AzureTranslate>,
    pub aws_translate: Option<AwsTranslate>,
    // test-only: replaces the provider base urls verbatim, no https check, so never set it in production
    pub upstreams: Option<Upstreams>,
}

#[derive(Debug, Deserialize)]
#[serde(try_from = "String")]
pub struct ApiKey(SecretString);

impl TryFrom<String> for ApiKey {
    type Error = &'static str;

    fn try_from(value: String) -> Result<Self, Self::Error> {
        if value.trim().is_empty() {
            return Err("empty key");
        }
        Ok(ApiKey(value.into()))
    }
}

impl ApiKey {
    pub fn expose(&self) -> &str {
        self.0.expose_secret()
    }
}

#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct NamedKeys {
    pub keys: BTreeMap<String, ApiKey>,
}

#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct AzureOpenAi {
    pub keys: BTreeMap<String, AzureOpenAiKey>,
}

#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct AzureOpenAiKey {
    pub endpoint: String,
    pub key: ApiKey,
}

#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct SingleKey {
    pub key: ApiKey,
}

#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct AzureTranslate {
    pub key: ApiKey,
    pub region: Option<String>,
}

#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct AwsTranslate {
    pub access_key_id: ApiKey,
    pub secret_access_key: ApiKey,
    pub region: String,
}

#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct Upstreams {
    pub openai: Option<String>,
    pub anthropic: Option<String>,
    pub google_ai: Option<String>,
    pub deepl_pro: Option<String>,
    pub deepl_free: Option<String>,
    pub google_translate: Option<String>,
    pub azure_translate: Option<String>,
    pub aws_translate: Option<String>,
}

fn default_listen() -> SocketAddr {
    ([0, 0, 0, 0], 8080).into()
}

fn default_metrics_listen() -> SocketAddr {
    ([0, 0, 0, 0], 9090).into()
}

pub fn load(path: &Path) -> anyhow::Result<Config> {
    let text = std::fs::read_to_string(path)
        .with_context(|| format!("cannot read config {}", path.display()))?;
    Config::from_toml(&text)
}

impl Config {
    pub fn from_toml(s: &str) -> anyhow::Result<Config> {
        let config: Config = toml::from_str(s).map_err(|e| {
            let line = e
                .span()
                .map_or(0, |span| s[..span.start].matches('\n').count() + 1);
            // serde type errors quote the offending value, which can be a key
            let message = if e.message().starts_with("unknown field")
                || e.message().starts_with("missing field")
            {
                e.message()
            } else {
                "invalid value"
            };
            anyhow::anyhow!("invalid config TOML at line {line}: {message}")
        })?;
        config.validate()?;
        Ok(config)
    }

    pub fn secret_values(&self) -> Vec<&str> {
        let named = [&self.openai, &self.anthropic, &self.google_ai]
            .into_iter()
            .flatten()
            .flat_map(|section| section.keys.values());
        let azure_openai = self
            .azure_openai
            .iter()
            .flat_map(|s| s.keys.values().map(|e| &e.key));
        let single = [&self.deepl, &self.google_translate]
            .into_iter()
            .flatten()
            .map(|s| &s.key);
        named
            .chain(azure_openai)
            .chain(single)
            .chain(self.azure_translate.iter().map(|s| &s.key))
            .chain(
                self.aws_translate
                    .iter()
                    .flat_map(|s| [&s.access_key_id, &s.secret_access_key]),
            )
            .map(ApiKey::expose)
            .chain(self.caller_secrets.iter().map(|s| s.expose_secret()))
            .collect()
    }

    fn validate(&self) -> anyhow::Result<()> {
        if self.caller_secrets.is_empty() {
            bail!("caller_secrets must not be empty");
        }
        if self
            .caller_secrets
            .iter()
            .any(|s| s.expose_secret().trim().is_empty())
        {
            bail!("caller_secrets entries must not be whitespace only");
        }
        if self
            .caller_secrets
            .iter()
            .any(|s| s.expose_secret().len() < 32)
        {
            bail!("every caller_secrets entry must be at least 32 bytes");
        }
        let regions = self
            .azure_translate
            .iter()
            .filter_map(|s| s.region.as_deref());
        if self
            .secret_values()
            .into_iter()
            .chain(regions)
            .any(|v| reqwest::header::HeaderValue::try_from(v).is_err())
        {
            bail!("every key, caller secret and region must be a valid HTTP header value");
        }
        let sections = [
            (
                "openai",
                self.openai
                    .as_ref()
                    .map(|s| s.keys.keys().collect::<Vec<_>>()),
            ),
            (
                "anthropic",
                self.anthropic.as_ref().map(|s| s.keys.keys().collect()),
            ),
            (
                "google_ai",
                self.google_ai.as_ref().map(|s| s.keys.keys().collect()),
            ),
            (
                "azure_openai",
                self.azure_openai.as_ref().map(|s| s.keys.keys().collect()),
            ),
        ];
        for (section, names) in sections {
            if names
                .into_iter()
                .flatten()
                .any(|name| !valid_key_name(name))
            {
                bail!(
                    "[{section}.keys] has an invalid key name: each must match ^[a-z0-9-]{{1,64}}$ and contain '-'"
                );
            }
        }
        for (name, entry) in self.azure_openai.iter().flat_map(|s| &s.keys) {
            let url = reqwest::Url::parse(&entry.endpoint)
                .with_context(|| format!("azure_openai key {name}: invalid endpoint"))?;
            let http_allowed = self.allow_http_upstreams && url.scheme() == "http";
            if url.scheme() != "https" && !http_allowed {
                bail!("azure_openai key {name}: endpoint must be https");
            }
        }
        Ok(())
    }
}

pub fn valid_key_name(name: &str) -> bool {
    (1..=64).contains(&name.len())
        && name.contains('-')
        && name
            .bytes()
            .all(|b| b.is_ascii_lowercase() || b.is_ascii_digit() || b == b'-')
}
