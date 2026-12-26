pub mod model;
pub mod storage_cache;
pub mod tracker;

use std::ffi::{CStr, CString, c_char};
use std::net::{Ipv4Addr, Ipv6Addr, SocketAddr};
use std::num::{NonZeroU32, NonZeroUsize};
use std::path::PathBuf;
use std::sync::{Arc, OnceLock};
use std::time::Duration;

use anyhow::{Context, Result};
use axum::serve::Listener;
use jni::JNIEnv;
use jni::objects::{JClass, JString};
use jni::sys::{jint, jstring};
use librqbit::dht::DhtPersistenceConfig;
use librqbit::http_api::{HttpApi, HttpApiOptions};
use librqbit::limits::LimitsConfig;
use librqbit::storage::StorageFactoryExt;
use librqbit::{
    ConnectionOptions, DhtSessionConfig, ListenerMode, ListenerOptions, PeerConnectionOptions,
    Session, SessionOptions, SessionPersistenceConfig, generate_peer_id,
};
use librqbit_dualstack_sockets::TcpListener;
use librqbit_utp::SocketOpts as UtpSocketOpts;
use tokio::runtime::{Builder, Runtime};
use tokio::sync::Mutex;
use tokio::task::JoinHandle;

use crate::model::{EngineConfigDto, EngineStartResult, RateLimitsDto, ReannounceRequest};
use crate::storage_cache::CachedStorageFactory;
use crate::tracker::{normalize_trackers, probe_trackers_only, reannounce_torrent};

struct EngineInstance {
    port: u16,
    download_dir: String,
    session: Arc<Session>,
    server_task: JoinHandle<()>,
    default_trackers: Vec<String>,
}

struct RuntimeHolder {
    worker_threads: usize,
    runtime: Runtime,
}

struct EngineState {
    runtime: std::sync::Mutex<Option<RuntimeHolder>>,
    instance: Mutex<Option<EngineInstance>>,
}

static ENGINE: OnceLock<EngineState> = OnceLock::new();

fn engine_state() -> &'static EngineState {
    ENGINE.get_or_init(|| EngineState {
        runtime: std::sync::Mutex::new(None),
        instance: Mutex::new(None),
    })
}

fn build_runtime(worker_threads: usize) -> Result<Runtime> {
    let mut builder = Builder::new_multi_thread();
    builder.enable_all();
    if worker_threads > 0 {
        builder.worker_threads(worker_threads.clamp(1, 32));
    }
    builder.build().context("failed to create tokio runtime")
}

/// 获取指定线程数的 Tokio Runtime；若当前无运行实例且线程数变化，则安全重建以使设置真正生效。
fn with_runtime<T>(desired_threads: Option<usize>, f: impl FnOnce(&Runtime) -> T) -> Result<T> {
    let state = engine_state();
    let mut guard = state
        .runtime
        .lock()
        .map_err(|_| anyhow::anyhow!("engine runtime mutex poisoned"))?;
    let target = desired_threads.unwrap_or(0);
    let needs_rebuild = match guard.as_ref() {
        None => true,
        Some(holder) => desired_threads.is_some() && holder.worker_threads != target,
    };
    if needs_rebuild {
        // drop 旧 runtime 前须确保没有运行中的 EngineInstance
        let rt = build_runtime(target)?;
        *guard = Some(RuntimeHolder {
            worker_threads: target,
            runtime: rt,
        });
    }
    let holder = guard.as_ref().expect("runtime initialized");
    Ok(f(&holder.runtime))
}

fn install_panic_hook(log_dir: &str) {
    static HOOK_SET: OnceLock<()> = OnceLock::new();
    let dir = log_dir.to_string();
    HOOK_SET.get_or_init(|| {
        let log_path = PathBuf::from(dir).join(".magplay_panic.log");
        let default_hook = std::panic::take_hook();
        std::panic::set_hook(Box::new(move |info| {
            let msg = format!("{info}\n");
            let _ = std::fs::OpenOptions::new()
                .create(true)
                .append(true)
                .open(&log_path)
                .and_then(|mut f| std::io::Write::write_all(&mut f, msg.as_bytes()));
            default_hook(info);
        }));
    });
}

fn to_nonzero_bps(bps: Option<u32>) -> Option<NonZeroU32> {
    bps.and_then(NonZeroU32::new)
}

