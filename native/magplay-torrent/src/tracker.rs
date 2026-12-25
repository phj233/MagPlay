use std::collections::HashSet;
use std::net::{IpAddr, Ipv4Addr, Ipv6Addr, SocketAddr};
use std::sync::Arc;
use std::sync::atomic::{AtomicU64, Ordering};
use std::time::{Duration, SystemTime, UNIX_EPOCH};

use anyhow::{Context, Result, bail};
use librqbit::api::TorrentIdOrHash;
use librqbit::{AddTorrent, AddTorrentOptions, Session};
use tokio::net::{UdpSocket, lookup_host};
use tokio::sync::Semaphore;
use tokio::task::JoinSet;
use tokio::time::timeout;
use url::Url;

use crate::model::{ReannounceResult, TrackerAnnounceDetail};

const UDP_CONNECT_MAGIC: u64 = 0x41727101980;
const UDP_ACTION_CONNECT: u32 = 0;
const UDP_ACTION_ANNOUNCE: u32 = 1;
const UDP_ACTION_ERROR: u32 = 3;
const PROBE_TIMEOUT: Duration = Duration::from_secs(4);
const MAX_CONCURRENT_PROBES: usize = 12;
const ANNOUNCE_PORT: u16 = 6881;

static TX_COUNTER: AtomicU64 = AtomicU64::new(1);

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

/// 并发向每个 Tracker 发起真实 BEP-3/BEP-15 announce 探测，返回逐条结果与去重后的真实节点地址。
/// 不修改或重启会话内已有任务，可供解析/起播后自动探测及手动重新汇报复用。
pub async fn probe_trackers(
    info_hash_hex: &str,
    trackers: &[String],
) -> Result<(Vec<TrackerAnnounceDetail>, Vec<SocketAddr>)> {
    let info_hash = parse_info_hash_hex(info_hash_hex)?;
    let normalized = normalize_trackers(trackers);
    if normalized.is_empty() {
        return Ok((Vec::new(), Vec::new()));
    }

    let client = reqwest::Client::builder()
        .timeout(PROBE_TIMEOUT)
        .user_agent("MagPlay/0.1")
        .build()
        .context("failed to build HTTP tracker client")?;

    let semaphore = Arc::new(Semaphore::new(MAX_CONCURRENT_PROBES));
    let mut join_set = JoinSet::new();

    for (index, url_str) in normalized.into_iter().enumerate() {
        let sem = semaphore.clone();
        let http = client.clone();
        join_set.spawn(async move {
            let _permit = sem.acquire_owned().await.ok();
            let res = if url_str.starts_with("udp://") {
                announce_udp(&url_str, info_hash).await
            } else {
                announce_http(&http, &url_str, info_hash).await
            };
            match res {
                Ok(addrs) => (
                    index,
                    TrackerAnnounceDetail {
                        url: url_str,
                        ok: true,
                        peers: addrs.len(),
                        error: None,
                    },
                    addrs,
                ),
                Err(err) => (
                    index,
                    TrackerAnnounceDetail {
                        url: url_str,
                        ok: false,
                        peers: 0,
                        error: Some(short_error(&err)),
                    },
                    Vec::new(),
                ),
            }
        });
    }

    let mut ordered = Vec::new();
    let mut unique_peers = HashSet::new();
    while let Some(joined) = join_set.join_next().await {
        if let Ok((index, detail, addrs)) = joined {
            for addr in addrs {
                unique_peers.insert(addr);
            }
            ordered.push((index, detail));
        }
    }
    ordered.sort_by_key(|(idx, _)| *idx);
    let details = ordered.into_iter().map(|(_, d)| d).collect();
    Ok((details, unique_peers.into_iter().collect()))
}

/// 仅执行非破坏性并发 Tracker 探测，不影响正在边下边播的任务。
pub async fn probe_trackers_only(
    info_hash_hex: &str,
    trackers: &[String],
) -> Result<ReannounceResult> {
    let (details, unique_peers) = probe_trackers(info_hash_hex, trackers).await?;
    let succeeded = details.iter().filter(|d| d.ok).count();
    Ok(ReannounceResult {
        info_hash: info_hash_hex.to_string(),
        peers_found: unique_peers.len(),
        trackers_checked: details.len(),
        trackers_succeeded: succeeded,
        message: format!(
            "已检测 {} 个 Tracker，{} 个可用，发现 {} 个节点",
            details.len(),
            succeeded,
            unique_peers.len()
        ),
        details,
    })
}

