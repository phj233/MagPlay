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

#[derive(Debug, Clone, Serialize)]
pub struct EngineStartResult {
    pub ok: bool,
    pub port: u16,
    pub error: Option<String>,
}
