use std::collections::VecDeque;
use std::net::SocketAddr;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex};
use std::time::Duration;

use axum::body::Bytes;
use axum::extract::{Request, State};
use axum::http::{HeaderMap, Method, StatusCode};
use axum::response::{IntoResponse, Response};

#[derive(Clone)]
pub enum Behaviour {
    Ok(serde_json::Value),
    Status(u16, String, Vec<(&'static str, String)>),
    EchoKeyInError(u16),
    Redirect(&'static str),
    Delay(Duration),
    Sequence(Arc<Mutex<VecDeque<Behaviour>>>),
}

#[derive(Debug, Clone)]
pub struct Recorded {
    pub method: Method,
    pub path: String,
    pub query: Option<String>,
    pub headers: HeaderMap,
    pub body: Bytes,
}

#[derive(Clone, Default)]
pub struct Recorder {
    requests: Arc<Mutex<Vec<Recorded>>>,
    cancelled: Arc<AtomicBool>,
}

impl Recorder {
    pub fn requests(&self) -> Vec<Recorded> {
        self.requests.lock().unwrap().clone()
    }

    pub fn last(&self) -> Recorded {
        self.requests().pop().expect("a recorded request")
    }

    pub fn cancelled(&self) -> bool {
        self.cancelled.load(Ordering::SeqCst)
    }
}

struct CancelGuard {
    flag: Arc<AtomicBool>,
    armed: bool,
}

impl Drop for CancelGuard {
    fn drop(&mut self) {
        if self.armed {
            self.flag.store(true, Ordering::SeqCst);
        }
    }
}

const KEY_HEADERS: [&str; 5] = [
    "authorization",
    "x-api-key",
    "x-goog-api-key",
    "api-key",
    "ocp-apim-subscription-key",
];

pub fn router(behaviour: Behaviour) -> (axum::Router, Recorder) {
    let recorder = Recorder::default();
    let app = axum::Router::new()
        .fallback(handle)
        .with_state((behaviour, recorder.clone()));
    (app, recorder)
}

pub async fn spawn(behaviour: Behaviour) -> (SocketAddr, Recorder) {
    let (app, recorder) = router(behaviour);
    let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
    let addr = listener.local_addr().unwrap();
    tokio::spawn(async move { axum::serve(listener, app).await.unwrap() });
    (addr, recorder)
}

pub async fn spawn_sequence(behaviours: Vec<Behaviour>) -> (SocketAddr, Recorder) {
    spawn(Behaviour::Sequence(Arc::new(Mutex::new(behaviours.into())))).await
}

async fn handle(
    State((behaviour, recorder)): State<(Behaviour, Recorder)>,
    request: Request,
) -> Response {
    let (parts, body) = request.into_parts();
    let body = axum::body::to_bytes(body, usize::MAX).await.unwrap();
    recorder.requests.lock().unwrap().push(Recorded {
        method: parts.method,
        path: parts.uri.path().to_string(),
        query: parts.uri.query().map(str::to_string),
        headers: parts.headers.clone(),
        body,
    });
    let behaviour = match behaviour {
        Behaviour::Sequence(queue) => {
            let mut queue = queue.lock().unwrap();
            if queue.len() > 1 {
                queue.pop_front().unwrap()
            } else {
                queue[0].clone()
            }
        }
        other => other,
    };
    match behaviour {
        Behaviour::Sequence(_) => unreachable!("nested sequence"),
        Behaviour::Ok(json) => axum::Json(json).into_response(),
        Behaviour::Status(code, body, headers) => {
            let mut response = (StatusCode::from_u16(code).unwrap(), body).into_response();
            for (name, value) in headers {
                response.headers_mut().insert(name, value.parse().unwrap());
            }
            response
        }
        Behaviour::EchoKeyInError(code) => {
            let key = KEY_HEADERS
                .iter()
                .find_map(|h| parts.headers.get(*h))
                .map(|v| v.to_str().unwrap().to_string())
                .unwrap_or_default();
            (
                StatusCode::from_u16(code).unwrap(),
                [("x-request-id", key.clone())],
                axum::Json(serde_json::json!({ "error": format!("Incorrect API key: {key}") })),
            )
                .into_response()
        }
        Behaviour::Redirect(location) => {
            (StatusCode::FOUND, [("location", location)]).into_response()
        }
        Behaviour::Delay(delay) => {
            let mut guard = CancelGuard {
                flag: recorder.cancelled.clone(),
                armed: true,
            };
            tokio::time::sleep(delay).await;
            guard.armed = false;
            "late".into_response()
        }
    }
}