/// 并发探测各 Tracker 的真实状态与节点列表，并将新节点注入会话任务触发重新汇报。
/// 保留磁盘上已有文件与原有多文件子目录。
pub async fn reannounce_torrent(
    session: &Arc<Session>,
    fallback_output_folder: &str,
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
    let peers_before = handle
        .stats()
        .live
        .as_ref()
        .map(|l| l.snapshot.peer_stats.live)
        .unwrap_or(0) as usize;
    let output_folder = handle
        .output_folder()
        .to_str()
        .filter(|s| !s.is_empty())
        .unwrap_or(fallback_output_folder)
        .to_string();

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

    // 真实并发向每个 Tracker 发起 announce，获取各自独立状态与可注入的节点地址
    let (details, discovered_peers) = probe_trackers(info_hash_hex, &trackers).await?;
    let succeeded = details.iter().filter(|d| d.ok).count();

    let source = if let Some(bytes) = torrent_bytes {
        AddTorrent::from_bytes(bytes)
    } else {
        AddTorrent::from_url(format!("magnet:?xt=urn:btih:{info_hash_hex}"))
    };

    let opts = AddTorrentOptions {
        paused: was_paused,
        overwrite: true,
        only_files,
        output_folder: Some(output_folder),
        trackers: if trackers.is_empty() {
            None
        } else {
            Some(trackers)
        },
        force_tracker_interval: Some(Duration::from_secs(30)),
        initial_peers: if discovered_peers.is_empty() {
            None
        } else {
            Some(discovered_peers.clone())
        },
        preferred_id,
        ..Default::default()
    };

    // 从内存会话中移除（保留磁盘文件）后重新加入，使 librqbit 立即利用新节点与 Tracker 重连。
    session.delete(TorrentIdOrHash::Hash(hash), false).await?;
    let resp = session.add_torrent(source, Some(opts)).await?;
    let peers_after = resp
        .into_handle()
        .and_then(|h| h.stats().live.map(|l| l.snapshot.peer_stats.live))
        .unwrap_or(peers_before as u32) as usize;

    let peers_found = discovered_peers.len().max(peers_after);
    Ok(ReannounceResult {
        info_hash: info_hash_hex.to_string(),
        peers_found,
        trackers_checked: details.len(),
        trackers_succeeded: succeeded,
        message: format!(
            "汇报完成：{}/{} 个 Tracker 可用，发现 {} 个节点",
            succeeded,
            details.len(),
            peers_found
        ),
        details,
    })
}

