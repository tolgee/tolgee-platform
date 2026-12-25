# secrets-proxy

A small Rust reverse proxy that holds LLM and machine translation API keys so Tolgee never does.
Tolgee sends key names plus a shared caller secret; the proxy swaps in the real key and forwards the call.
Published as `tolgee/secrets-proxy` (linux/amd64, linux/arm64).

User documentation: `platform/self_hosting/secrets_proxy.mdx` in the documentation repo (to be written).

## Tests

```bash
cargo test
cargo clippy --all-targets -- -D warnings
cargo fmt --check
```

Load check (p99 overhead under 5 ms at 500 concurrent clients, 50 ms upstream delay):

```bash
cargo test --release --test load -- --ignored --nocapture
```

## Fake provider

Answers every request with `{"ok":true}`. Listens on `0.0.0.0:$PORT` (default 8081).

```bash
cargo run --example fake_provider
docker build --target fake-provider -t fake-provider .
```

## Image

```bash
docker build -t secrets-proxy .
docker run --rm --read-only -v "$PWD/config.toml:/etc/secrets-proxy/config.toml:ro" -p 8080:8080 secrets-proxy
```
