mod common;

use std::time::{Duration, Instant};

use common::fake_provider::{self, Behaviour};
use common::*;

const CLIENTS: usize = 500;
const CALLS: usize = 20;

async fn p99(url: String, headers: Vec<(&'static str, String)>) -> Duration {
    let client = reqwest::Client::builder()
        .pool_max_idle_per_host(CLIENTS)
        .build()
        .unwrap();
    let tasks: Vec<_> = (0..CLIENTS)
        .map(|i| {
            let (client, url, headers) = (client.clone(), url.clone(), headers.clone());
            tokio::spawn(async move {
                // Connecting 500 sockets at once overflows the macOS listen backlog (128).
                tokio::time::sleep(Duration::from_micros(300 * i as u64)).await;
                let mut samples = Vec::with_capacity(CALLS);
                for _ in 0..CALLS {
                    let mut req = client.post(&url).body("{}");
                    for (k, v) in &headers {
                        req = req.header(*k, v);
                    }
                    let start = Instant::now();
                    let res = req.send().await.unwrap();
                    assert!(res.status().is_success());
                    res.bytes().await.unwrap();
                    samples.push(start.elapsed());
                }
                samples
            })
        })
        .collect();
    let mut all = Vec::new();
    for t in tasks {
        all.extend(t.await.unwrap());
    }
    all.sort();
    all[all.len() * 99 / 100]
}

#[tokio::test(flavor = "multi_thread")]
#[ignore]
async fn overhead_p99_under_5ms_with_500_in_flight() {
    let (fake, _) = fake_provider::spawn(Behaviour::Delay(Duration::from_millis(50))).await;
    let proxy = spawn_proxy(&full_config(fake)).await;

    let direct = p99(format!("http://{fake}/v1/chat/completions"), vec![]).await;
    let proxied = p99(
        format!("http://{proxy}/openai/v1/chat/completions"),
        vec![
            ("x-tolgee-proxy-secret", SECRET_A.to_string()),
            ("authorization", "Bearer openai-high-1".to_string()),
        ],
    )
    .await;
    let overhead = proxied.saturating_sub(direct);
    println!("p99 direct={direct:?} proxied={proxied:?} overhead={overhead:?}");
    assert!(overhead < Duration::from_millis(5), "overhead {overhead:?}");
}
