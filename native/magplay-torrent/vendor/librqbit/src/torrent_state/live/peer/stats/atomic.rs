use std::{
    sync::{
        Arc,
        atomic::{AtomicBool, AtomicU16, AtomicU32, AtomicU64, Ordering},
    },
    time::Duration,
};

use backon::{BackoffBuilder, ExponentialBackoff, ExponentialBuilder};

#[derive(Default, Debug)]
pub(crate) struct PeerCountersAtomic {
    pub fetched_bytes: AtomicU64,
    pub uploaded_bytes: AtomicU64,
    pub total_time_connecting_ms: AtomicU64,
    pub incoming_connections: AtomicU32,
    pub outgoing_connection_attempts: AtomicU32,
    pub outgoing_connections: AtomicU32,
    pub errors: AtomicU32,
    pub fetched_chunks: AtomicU32,
    pub downloaded_and_checked_pieces: AtomicU32,
    pub downloaded_and_checked_bytes: AtomicU64,
    pub total_piece_download_ms: AtomicU64,
    pub times_stolen_from_me: AtomicU32,
    pub times_i_stole: AtomicU32,
}

impl PeerCountersAtomic {
    pub(crate) fn on_piece_completed(&self, piece_len: u64, elapsed: Duration) {
        #[allow(clippy::cast_possible_truncation)]
        let elapsed = elapsed.as_millis() as u64;
        self.total_piece_download_ms
            .fetch_add(elapsed, Ordering::Release);
        self.downloaded_and_checked_pieces
            .fetch_add(1, Ordering::Release);
        self.downloaded_and_checked_bytes
            .fetch_add(piece_len, Ordering::Relaxed);
    }

    pub(crate) fn average_piece_download_time(&self) -> Option<Duration> {
        let downloaded_pieces = self.downloaded_and_checked_pieces.load(Ordering::Acquire);
        let total_download_time = self.total_piece_download_ms.load(Ordering::Acquire);
        if total_download_time == 0 || downloaded_pieces == 0 {
            return None;
        }
        Some(Duration::from_millis(
            total_download_time / downloaded_pieces as u64,
        ))
    }
}

// 普通节点使用温和退避（6s -> 15s -> 37s -> ... -> 5min），避免旧版 6x / 1h 退避过早放弃可恢复节点
fn backoff() -> ExponentialBackoff {
    ExponentialBuilder::new()
        .with_min_delay(Duration::from_secs(6))
        .with_factor(2.5)
        .with_jitter()
        .with_max_delay(Duration::from_secs(300))
        .with_total_delay(Some(Duration::from_secs(86400)))
        .without_max_times()
        .build()
}

// 做种或完成率 ≥90% 的优质节点使用快速重试退避（4s -> 8s -> 16s -> 32s -> 45s 上限）
fn high_value_backoff() -> ExponentialBackoff {
    ExponentialBuilder::new()
        .with_min_delay(Duration::from_secs(4))
        .with_factor(2.0)
        .with_jitter()
        .with_max_delay(Duration::from_secs(45))
        .with_total_delay(Some(Duration::from_secs(86400)))
        .without_max_times()
        .build()
}

#[derive(Debug)]
pub(crate) struct PeerStats {
    pub counters: Arc<PeerCountersAtomic>,
    pub backoff: ExponentialBackoff,
    pub best_completion_permille: AtomicU16,
    pub ever_seeder: AtomicBool,
}

impl Default for PeerStats {
    fn default() -> Self {
        Self {
            counters: Arc::new(Default::default()),
            backoff: backoff(),
            best_completion_permille: AtomicU16::new(0),
            ever_seeder: AtomicBool::new(false),
        }
    }
}

impl PeerStats {
    pub fn reset_backoff(&mut self) {
        self.backoff = if self.is_high_value() {
            high_value_backoff()
        } else {
            backoff()
        };
    }

    pub fn update_best_completion(&mut self, have_pieces: u32, total_pieces: u32, is_seeder: bool) {
        let was_high = self.is_high_value();
        if is_seeder {
            self.ever_seeder.store(true, Ordering::Relaxed);
            self.best_completion_permille.store(1000, Ordering::Relaxed);
        } else if total_pieces > 0 {
            let permille = ((have_pieces as u64 * 1000) / total_pieces as u64).min(1000) as u16;
            self.best_completion_permille
                .fetch_max(permille, Ordering::Relaxed);
        }
        // 首次识别为高完成率/做种节点时立刻切换到快速重连退避曲线
        if !was_high && self.is_high_value() {
            self.backoff = high_value_backoff();
        }
    }

    pub fn is_high_value(&self) -> bool {
        self.ever_seeder.load(Ordering::Relaxed)
            || self.best_completion_permille.load(Ordering::Relaxed) >= 900
    }
}
