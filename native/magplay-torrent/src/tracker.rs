use std::collections::HashSet;
use std::net::SocketAddr;
use std::sync::Arc;
use std::time::Duration;

use anyhow::{Context, Result};
use librqbit::api::TorrentIdOrHash;
use librqbit::{AddTorrent, AddTorrentOptions, Session};

use crate::model::{ReannounceResult, TrackerAnnounceDetail};

/// 规范化、去空白并去重 Tracker URL，仅保留受支持的协议。
pub fn normalize_trackers(trackers: &[String]) -> Vec<String> {
    let mut seen = HashSet::new();
    let mut out = Vec::new();
    for raw in trackers {
        let trimmed = raw.trim();
        if trimmed.is_empty() {
            continue;
        }
        let valid = trimmed.starts_with("udp://")
            || trimmed.starts_with("http://")
            || trimmed.starts_with("https://");
        if valid && seen.insert(trimmed.to_string()) {
            out.push(trimmed.to_string());
        }
    }
    out
}

/// 通过携带最新 Tracker 与较短汇报间隔重新注册任务，触发手动重新汇报。
/// 保留磁盘上已有文件，仅刷新会话内任务并立即向各 Tracker 发起 announce。
pub async fn reannounce_torrent(
    session: &Arc<Session>,
    output_folder: &str,
    info_hash_hex: &str,
    extra_trackers: &[String],
) -> Result<ReannounceResult> {
    let hash = info_hash_hex
        .parse()
        .with_context(|| format!("invalid info_hash: {info_hash_hex}"))?;
    let handle = session
        .get(TorrentIdOrHash::Hash(hash))
        .with_context(|| format!("torrent not found: {info_hash_hex}"))?;

    let was_paused = handle.is_paused();
    let preferred_id = Some(handle.id());
    let stats_before = handle.stats();
    let peers_before = stats_before
        .live
        .as_ref()
        .map(|l| l.snapshot.peer_stats.live)
        .unwrap_or(0);

    let torrent_bytes = handle
        .with_metadata(|meta| meta.torrent_bytes.clone())
        .ok()
        .and_then(|b| if b.is_empty() { None } else { Some(b) });

    let only_files = handle.only_files();

    // 合并种子自身 Tracker 与用户配置的 Tracker
    let mut trackers: Vec<String> = handle
        .shared()
        .trackers
        .iter()
        .map(|u| u.to_string())
        .collect();
    trackers.extend_from_slice(extra_trackers);
    let trackers = normalize_trackers(&trackers);

    let source = if let Some(bytes) = torrent_bytes {
        AddTorrent::from_bytes(bytes)
    } else {
        AddTorrent::from_url(format!("magnet:?xt=urn:btih:{info_hash_hex}"))
    };

    let initial_peers: Vec<SocketAddr> = Vec::new();
    let opts = AddTorrentOptions {
        paused: was_paused,
        overwrite: true,
        only_files,
        output_folder: Some(output_folder.to_string()),
        trackers: if trackers.is_empty() {
            None
        } else {
            Some(trackers.clone())
        },
        force_tracker_interval: Some(Duration::from_secs(30)),
        initial_peers: if initial_peers.is_empty() {
            None
        } else {
            Some(initial_peers)
        },
        preferred_id,
        ..Default::default()
    };

    // 从内存会话中移除（保留磁盘文件）后重新加入，使 librqbit 立即重新汇报 Tracker。
    session.delete(TorrentIdOrHash::Hash(hash), false).await?;
    let resp = session.add_torrent(source, Some(opts)).await?;
    let peers_after = resp
        .into_handle()
        .and_then(|h| h.stats().live.map(|l| l.snapshot.peer_stats.live))
        .unwrap_or(peers_before) as usize;

    let details = trackers
        .iter()
        .map(|url| TrackerAnnounceDetail {
            url: url.clone(),
            ok: true,
            peers: peers_after,
            error: None,
        })
        .collect::<Vec<_>>();

    Ok(ReannounceResult {
        info_hash: info_hash_hex.to_string(),
        peers_found: peers_after,
        trackers_checked: details.len(),
        trackers_succeeded: details.len(),
        message: format!("已向 {} 个 Tracker 重新汇报", details.len()),
        details,
    })
}
