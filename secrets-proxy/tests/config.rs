use secrets_proxy::config::Config;

const SECRET: &str = "s3cr3t-s3cr3t-s3cr3t-s3cr3t-0123";

fn err(toml: &str) -> String {
    format!("{:#}", Config::from_toml(toml).unwrap_err())
}

#[test]
fn accepts_full_config() {
    let cfg = Config::from_toml(&format!(
        r#"
caller_secrets = ["{SECRET}"]
[openai.keys]
openai-high-1 = "sk-x"
[azure_openai.keys.azure-openai-1]
endpoint = "https://example.openai.azure.com"
key = "k"
[deepl]
key = "k:fx"
[aws_translate]
access_key_id = "a"
secret_access_key = "b"
region = "eu-central-1"
[upstreams]
openai = "http://127.0.0.1:1"
"#
    ));
    assert!(cfg.is_ok(), "{:?}", cfg.err());
}

#[test]
fn rejects_empty_secret_list() {
    let msg = err("caller_secrets = []");
    assert!(msg.contains("caller_secrets"), "{msg}");
}

#[test]
fn rejects_secret_under_32_bytes() {
    let short = "x".repeat(31);
    let msg = err(&format!(r#"caller_secrets = ["{short}"]"#));
    assert!(msg.contains("caller_secrets"), "{msg}");
    assert!(!msg.contains(&short), "{msg}");
}

#[test]
fn rejects_bad_key_name() {
    for name in ["OpenAI_1", "nodash", &format!("a-{}", "b".repeat(63))] {
        let msg = err(&format!(
            "caller_secrets = [\"{SECRET}\"]\n[openai.keys]\n\"{name}\" = \"sk-x\"\n"
        ));
        assert!(msg.contains("key name"), "{name}: {msg}");
        assert!(!msg.contains(name), "{name}: {msg}");
    }
}

#[test]
fn accepts_64_char_key_name() {
    let name = format!("a-{}", "b".repeat(62));
    let cfg = Config::from_toml(&format!(
        "caller_secrets = [\"{SECRET}\"]\n[anthropic.keys]\n{name} = \"sk-x\"\n"
    ));
    assert!(cfg.is_ok(), "{:?}", cfg.err());
}

#[test]
fn rejects_http_azure_endpoint_unless_allowed() {
    let toml = |allow: bool| {
        format!(
            "caller_secrets = [\"{SECRET}\"]\nallow_http_upstreams = {allow}\n[azure_openai.keys.azure-openai-1]\nendpoint = \"http://127.0.0.1:1\"\nkey = \"k\"\n"
        )
    };
    assert!(err(&toml(false)).contains("endpoint"));
    assert!(Config::from_toml(&toml(true)).is_ok());
}

#[test]
fn azure_endpoint_errors_do_not_echo_the_name() {
    for endpoint in ["http://127.0.0.1:1", "not a url"] {
        let msg = err(&format!(
            "caller_secrets = [\"{SECRET}\"]\n[azure_openai.keys.sk-very-secret]\nendpoint = \"{endpoint}\"\nkey = \"k\"\n"
        ));
        assert!(msg.contains("endpoint"), "{msg}");
        assert!(!msg.contains("sk-very-secret"), "{msg}");
    }
}

#[test]
fn rejects_unknown_fields() {
    let msg = err(&format!(
        "caller_secrets = [\"{SECRET}\"]\n[deepl]\nkey = \"k\"\nkye = \"x\"\n"
    ));
    assert!(msg.contains("line 4") && msg.contains("kye"), "{msg}");
}

#[test]
fn toml_type_errors_do_not_echo_value() {
    for (toml, leaked) in [
        (
            format!("caller_secrets = [\"{SECRET}\"]\ndeepl = \"leaked-key-value\"\n"),
            "leaked-key-value",
        ),
        (
            "caller_secrets = [12345678901234567890123456789012]\n".to_string(),
            "12345678901234567890123456789012",
        ),
        (
            format!("caller_secrets = [\"{SECRET}\"]\n[openai.keys]\nopenai-1 = 987654321\n"),
            "987654321",
        ),
    ] {
        let msg = err(&toml);
        assert!(!msg.contains(leaked), "{msg}");
    }
}

#[test]
fn api_key_debug_is_redacted() {
    let cfg = Config::from_toml(&format!(
        r#"
caller_secrets = ["{SECRET}"]
[openai.keys]
openai-high-1 = "sk-very-secret-openai"
[azure_openai.keys.azure-openai-1]
endpoint = "https://example.openai.azure.com"
key = "very-secret-azure"
[deepl]
key = "very-secret-deepl:fx"
[aws_translate]
access_key_id = "very-secret-akid"
secret_access_key = "very-secret-sak"
region = "eu-central-1"
"#
    ))
    .unwrap();
    let debug = format!("{cfg:?}");
    for value in [
        SECRET,
        "sk-very-secret-openai",
        "very-secret-azure",
        "very-secret-deepl",
        "very-secret-akid",
        "very-secret-sak",
    ] {
        assert!(!debug.contains(value), "{value} leaked: {debug}");
    }
    assert_eq!(
        cfg.openai.unwrap().keys["openai-high-1"].expose(),
        "sk-very-secret-openai"
    );
}

#[test]
fn rejects_whitespace_caller_secret() {
    let msg = err(&format!(r#"caller_secrets = ["{}"]"#, " ".repeat(40)));
    assert!(msg.contains("caller_secrets"), "{msg}");
    assert!(msg.contains("whitespace"), "{msg}");
}

#[test]
fn rejects_blank_api_key() {
    for (key, line) in [("\"\"", None), ("\" \\t \"", Some("line 3"))] {
        let msg = err(&format!(
            "caller_secrets = [\"{SECRET}\"]\n[deepl]\nkey = {key}\n"
        ));
        if let Some(line) = line {
            assert!(msg.contains(line), "{msg}");
        }
    }
}

#[test]
fn rejects_key_that_is_not_a_header_value() {
    for section in [
        "[deepl]\nkey = \"bad\\u007Fkey-hidden\"\n",
        "[openai.keys]\nopenai-1 = \"bad\\nkey-hidden\"\n",
        "[azure_translate]\nkey = \"k\"\nregion = \"bad\\u0001region-hidden\"\n",
    ] {
        let msg = err(&format!("caller_secrets = [\"{SECRET}\"]\n{section}"));
        assert!(msg.contains("header"), "{msg}");
        assert!(!msg.contains("hidden"), "{msg}");
    }
}
