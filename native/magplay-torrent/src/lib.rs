pub mod model;
pub mod tracker;

use std::ffi::{CStr, CString, c_char};
use std::net::SocketAddr;
use std::path::PathBuf;
use std::sync::{Arc, OnceLock};

use anyhow::{Context, Result};
use axum::serve::Listener;
use jni::JNIEnv;
use jni::objects::{JClass, JString};
use jni::sys::{jint, jstring};
use librqbit::http_api::{HttpApi, HttpApiOptions};
use librqbit::{DhtSessionConfig, Session, SessionOptions};
use librqbit_dualstack_sockets::TcpListener;
use tokio::runtime::Runtime;
use tokio::sync::Mutex;
use tokio::task::JoinHandle;

use crate::model::{EngineStartResult, ReannounceRequest};
use crate::tracker::{normalize_trackers, reannounce_torrent};

struct EngineInstance {
    port: u16,
    download_dir: String,
    session: Arc<Session>,
    server_task: JoinHandle<()>,
    default_trackers: Vec<String>,
}

struct EngineState {
    runtime: Runtime,
    instance: Mutex<Option<EngineInstance>>,
}

static ENGINE: OnceLock<EngineState> = OnceLock::new();

fn engine_state() -> Result<&'static EngineState> {
    if let Some(state) = ENGINE.get() {
        return Ok(state);
    }
    let runtime = Runtime::new().context("failed to create tokio runtime")?;
    let state = EngineState {
        runtime,
        instance: Mutex::new(None),
    };
    Ok(ENGINE.get_or_init(|| state))
}

pub async fn start_engine(download_dir: String, trackers: Vec<String>) -> Result<u16> {
    let state = engine_state()?;
    let mut guard = state.instance.lock().await;
    if let Some(existing) = guard.as_ref() {
        return Ok(existing.port);
    }

    let output_dir = PathBuf::from(&download_dir);
    std::fs::create_dir_all(&output_dir)
        .with_context(|| format!("failed to create download dir: {download_dir}"))?;

    let mut session_opts = SessionOptions::default();
    // Android/iOS 无可写 $HOME，必须关闭 DHT 磁盘持久化与 LSD 多播以免会话初始化失败
    session_opts.persistence = None;
    session_opts.dht = Some(DhtSessionConfig {
        persistence: None,
        port: None,
        ..Default::default()
    });
    session_opts.disable_local_service_discovery = true;
    session_opts.trackers = normalize_trackers(&trackers)
        .into_iter()
        .filter_map(|s| url::Url::parse(&s).ok())
        .collect();

    let session = Session::new_with_opts(output_dir, session_opts)
        .await
        .context("failed to create librqbit session")?;

    let listener = TcpListener::bind_tcp(
        "127.0.0.1:0".parse::<SocketAddr>()?,
        Default::default(),
    )
    .context("failed to bind loopback HTTP port")?;
    let port = listener.local_addr()?.0.port();

    let http_api = HttpApi::new(
        librqbit::api::Api::new(session.clone(), None, None),
        Some(HttpApiOptions {
            read_only: false,
            allow_create: true,
            ..Default::default()
        }),
    );

    let server_task = tokio::spawn(async move {
        let _ = http_api.make_http_api_and_run(listener, None).await;
    });

    *guard = Some(EngineInstance {
        port,
        download_dir,
        session,
        server_task,
        default_trackers: normalize_trackers(&trackers),
    });

    Ok(port)
}

pub async fn stop_engine() {
    let Ok(state) = engine_state() else {
        return;
    };
    let mut guard = state.instance.lock().await;
    if let Some(instance) = guard.take() {
        instance.server_task.abort();
        instance.session.stop().await;
    }
}

pub async fn trigger_reannounce(info_hash: String, trackers: Vec<String>) -> Result<String> {
    let state = engine_state()?;
    let guard = state.instance.lock().await;
    let instance = guard
        .as_ref()
        .context("torrent engine is not running")?;

    let merged = if trackers.is_empty() {
        instance.default_trackers.clone()
    } else {
        trackers
    };
    let result = reannounce_torrent(
        &instance.session,
        &instance.download_dir,
        &info_hash,
        &merged,
    )
    .await?;
    Ok(serde_json::to_string(&result)?)
}