pub async fn start_engine(
    download_dir: String,
    trackers: Vec<String>,
    config: EngineConfigDto,
) -> Result<u16> {
    install_panic_hook(&download_dir);
    let state = engine_state();
    let mut guard = state.instance.lock().await;
    if let Some(existing) = guard.as_ref() {
        return Ok(existing.port);
    }

    let output_dir = PathBuf::from(&download_dir);
    std::fs::create_dir_all(&output_dir)
        .with_context(|| format!("failed to create download dir: {download_dir}"))?;

    // 启用基于可写下载目录的 JSON 会话持久化、fastresume 与 DHT 路由表持久化，
    // 不依赖 $HOME 即可在 Android/Desktop/iOS 全平台热启动 DHT 并保留已下载分片。
    let persistence_dir = output_dir.join(".magplay_session");
    std::fs::create_dir_all(&persistence_dir)
        .with_context(|| format!("failed to create session dir: {}", persistence_dir.display()))?;
    let dht_state_file = persistence_dir.join("dht.json");
    let enable_dht = config.enable_dht.unwrap_or(true);
    let enable_lsd = config.enable_lsd.unwrap_or(true);
    let enable_utp = config.enable_utp.unwrap_or(true);
    let enable_upnp = config.enable_upnp.unwrap_or(true);
    let ipv4_only = config.ipv4_only.unwrap_or(false);
    let listen_port = config.listen_port.filter(|&p| p >= 1024).unwrap_or(0);
    let listen_addr: SocketAddr = if ipv4_only {
        (Ipv4Addr::UNSPECIFIED, listen_port).into()
    } else {
        (Ipv6Addr::UNSPECIFIED, listen_port).into()
    };
    let peer_limit = config.peer_limit.filter(|&v| v > 0).map(|v| v.clamp(8, 512));
    let max_window = config.max_request_window.filter(|&v| v > 0).map(|v| v.clamp(16, 1024));
    let connect_timeout = config
        .connect_timeout_sec
        .filter(|&v| v > 0)
        .map(|v| Duration::from_secs(v.clamp(3, 30)));

    let blocklist_url = config
        .blocklist_url
        .as_deref()
        .map(str::trim)
        .filter(|s| s.starts_with("http://") || s.starts_with("https://"))
        .map(str::to_string);
    let allowlist_url = config
        .allowlist_url
        .as_deref()
        .map(str::trim)
        .filter(|s| s.starts_with("http://") || s.starts_with("https://"))
        .map(str::to_string);
    let has_ip_lists = blocklist_url.is_some() || allowlist_url.is_some();

    let build_opts = |include_ip_lists: bool| -> SessionOptions {
        let mut session_opts = SessionOptions::default();
        session_opts.persistence = Some(SessionPersistenceConfig::Json {
            folder: Some(persistence_dir.clone()),
        });
        session_opts.default_storage_factory = Some(CachedStorageFactory::default().boxed());
        session_opts.fastresume = true;
        session_opts.ipv4_only = ipv4_only;
        session_opts.dht = if enable_dht {
            Some(DhtSessionConfig {
                bootstrap_addrs: Some(vec![
                    "dht.transmissionbt.com:6881".to_string(),
                    "dht.libtorrent.org:25401".to_string(),
                    "router.bittorrent.com:6881".to_string(),
                    "router.utorrent.com:6881".to_string(),
                    "dht.aelitis.com:6881".to_string(),
                    "router.silotis.us:6881".to_string(),
                ]),
                persistence: Some(DhtPersistenceConfig {
                    config_filename: Some(dht_state_file.clone()),
                    ..Default::default()
                }),
                port: None,
            })
        } else {
            None
        };
        let utp_opts = enable_utp.then(|| UtpSocketOpts {
            disable_nagle: true,
            vsock_tx_bufsize_bytes_initial: NonZeroUsize::new(128 * 1024),
            max_live_vsocks: peer_limit.and_then(|v| NonZeroUsize::new(v.clamp(64, 512))),
            dont_wait_for_lastack: true,
            ..Default::default()
        });
        session_opts.listen = Some(ListenerOptions {
            mode: if enable_utp {
                ListenerMode::TcpAndUtp
            } else {
                ListenerMode::TcpOnly
            },
            listen_addr,
            enable_upnp_port_forwarding: enable_upnp,
            utp_opts,
            ipv4_only,
            ..Default::default()
        });
        session_opts.disable_local_service_discovery = !enable_lsd;
        // 允许用户切换常见客户端标识与 Azureus 风格 Peer ID 前缀以改善部分 Tracker/Peer 兼容性
        if let Some(name) = config
            .client_name_and_version
            .as_deref()
            .map(str::trim)
            .filter(|s| !s.is_empty())
        {
            session_opts.client_name_and_version = Some(name.to_string());
        }
        if let Some(prefix) = config
            .peer_id_prefix
            .as_deref()
            .map(str::trim)
            .filter(|s| s.len() == 8)
        {
            session_opts.peer_id = Some(generate_peer_id(prefix.as_bytes()));
        }
        session_opts.trackers = normalize_trackers(&trackers)
            .into_iter()
            .filter_map(|s| url::Url::parse(&s).ok())
            .collect();
        session_opts.peer_limit = peer_limit;
        session_opts.runtime_worker_threads = config
            .blocking_worker_threads
            .filter(|&v| v > 0)
            .map(|v| v.clamp(1, 64));
        session_opts.concurrent_init_limit = config
            .concurrent_init_limit
            .filter(|&v| v > 0)
            .map(|v| v.clamp(1, 32));
        session_opts.ratelimits = LimitsConfig {
            download_bps: to_nonzero_bps(config.download_bps),
            upload_bps: to_nonzero_bps(config.upload_bps),
        };
        // 放宽读写超时避免移动网络或暂时繁忙的做种节点被误判断开，并缩短保活间隔维持 NAT 映射
        session_opts.connect = Some(ConnectionOptions {
            peer_opts: Some(PeerConnectionOptions {
                max_request_window: max_window,
                connect_timeout,
                read_write_timeout: Some(Duration::from_secs(35)),
                keep_alive_interval: Some(Duration::from_secs(45)),
            }),
            ..Default::default()
        });
        if include_ip_lists {
            session_opts.blocklist_url = blocklist_url.clone();
            session_opts.allowlist_url = allowlist_url.clone();
        }
        session_opts
    };

    let session = match Session::new_with_opts(output_dir.clone(), build_opts(true)).await {
        Ok(s) => s,
        Err(err) if has_ip_lists => {
            let msg = format!("{err:#}");
            if msg.contains("blocklist") || msg.contains("allowlist") {
                // IP 过滤列表地址不可达时降级跳过，避免离线或死链阻塞整个引擎启动
                Session::new_with_opts(output_dir, build_opts(false))
                    .await
                    .context("failed to create librqbit session without ip lists")?
            } else {
                return Err(err).context("failed to create librqbit session");
            }
        }
        Err(err) => return Err(err).context("failed to create librqbit session"),
    };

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
    let state = engine_state();
    let mut guard = state.instance.lock().await;
    if let Some(instance) = guard.take() {
        instance.server_task.abort();
        instance.session.stop().await;
    }
}