async fn announce_udp(url_str: &str, info_hash: [u8; 20]) -> Result<Vec<SocketAddr>> {
    let parsed = Url::parse(url_str).context("URL 无效")?;
    let host = parsed.host_str().context("缺少主机名")?;
    let port = parsed.port().unwrap_or(80);

    let addrs: Vec<SocketAddr> = timeout(PROBE_TIMEOUT, lookup_host((host, port)))
        .await
        .context("域名解析超时")?
        .context("域名解析失败")?
        .collect();
    if addrs.is_empty() {
        bail!("域名无解析结果");
    }

    // 优先尝试 IPv4，无 IPv4 时回退到 IPv6
    let target = addrs
        .iter()
        .copied()
        .find(|a| a.is_ipv4())
        .unwrap_or(addrs[0]);
    let bind_addr = if target.is_ipv4() {
        "0.0.0.0:0"
    } else {
        "[::]:0"
    };
    let socket = UdpSocket::bind(bind_addr).await.context("UDP 绑定失败")?;
    timeout(PROBE_TIMEOUT, socket.connect(target))
        .await
        .context("连接超时")?
        .context("连接失败")?;

    let tx_connect = next_tx_id();
    let mut connect_req = [0u8; 16];
    connect_req[0..8].copy_from_slice(&UDP_CONNECT_MAGIC.to_be_bytes());
    connect_req[8..12].copy_from_slice(&UDP_ACTION_CONNECT.to_be_bytes());
    connect_req[12..16].copy_from_slice(&tx_connect.to_be_bytes());
    socket.send(&connect_req).await.context("发送握手失败")?;

    let mut recv_buf = vec![0u8; 4096];
    let n = timeout(PROBE_TIMEOUT, socket.recv(&mut recv_buf))
        .await
        .context("连接超时")?
        .context("接收握手失败")?;
    if n < 16 {
        bail!("握手响应过短");
    }
    let action = read_u32_be(&recv_buf[0..4]);
    let rx_tx = read_u32_be(&recv_buf[4..8]);
    if action == UDP_ACTION_ERROR {
        let msg = String::from_utf8_lossy(&recv_buf[8..n]).trim().to_string();
        bail!("{}", if msg.is_empty() { "Tracker 拒绝握手".to_string() } else { msg });
    }
    if action != UDP_ACTION_CONNECT || rx_tx != tx_connect {
        bail!("握手响应不匹配");
    }
    let conn_id = read_u64_be(&recv_buf[8..16]);

    let tx_announce = next_tx_id();
    let peer_id = make_peer_id();
    let mut announce_req = [0u8; 98];
    announce_req[0..8].copy_from_slice(&conn_id.to_be_bytes());
    announce_req[8..12].copy_from_slice(&UDP_ACTION_ANNOUNCE.to_be_bytes());
    announce_req[12..16].copy_from_slice(&tx_announce.to_be_bytes());
    announce_req[16..36].copy_from_slice(&info_hash);
    announce_req[36..56].copy_from_slice(&peer_id);
    // downloaded=0, left=1, uploaded=0
    announce_req[64..72].copy_from_slice(&1u64.to_be_bytes());
    announce_req[80..84].copy_from_slice(&2u32.to_be_bytes()); // event = started
    announce_req[88..92].copy_from_slice(&tx_announce.to_be_bytes()); // key
    announce_req[92..96].copy_from_slice(&(-1i32).to_be_bytes()); // num_want = -1
    announce_req[96..98].copy_from_slice(&ANNOUNCE_PORT.to_be_bytes());
    socket.send(&announce_req).await.context("发送汇报失败")?;

    let n = timeout(PROBE_TIMEOUT, socket.recv(&mut recv_buf))
        .await
        .context("汇报超时")?
        .context("接收汇报失败")?;
    if n < 8 {
        bail!("汇报响应过短");
    }
    let action = read_u32_be(&recv_buf[0..4]);
    let rx_tx = read_u32_be(&recv_buf[4..8]);
    if action == UDP_ACTION_ERROR {
        let msg = String::from_utf8_lossy(&recv_buf[8..n]).trim().to_string();
        bail!("{}", if msg.is_empty() { "Tracker 返回错误".to_string() } else { msg });
    }
    if action != UDP_ACTION_ANNOUNCE || rx_tx != tx_announce || n < 20 {
        bail!("汇报响应无效");
    }

    let payload = &recv_buf[20..n];
    let stride = if target.is_ipv4() { 6 } else { 18 };
    let mut out = Vec::with_capacity(payload.len() / stride);
    for chunk in payload.chunks_exact(stride) {
        if target.is_ipv4() {
            let ip = Ipv4Addr::new(chunk[0], chunk[1], chunk[2], chunk[3]);
            let port = u16::from_be_bytes([chunk[4], chunk[5]]);
            if port > 0 {
                out.push(SocketAddr::new(IpAddr::V4(ip), port));
            }
        } else {
            let octets: [u8; 16] = chunk[0..16].try_into().unwrap();
            let ip = Ipv6Addr::from(octets);
            let port = u16::from_be_bytes([chunk[16], chunk[17]]);
            if port > 0 {
                out.push(SocketAddr::new(IpAddr::V6(ip), port));
            }
        }
    }
    Ok(out)
}

