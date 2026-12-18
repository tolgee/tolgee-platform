use axum::http::Method;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum RouteId {
    OpenAi,
    Anthropic,
    GoogleAi,
    AzureOpenAi,
    Deepl,
    GoogleTranslate,
    AzureTranslate,
    AwsTranslate,
}

impl RouteId {
    pub fn as_str(&self) -> &'static str {
        match self {
            RouteId::OpenAi => "openai",
            RouteId::Anthropic => "anthropic",
            RouteId::GoogleAi => "google-ai",
            RouteId::AzureOpenAi => "azure-openai",
            RouteId::Deepl => "deepl",
            RouteId::GoogleTranslate => "google-translate",
            RouteId::AzureTranslate => "azure-translate",
            RouteId::AwsTranslate => "aws-translate",
        }
    }

    pub fn is_llm(&self) -> bool {
        matches!(
            self,
            RouteId::OpenAi | RouteId::Anthropic | RouteId::GoogleAi | RouteId::AzureOpenAi
        )
    }

    #[allow(clippy::should_implement_trait)]
    pub fn from_str(s: &str) -> Option<RouteId> {
        [
            RouteId::OpenAi,
            RouteId::Anthropic,
            RouteId::GoogleAi,
            RouteId::AzureOpenAi,
            RouteId::Deepl,
            RouteId::GoogleTranslate,
            RouteId::AzureTranslate,
            RouteId::AwsTranslate,
        ]
        .into_iter()
        .find(|r| r.as_str() == s)
    }

    fn allowed_query(&self) -> &'static [&'static str] {
        match self {
            RouteId::AzureOpenAi => &["api-version"],
            RouteId::AzureTranslate => &["api-version", "from", "to", "textType"],
            RouteId::GoogleTranslate => &["format", "q", "source", "target"],
            _ => &[],
        }
    }
}

#[derive(Debug, PartialEq, Eq)]
pub struct Matched {
    pub route: RouteId,
    pub upstream_path: String,
    pub query: Vec<(String, String)>,
}

#[derive(Debug, PartialEq, Eq)]
pub enum Reject {
    NotFound,
    BadRequest,
}

pub fn is_name(s: &str) -> bool {
    !s.is_empty()
        && !s.starts_with('.')
        && s.bytes()
            .all(|b| b.is_ascii_alphanumeric() || matches!(b, b'.' | b'_' | b'-'))
}

pub fn resolve(
    method: &Method,
    method_override: Option<&str>,
    raw_path: &str,
    query: Option<&str>,
) -> Result<Matched, Reject> {
    let lower = raw_path.to_ascii_lowercase();
    if ["..", "//", "%2e", "%2f", "%5c"]
        .iter()
        .any(|p| lower.contains(p))
    {
        return Err(Reject::BadRequest);
    }
    let segments: Vec<&str> = raw_path
        .strip_prefix('/')
        .unwrap_or("")
        .split('/')
        .collect();
    let (route, upstream_path) = match segments.as_slice() {
        ["openai", "v1", "chat", "completions"] => (RouteId::OpenAi, "/v1/chat/completions".into()),
        ["anthropic", "v1", "messages"] => (RouteId::Anthropic, "/v1/messages".into()),
        ["google-ai", "v1beta", "models", last]
            if last.strip_suffix(":generateContent").is_some_and(is_name) =>
        {
            (RouteId::GoogleAi, format!("/v1beta/models/{last}"))
        }
        [
            "azure-openai",
            "openai",
            "deployments",
            deployment,
            "chat",
            "completions",
        ] if is_name(deployment) => (
            RouteId::AzureOpenAi,
            format!("/openai/deployments/{deployment}/chat/completions"),
        ),
        ["deepl", "v2", "translate"] => (RouteId::Deepl, "/v2/translate".into()),
        ["google-translate", "language", "translate", "v2"] => {
            (RouteId::GoogleTranslate, "/language/translate/v2".into())
        }
        ["azure-translate", "translate"] => (RouteId::AzureTranslate, "/translate".into()),
        ["aws-translate"] | ["aws-translate", ""] => (RouteId::AwsTranslate, "/".into()),
        _ => return Err(Reject::NotFound),
    };
    let allowed = match (route, method_override) {
        (RouteId::GoogleTranslate, None) => method == Method::GET,
        (RouteId::GoogleTranslate, Some(value)) => {
            value.eq_ignore_ascii_case("GET") && (method == Method::GET || method == Method::POST)
        }
        _ => method == Method::POST,
    };
    if !allowed {
        return Err(Reject::NotFound);
    }
    let query = parse_query(query.unwrap_or(""))?;
    let allowed = route.allowed_query();
    if query.iter().enumerate().any(|(i, (k, _))| {
        !allowed.contains(&k.as_str()) || query[..i].iter().any(|(seen, _)| seen == k)
    }) {
        return Err(Reject::BadRequest);
    }
    Ok(Matched {
        route,
        upstream_path,
        query,
    })
}

fn parse_query(q: &str) -> Result<Vec<(String, String)>, Reject> {
    if q.is_empty() {
        return Ok(Vec::new());
    }
    reqwest::Url::parse(&format!("http://x/?{q}"))
        .map(|u| u.query_pairs().into_owned().collect())
        .map_err(|_| Reject::BadRequest)
}