pub async fn update_rate_limits(limits: RateLimitsDto) -> Result<()> {
    let state = engine_state();
    let guard = state.instance.lock().await;
    if let Some(instance) = guard.as_ref() {
        instance
            .session
            .ratelimits
            .set_download_bps(to_nonzero_bps(limits.download_bps));
        instance
            .session
            .ratelimits
            .set_upload_bps(to_nonzero_bps(limits.upload_bps));
    }
    Ok(())
}

pub async fn trigger_reannounce(info_hash: String, trackers: Vec<String>) -> Result<String> {
    let (session, download_dir, default_trackers) = {
        let state = engine_state();
        let guard = state.instance.lock().await;
        let instance = guard
            .as_ref()
            .context("torrent engine is not running")?;
        (
            instance.session.clone(),
            instance.download_dir.clone(),
            instance.default_trackers.clone(),
        )
    };

    let merged = if trackers.is_empty() {
        default_trackers
    } else {
        trackers
    };
    let result = reannounce_torrent(&session, &download_dir, &info_hash, &merged).await?;
    Ok(serde_json::to_string(&result)?)
}

pub async fn trigger_probe_trackers(info_hash: String, trackers: Vec<String>) -> Result<String> {
    let merged = if trackers.is_empty() {
        let state = engine_state();
        let guard = state.instance.lock().await;
        guard
            .as_ref()
            .map(|i| i.default_trackers.clone())
            .unwrap_or_default()
    } else {
        trackers
    };
    let result = probe_trackers_only(&info_hash, &merged).await?;
    Ok(serde_json::to_string(&result)?)
}