async fn announce_http(
    client: &reqwest::Client,
    url_str: &str,
    info_hash: [u8; 20],
) -> Result<Vec<SocketAddr>> {
    let peer_id = make_peer_id();
    let sep = if url_str.contains('?') { '&' } else { '?' };
    let request_url = format!(
        "{url_str}{sep}info_hash={}&peer_id={}&port={ANNOUNCE_PORT}&uploaded=0&downloaded=0&left=1&compact=1&numwant=50&event=started",
        percent_encode_bytes(&info_hash),
        percent_encode_bytes(&peer_id),
    );
    let resp = timeout(PROBE_TIMEOUT, client.get(request_url).send())
        .await
        .context("连接超时")?
        .context("请求失败")?;
    let status = resp.status();
    if !status.is_success() {
        bail!("HTTP {}", status.as_u16());
    }
    let body = timeout(PROBE_TIMEOUT, resp.bytes())
        .await
        .context("读取响应超时")?
        .context("读取响应失败")?;
    parse_bencoded_announce(&body)
}

fn parse_bencoded_announce(bytes: &[u8]) -> Result<Vec<SocketAddr>> {
    let mut pos = 0usize;
    if bytes.first() != Some(&b'd') {
        bail!("响应格式无效");
    }
    pos += 1;

    let mut failure: Option<String> = None;
    let mut peers = Vec::new();
    while pos < bytes.len() && bytes[pos] != b'e' {
        let key = read_bencode_bytes(bytes, &mut pos).context("响应字典键无效")?;
        match key {
            b"failure reason" => {
                let msg = read_bencode_bytes(bytes, &mut pos).context("错误字段无效")?;
                failure = Some(String::from_utf8_lossy(msg).trim().to_string());
            }
            b"peers" => {
                if bytes.get(pos) == Some(&b'l') {
                    parse_dict_peers(bytes, &mut pos, &mut peers)?;
                } else {
                    let raw = read_bencode_bytes(bytes, &mut pos).context("peers 字段无效")?;
                    for chunk in raw.chunks_exact(6) {
                        let ip = Ipv4Addr::new(chunk[0], chunk[1], chunk[2], chunk[3]);
                        let port = u16::from_be_bytes([chunk[4], chunk[5]]);
                        if port > 0 {
                            peers.push(SocketAddr::new(IpAddr::V4(ip), port));
                        }
                    }
                }
            }
            b"peers6" => {
                let raw = read_bencode_bytes(bytes, &mut pos).context("peers6 字段无效")?;
                for chunk in raw.chunks_exact(18) {
                    let octets: [u8; 16] = chunk[0..16].try_into().unwrap();
                    let ip = Ipv6Addr::from(octets);
                    let port = u16::from_be_bytes([chunk[16], chunk[17]]);
                    if port > 0 {
                        peers.push(SocketAddr::new(IpAddr::V6(ip), port));
                    }
                }
            }
            _ => skip_bencode_value(bytes, &mut pos).context("跳过字段失败")?,
        }
    }

    if let Some(reason) = failure {
        bail!("{}", if reason.is_empty() { "Tracker 返回错误".to_string() } else { reason });
    }
    Ok(peers)
}

fn parse_dict_peers(bytes: &[u8], pos: &mut usize, out: &mut Vec<SocketAddr>) -> Result<()> {
    *pos += 1; // 'l'
    while *pos < bytes.len() && bytes[*pos] != b'e' {
        if bytes[*pos] != b'd' {
            skip_bencode_value(bytes, pos)?;
            continue;
        }
        *pos += 1;
        let mut ip: Option<IpAddr> = None;
        let mut port: Option<u16> = None;
        while *pos < bytes.len() && bytes[*pos] != b'e' {
            let key = read_bencode_bytes(bytes, pos)?;
            match key {
                b"ip" => {
                    let raw = read_bencode_bytes(bytes, pos)?;
                    ip = std::str::from_utf8(raw).ok().and_then(|s| s.parse().ok());
                }
                b"port" => {
                    port = read_bencode_int(bytes, pos).ok().and_then(|v| u16::try_from(v).ok());
                }
                _ => skip_bencode_value(bytes, pos)?,
            }
        }
        if *pos < bytes.len() {
            *pos += 1; // 'e'
        }
        if let (Some(addr), Some(p)) = (ip, port) {
            if p > 0 {
                out.push(SocketAddr::new(addr, p));
            }
        }
    }
    if *pos < bytes.len() {
        *pos += 1; // 'e'
    }
    Ok(())
}

