use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ReannounceRequest {
    pub info_hash: String,
    #[serde(default)]
    pub trackers: Vec<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ReannounceResult {
    pub info_hash: String,
    pub peers_found: usize,
    pub trackers_checked: usize,
    pub trackers_succeeded: usize,
    pub message: String,
    pub details: Vec<TrackerAnnounceDetail>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct TrackerAnnounceDetail {
    pub url: String,
    pub ok: bool,
    pub peers: usize,
    pub error: Option<String>,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
pub struct EngineConfigDto {
    #[serde(default)]
    pub peer_limit: Option<usize>,
    #[serde(default)]
    pub max_request_window: Option<usize>,
    #[serde(default)]
    pub tokio_worker_threads: Option<usize>,
    #[serde(default)]
    pub blocking_worker_threads: Option<usize>,
    #[serde(default)]
    pub concurrent_init_limit: Option<usize>,
    #[serde(default)]
    pub download_bps: Option<u32>,
    #[serde(default)]
    pub upload_bps: Option<u32>,
    #[serde(default)]
    pub enable_dht: Option<bool>,
    #[serde(default)]
    pub enable_lsd: Option<bool>,
    #[serde(default)]
    pub enable_utp: Option<bool>,
    #[serde(default)]
    pub enable_upnp: Option<bool>,
    #[serde(default)]
    pub ipv4_only: Option<bool>,
    #[serde(default)]
    pub listen_port: Option<u16>,
    #[serde(default)]
    pub connect_timeout_sec: Option<u64>,
    #[serde(default)]
    pub client_name_and_version: Option<String>,
    #[serde(default)]
    pub peer_id_prefix: Option<String>,
    #[serde(default)]
    pub blocklist_url: Option<String>,
    #[serde(default)]
    pub allowlist_url: Option<String>,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
pub struct RateLimitsDto {
    #[serde(default)]
    pub download_bps: Option<u32>,
    #[serde(default)]
    pub upload_bps: Option<u32>,
}

#[derive(Debug, Clone, Serialize)]
pub struct EngineStartResult {
    pub ok: bool,
    pub port: u16,
    pub error: Option<String>,
}