fn start_engine_json(download_dir: &str, trackers_json: &str) -> EngineStartResult {
    let trackers: Vec<String> = serde_json::from_str(trackers_json).unwrap_or_default();
    let result = engine_state().and_then(|s| s.runtime.block_on(start_engine(download_dir.to_string(), trackers)));
    match result {
        Ok(port) => EngineStartResult {
            ok: true,
            port,
            error: None,
        },
        Err(err) => EngineStartResult {
            ok: false,
            port: 0,
            error: Some(format!("{err:#}")),
        },
    }
}

fn reannounce_json(request_json: &str) -> String {
    let parsed: Result<ReannounceRequest> =
        serde_json::from_str(request_json).context("invalid reannounce request JSON");
    let result = parsed.and_then(|req| {
        let state = engine_state()?;
        state
            .runtime
            .block_on(trigger_reannounce(req.info_hash, req.trackers))
    });
    match result {
        Ok(json) => json,
        Err(err) => serde_json::json!({
            "ok": false,
            "error": format!("{err:#}")
        })
        .to_string(),
    }
}

// ---------- C-ABI 导出接口（供 iOS C-Interop 与原生调用方使用） ----------

#[unsafe(no_mangle)]
pub extern "C" fn magplay_engine_start(
    download_dir: *const c_char,
    trackers_json: *const c_char,
) -> *mut c_char {
    let dir = unsafe { cstr_to_str(download_dir) };
    let trackers = unsafe { cstr_to_str(trackers_json) };
    let json = serde_json::to_string(&start_engine_json(dir, trackers))
        .unwrap_or_else(|e| format!("{{\"ok\":false,\"port\":0,\"error\":\"{e}\"}}"));
    CString::new(json).expect("json without nul").into_raw()
}

#[unsafe(no_mangle)]
pub extern "C" fn magplay_engine_stop() {
    if let Ok(state) = engine_state() {
        state.runtime.block_on(stop_engine());
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn magplay_engine_port() -> u16 {
    let Ok(state) = engine_state() else {
        return 0;
    };
    state
        .runtime
        .block_on(async { state.instance.lock().await.as_ref().map(|i| i.port).unwrap_or(0) })
}

#[unsafe(no_mangle)]
pub extern "C" fn magplay_reannounce(request_json: *const c_char) -> *mut c_char {
    let req = unsafe { cstr_to_str(request_json) };
    let json = reannounce_json(req);
    CString::new(json).expect("json without nul").into_raw()
}

#[unsafe(no_mangle)]
pub extern "C" fn magplay_free_string(ptr: *mut c_char) {
    if !ptr.is_null() {
        unsafe {
            let _ = CString::from_raw(ptr);
        }
    }
}

unsafe fn cstr_to_str<'a>(ptr: *const c_char) -> &'a str {
    if ptr.is_null() {
        ""
    } else {
        unsafe { CStr::from_ptr(ptr).to_str().unwrap_or("") }
    }
}

// ---------- JNI 导出接口（供 Android 与 Desktop JVM 使用） ----------

#[unsafe(no_mangle)]
pub extern "system" fn Java_top_phj233_magplay_engine_NativeRqbit_nativeStart(
    mut env: JNIEnv,
    _class: JClass,
    download_dir: JString,
    trackers_json: JString,
) -> jstring {
    let dir: String = env
        .get_string(&download_dir)
        .map(|s| s.into())
        .unwrap_or_default();
    let trackers: String = env
        .get_string(&trackers_json)
        .map(|s| s.into())
        .unwrap_or_else(|_| "[]".to_string());
    let json = serde_json::to_string(&start_engine_json(&dir, &trackers))
        .unwrap_or_else(|e| format!("{{\"ok\":false,\"port\":0,\"error\":\"{e}\"}}"));
    env.new_string(json).expect("jni string").into_raw()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_top_phj233_magplay_engine_NativeRqbit_nativeStop(
    _env: JNIEnv,
    _class: JClass,
) {
    magplay_engine_stop();
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_top_phj233_magplay_engine_NativeRqbit_nativePort(
    _env: JNIEnv,
    _class: JClass,
) -> jint {
    magplay_engine_port() as jint
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_top_phj233_magplay_engine_NativeRqbit_nativeReannounce(
    mut env: JNIEnv,
    _class: JClass,
    request_json: JString,
) -> jstring {
    let req: String = env
        .get_string(&request_json)
        .map(|s| s.into())
        .unwrap_or_default();
    let json = reannounce_json(&req);
    env.new_string(json).expect("jni string").into_raw()
}