fn read_bencode_bytes<'a>(bytes: &'a [u8], pos: &mut usize) -> Result<&'a [u8]> {
    let start = *pos;
    let colon = bytes[start..]
        .iter()
        .position(|&b| b == b':')
        .context("缺少冒号")?;
    let len_str = std::str::from_utf8(&bytes[start..start + colon]).context("长度非 UTF-8")?;
    let len: usize = len_str.parse().context("长度非法")?;
    let data_start = start + colon + 1;
    let data_end = data_start.checked_add(len).context("长度溢出")?;
    if data_end > bytes.len() {
        bail!("字符串越界");
    }
    *pos = data_end;
    Ok(&bytes[data_start..data_end])
}

fn read_bencode_int(bytes: &[u8], pos: &mut usize) -> Result<i64> {
    if bytes.get(*pos) != Some(&b'i') {
        bail!("非整数");
    }
    let start = *pos + 1;
    let end = bytes[start..]
        .iter()
        .position(|&b| b == b'e')
        .context("整数缺少结束符")?;
    let num_str = std::str::from_utf8(&bytes[start..start + end]).context("整数非 UTF-8")?;
    let val: i64 = num_str.parse().context("整数非法")?;
    *pos = start + end + 1;
    Ok(val)
}

fn skip_bencode_value(bytes: &[u8], pos: &mut usize) -> Result<()> {
    match bytes.get(*pos).copied().context("意外结尾")? {
        b'i' => {
            read_bencode_int(bytes, pos)?;
            Ok(())
        }
        b'l' | b'd' => {
            *pos += 1;
            while *pos < bytes.len() && bytes[*pos] != b'e' {
                skip_bencode_value(bytes, pos)?;
            }
            if *pos >= bytes.len() {
                bail!("容器未闭合");
            }
            *pos += 1;
            Ok(())
        }
        b'0'..=b'9' => {
            read_bencode_bytes(bytes, pos)?;
            Ok(())
        }
        _ => bail!("未知 bencode 类型"),
    }
}

fn parse_info_hash_hex(hex: &str) -> Result<[u8; 20]> {
    let trimmed = hex.trim();
    if trimmed.len() != 40 {
        bail!("info_hash 长度必须为 40 位十六进制");
    }
    let mut out = [0u8; 20];
    for (i, slot) in out.iter_mut().enumerate() {
        let idx = i * 2;
        *slot = u8::from_str_radix(&trimmed[idx..idx + 2], 16).context("info_hash 含非法字符")?;
    }
    Ok(out)
}

fn make_peer_id() -> [u8; 20] {
    let mut id = *b"-MP0100-000000000000";
    let seed = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_nanos() as u64)
        .unwrap_or(0)
        ^ TX_COUNTER.fetch_add(1, Ordering::Relaxed).wrapping_mul(0x9E3779B97F4A7C15);
    let tail = format!("{:012x}", seed & 0xFFFF_FFFF_FFFF);
    id[8..20].copy_from_slice(tail.as_bytes());
    id
}

fn next_tx_id() -> u32 {
    let n = TX_COUNTER.fetch_add(1, Ordering::Relaxed) as u32;
    let t = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.subsec_nanos())
        .unwrap_or(0);
    t ^ n.wrapping_mul(0x45d9f3b)
}

fn percent_encode_bytes(bytes: &[u8]) -> String {
    let mut out = String::with_capacity(bytes.len() * 3);
    for &b in bytes {
        out.push('%');
        out.push(hex_upper(b >> 4));
        out.push(hex_upper(b & 0x0F));
    }
    out
}

fn hex_upper(nibble: u8) -> char {
    match nibble {
        0..=9 => (b'0' + nibble) as char,
        10..=15 => (b'A' + (nibble - 10)) as char,
        _ => '0',
    }
}

fn read_u32_be(slice: &[u8]) -> u32 {
    u32::from_be_bytes([slice[0], slice[1], slice[2], slice[3]])
}

fn read_u64_be(slice: &[u8]) -> u64 {
    u64::from_be_bytes([
        slice[0], slice[1], slice[2], slice[3], slice[4], slice[5], slice[6], slice[7],
    ])
}

fn short_error(err: &anyhow::Error) -> String {
    let msg = format!("{err}");
    if msg.chars().count() > 48 {
        let clipped: String = msg.chars().take(48).collect();
        format!("{clipped}…")
    } else {
        msg
    }
}
