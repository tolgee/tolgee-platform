use std::collections::BTreeMap;

use axum::http::header::InvalidHeaderValue;
use axum::http::{HeaderMap, HeaderValue};

use crate::config::{ApiKey, Config, NamedKeys, Upstreams};
use crate::routes::RouteId;

const ERROR_BODY_LIMIT: usize = 1024 * 1024;

pub type Upstream = (String, Vec<(&'static str, String)>);

pub fn insert_key_headers(
    headers: &mut HeaderMap,
    key_headers: Vec<(&'static str, String)>,
) -> Result<(), InvalidHeaderValue> {
    for (name, value) in key_headers {
        let mut value = HeaderValue::try_from(value)?;
        value.set_sensitive(true);
        headers.insert(name, value);
    }
    Ok(())
}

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

pub(crate) fn find(haystack: &[u8], needle: &[u8]) -> Option<usize> {
    haystack.windows(needle.len()).position(|w| w == needle)
}