fn probe_trackers_json(request_json: &str) -> String {
    let parsed: Result<ReannounceRequest> =
        serde_json::from_str(request_json).context("invalid probe request JSON");
    let result = parsed.and_then(|req| {
        with_runtime(None, |rt| {
            rt.block_on(trigger_probe_trackers(req.info_hash, req.trackers))
        })?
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

fn start_engine_json(download_dir: &str, trackers_json: &str, config_json: &str) -> EngineStartResult {
    let trackers: Vec<String> = serde_json::from_str(trackers_json).unwrap_or_default();
    let config: EngineConfigDto = serde_json::from_str(config_json).unwrap_or_default();
    let desired_threads = Some(config.tokio_worker_threads.unwrap_or(0));
    let result = with_runtime(desired_threads, |rt| {
        rt.block_on(start_engine(download_dir.to_string(), trackers, config))
    })
    .and_then(|r| r);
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

fn update_limits_json(limits_json: &str) {
    let limits: RateLimitsDto = serde_json::from_str(limits_json).unwrap_or_default();
    let _ = with_runtime(None, |rt| rt.block_on(update_rate_limits(limits)));
}

fn reannounce_json(request_json: &str) -> String {
    let parsed: Result<ReannounceRequest> =
        serde_json::from_str(request_json).context("invalid reannounce request JSON");
    let result = parsed.and_then(|req| {
        with_runtime(None, |rt| {
            rt.block_on(trigger_reannounce(req.info_hash, req.trackers))
        })?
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
    config_json: *const c_char,
) -> *mut c_char {
    let dir = unsafe { cstr_to_str(download_dir) };
    let trackers = unsafe { cstr_to_str(trackers_json) };
    let config = unsafe { cstr_to_str(config_json) };
    let json = serde_json::to_string(&start_engine_json(dir, trackers, config))
        .unwrap_or_else(|e| format!("{{\"ok\":false,\"port\":0,\"error\":\"{e}\"}}"));
    CString::new(json).expect("json without nul").into_raw()
}

#[unsafe(no_mangle)]
pub extern "C" fn magplay_engine_update_limits(limits_json: *const c_char) {
    let limits = unsafe { cstr_to_str(limits_json) };
    update_limits_json(limits);
}

#[unsafe(no_mangle)]
pub extern "C" fn magplay_engine_stop() {
    let _ = with_runtime(None, |rt| rt.block_on(stop_engine()));
}

#[unsafe(no_mangle)]
pub extern "C" fn magplay_engine_port() -> u16 {
    let state = engine_state();
    with_runtime(None, |rt| {
        rt.block_on(async { state.instance.lock().await.as_ref().map(|i| i.port).unwrap_or(0) })
    })
    .unwrap_or(0)
}

#[unsafe(no_mangle)]
pub extern "C" fn magplay_probe_trackers(request_json: *const c_char) -> *mut c_char {
    let req = unsafe { cstr_to_str(request_json) };
    let json = probe_trackers_json(req);
    CString::new(json).expect("json without nul").into_raw()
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

#[cfg(target_os = "android")]
#[unsafe(no_mangle)]
pub extern "system" fn Java_top_phj233_magplay_engine_NativeRqbit_nativeInitTls(
    raw_env: *mut jni::sys::JNIEnv,
    _class: JClass,
    context: jni::sys::jobject,
) {
    let mut env = unsafe { jni022::EnvUnowned::from_raw(raw_env.cast()) };
    let _ = env.with_env(|env| -> Result<(), jni022::errors::Error> {
        let ctx = unsafe { jni022::objects::JObject::from_raw(env, context.cast()) };
        rustls_platform_verifier::android::init_with_env(env, ctx)
    });
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_top_phj233_magplay_engine_NativeRqbit_nativeStart(
    mut env: JNIEnv,
    _class: JClass,
    download_dir: JString,
    trackers_json: JString,
    config_json: JString,
) -> jstring {
    let dir: String = env
        .get_string(&download_dir)
        .map(|s| s.into())
        .unwrap_or_default();
    let trackers: String = env
        .get_string(&trackers_json)
        .map(|s| s.into())
        .unwrap_or_else(|_| "[]".to_string());
    let config: String = env
        .get_string(&config_json)
        .map(|s| s.into())
        .unwrap_or_else(|_| "{}".to_string());
    let json = serde_json::to_string(&start_engine_json(&dir, &trackers, &config))
        .unwrap_or_else(|e| format!("{{\"ok\":false,\"port\":0,\"error\":\"{e}\"}}"));
    env.new_string(json).expect("jni string").into_raw()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_top_phj233_magplay_engine_NativeRqbit_nativeUpdateLimits(
    mut env: JNIEnv,
    _class: JClass,
    limits_json: JString,
) {
    let limits: String = env
        .get_string(&limits_json)
        .map(|s| s.into())
        .unwrap_or_else(|_| "{}".to_string());
    update_limits_json(&limits);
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
pub extern "system" fn Java_top_phj233_magplay_engine_NativeRqbit_nativeProbeTrackers(
    mut env: JNIEnv,
    _class: JClass,
    request_json: JString,
) -> jstring {
    let req: String = env
        .get_string(&request_json)
        .map(|s| s.into())
        .unwrap_or_default();
    let json = probe_trackers_json(&req);
    env.new_string(json).expect("jni string").into_raw()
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
