FROM --platform=$BUILDPLATFORM rust:1.95-bookworm AS build
ARG TARGETARCH
RUN apt-get update \
    && apt-get install -y --no-install-recommends cmake python3-pip ca-certificates \
    && pip3 install --break-system-packages ziglang==0.17.1 \
    && rm -rf /var/lib/apt/lists/* \
    && cargo install --version 0.25.0 --locked cargo-zigbuild \
    && cargo install --version 0.9.3 --locked --features cli cargo-about \
    && rustup target add x86_64-unknown-linux-musl aarch64-unknown-linux-musl
WORKDIR /src
COPY Cargo.toml Cargo.lock about.toml about.hbs ./
COPY src ./src
RUN case "$TARGETARCH" in \
      amd64) T=x86_64-unknown-linux-musl ;; \
      arm64) T=aarch64-unknown-linux-musl ;; \
      *) echo "unsupported arch $TARGETARCH" >&2; exit 1 ;; \
    esac \
    && cargo zigbuild --release --locked --target "$T" --bin secrets-proxy \
    && mkdir /out \
    && cp "target/$T/release/secrets-proxy" /out/ \
    && cargo about generate --locked --fail -o /out/THIRD-PARTY.txt about.hbs

FROM build AS fake-build
ARG TARGETARCH
COPY tests/common/fake_provider.rs ./tests/common/fake_provider.rs
COPY examples ./examples
RUN case "$TARGETARCH" in \
      amd64) T=x86_64-unknown-linux-musl ;; \
      arm64) T=aarch64-unknown-linux-musl ;; \
    esac \
    && cargo zigbuild --release --locked --target "$T" --example fake_provider \
    && mkdir /fake-out \
    && cp "target/$T/release/examples/fake_provider" /fake-out/

FROM scratch AS fake-provider
COPY --from=fake-build /fake-out/fake_provider /fake_provider
USER 65532:65532
EXPOSE 8081
ENTRYPOINT ["/fake_provider"]

FROM scratch
COPY --from=build /etc/ssl/certs/ca-certificates.crt /etc/ssl/certs/ca-certificates.crt
COPY --from=build /out/secrets-proxy /secrets-proxy
COPY --from=build /out/THIRD-PARTY.txt /licenses/THIRD-PARTY.txt
ENV SSL_CERT_FILE=/etc/ssl/certs/ca-certificates.crt
USER 65532:65532
EXPOSE 8080 9090
ENTRYPOINT ["/secrets-proxy"]
