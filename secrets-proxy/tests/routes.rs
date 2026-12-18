use axum::http::Method;
use secrets_proxy::routes::{Reject, RouteId, resolve};

const ROWS: &[(&str, RouteId, &str)] = &[
    (
        "/openai/v1/chat/completions",
        RouteId::OpenAi,
        "/v1/chat/completions",
    ),
    ("/anthropic/v1/messages", RouteId::Anthropic, "/v1/messages"),
    (
        "/google-ai/v1beta/models/gemini-2.5-pro:generateContent",
        RouteId::GoogleAi,
        "/v1beta/models/gemini-2.5-pro:generateContent",
    ),
    (
        "/azure-openai/openai/deployments/d1/chat/completions",
        RouteId::AzureOpenAi,
        "/openai/deployments/d1/chat/completions",
    ),
    ("/deepl/v2/translate", RouteId::Deepl, "/v2/translate"),
    (
        "/google-translate/language/translate/v2",
        RouteId::GoogleTranslate,
        "/language/translate/v2",
    ),
    (
        "/azure-translate/translate",
        RouteId::AzureTranslate,
        "/translate",
    ),
    ("/aws-translate", RouteId::AwsTranslate, "/"),
];

fn method_of(route: RouteId) -> Method {
    if route == RouteId::GoogleTranslate {
        Method::GET
    } else {
        Method::POST
    }
}

#[test]
fn exact_rows_match() {
    for (path, route, upstream) in ROWS {
        let m = resolve(&method_of(*route), path, None).unwrap();
        assert_eq!(m.route, *route, "{path}");
        assert_eq!(m.upstream_path, *upstream, "{path}");
        assert!(m.query.is_empty());
        assert_eq!(RouteId::from_str(route.as_str()), Some(*route));
    }
    assert_eq!(RouteId::from_str("nope"), None);
}

#[test]
fn wrong_method_is_404() {
    for (path, route, _) in ROWS {
        let wrong = if method_of(*route) == Method::GET {
            Method::POST
        } else {
            Method::GET
        };
        assert_eq!(resolve(&wrong, path, None).unwrap_err(), Reject::NotFound);
    }
}

#[test]
fn extra_or_missing_segments_404() {
    for p in [
        "/openai/v1/chat/completions/x",
        "/openai/v1/chat/completions/",
        "/openai/v1/models",
        "/openai",
        "/",
        "/aws-translate/x",
    ] {
        assert_eq!(
            resolve(&Method::POST, p, None).unwrap_err(),
            Reject::NotFound,
            "{p}"
        );
    }
}

#[test]
fn path_tricks_rejected() {
    for p in [
        "/openai/v1/../v1/chat/completions",
        "/openai//v1/chat/completions",
        "/google-ai/v1beta/models/a%2Fb:generateContent",
        "/google-ai/v1beta/models/a%2fb:generateContent",
        "/openai/v1/%2e%2E/v1/chat/completions",
        "/openai/v1%5Cchat/completions",
    ] {
        assert_eq!(
            resolve(&Method::POST, p, None).unwrap_err(),
            Reject::BadRequest,
            "{p}"
        );
    }
}

#[test]
fn google_ai_key_query_is_400() {
    let p = "/google-ai/v1beta/models/m:generateContent";
    for q in ["key=abc", "alt=sse"] {
        assert_eq!(
            resolve(&Method::POST, p, Some(q)).unwrap_err(),
            Reject::BadRequest,
            "{q}"
        );
    }
}

#[test]
fn unknown_query_param_is_400() {
    let p = "/azure-openai/openai/deployments/d1/chat/completions";
    assert_eq!(
        resolve(&Method::POST, p, Some("api-version=x&foo=y")).unwrap_err(),
        Reject::BadRequest
    );
    let m = resolve(&Method::POST, p, Some("api-version=2024-10-21")).unwrap();
    assert_eq!(
        m.query,
        vec![("api-version".to_string(), "2024-10-21".to_string())]
    );
    assert_eq!(
        resolve(&Method::POST, "/openai/v1/chat/completions", Some("a=b")).unwrap_err(),
        Reject::BadRequest
    );
    assert_eq!(
        resolve(
            &Method::GET,
            "/google-translate/language/translate/v2",
            Some("key=k")
        )
        .unwrap_err(),
        Reject::BadRequest
    );
}

#[test]
fn google_translate_allows_the_sdk_query_params_only() {
    let p = "/google-translate/language/translate/v2";
    let q = Some("format=text&q=a%20b&source=en&target=de");
    let m = resolve(&Method::GET, p, q).unwrap();
    assert_eq!(m.query.len(), 4);
    assert_eq!(resolve(&Method::POST, p, q).unwrap_err(), Reject::NotFound);
    assert_eq!(
        resolve(&Method::GET, p, Some("format=text&key=k")).unwrap_err(),
        Reject::BadRequest
    );
}

#[test]
fn azure_translate_query_params_allowed_and_decoded() {
    let m = resolve(
        &Method::POST,
        "/azure-translate/translate",
        Some("api-version=3.0&from=en&textType=html&to=a%20b"),
    )
    .unwrap();
    assert_eq!(m.query.len(), 4);
    assert_eq!(m.query[3], ("to".to_string(), "a b".to_string()));
}

#[test]
fn repeated_query_param_is_400() {
    for (p, q) in [
        (
            "/azure-openai/openai/deployments/d1/chat/completions",
            "api-version=a&api-version=b",
        ),
        ("/azure-translate/translate", "to=cs&to=de"),
    ] {
        assert_eq!(
            resolve(&Method::POST, p, Some(q)).unwrap_err(),
            Reject::BadRequest,
            "{q}"
        );
    }
}

#[test]
fn model_and_deployment_charset() {
    let ok = |p: &str| resolve(&Method::POST, p, None);
    assert!(ok("/google-ai/v1beta/models/gpt-4.1:generateContent").is_ok());
    assert_eq!(
        ok("/google-ai/v1beta/models/a/b:generateContent").unwrap_err(),
        Reject::NotFound
    );
    assert_eq!(
        ok("/google-ai/v1beta/models/:generateContent").unwrap_err(),
        Reject::NotFound
    );
    assert_eq!(
        ok("/google-ai/v1beta/models/a b:generateContent").unwrap_err(),
        Reject::NotFound
    );
    assert!(ok("/azure-openai/openai/deployments/gpt-4.1/chat/completions").is_ok());
    assert_eq!(
        ok("/azure-openai/openai/deployments/a/b/chat/completions").unwrap_err(),
        Reject::NotFound
    );
}

#[test]
fn dot_segments_are_404() {
    for p in [
        "/azure-openai/openai/deployments/./chat/completions",
        "/azure-openai/openai/deployments/.a/chat/completions",
        "/google-ai/v1beta/models/.:generateContent",
        "/google-ai/v1beta/models/.a:generateContent",
    ] {
        assert_eq!(
            resolve(&Method::POST, p, None).unwrap_err(),
            Reject::NotFound,
            "{p}"
        );
    }
}

#[test]
fn aws_translate_accepts_one_trailing_slash() {
    let m = resolve(&Method::POST, "/aws-translate/", None).unwrap();
    assert_eq!(m.route, RouteId::AwsTranslate);
    assert_eq!(m.upstream_path, "/");
    assert_eq!(
        resolve(&Method::POST, "/aws-translate//", None).unwrap_err(),
        Reject::BadRequest
    );
}
