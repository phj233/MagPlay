# MagPlay 对 librqbit 9.1.0 的最小补丁说明

1. **暴露节点真实完成率**
   - `src/torrent_state/live/peer/stats/snapshot.rs`：`PeerStats` 新增 `is_seeder`、`have_pieces`、`total_pieces` 字段，新增 `PeerStats::from_peer(peer, total_pieces)`。
   - `src/torrent_state/live/mod.rs`：`per_peer_stats_snapshot` 传入 `self.lengths.total_pieces()`。
2. **跳转播放位置时主动取消远离窗口的在飞分片**
   - `src/piece_tracker.rs`：新增 `release_pieces_outside_range(keep_start, keep_end)`，释放远离窗口的在飞分片并重新排队。
   - `src/torrent_state/live/mod.rs`：新增 `cancel_far_inflight_for_seek(keep_start, keep_end)`，先释放写锁再向对应节点调用现有 `cancel_inflight_requests_for_piece`（发送 `Message::Cancel` 并唤醒请求协程）。
   - `src/torrent_state/streaming.rs`：`FileStream::start_seek` 在跳转距离超过 `2 * default_piece_length` 时触发主动取消。
3. **高完成率/做种节点优先快速重连与 TCP/uTP 并发加速**
   - `src/torrent_state/live/peer/stats/atomic.rs`：记录 `best_completion_permille` 与 `ever_seeder`；普通节点退避由 `10s / 6x / 3600s` 调整为 `6s / 2.5x / 300s`，做种或完成率 `≥90%` 节点使用 `4s / 2.0x / 45s` 快速重试曲线。
   - `src/torrent_state/live/mod.rs`：断线前保存节点最高完成率与做种标记；新增 `priority_peer_queue_tx/rx` 并在 `task_peer_adder` 使用 `biased;` 优先调度高价值节点重连；若入站节点有历史主动连接地址且为高价值节点则同样允许重试。
   - `src/stream_connect.rs`：TCP 未连通时等待启动 uTP 并发竞争的延迟由 `1000ms` 缩短为 `350ms`。
4. **加速边下边播起播（避免已下载 2% 仍未起播）**
   - `src/torrent_state/streaming.rs`：`StreamState::queue` 始终优先请求当前阻塞分片与紧邻分片，并按固定字节范围置顶预取文件**首 `2 MiB` 与尾 `2 MiB`**（无论从头起播还是续播跳转均覆盖 MP4 `moov` / MKV `Cues` 索引）。
   - `src/piece_tracker.rs`：前 8 个高优先级流媒体/元数据分片若被其他节点阻塞超过 `6s`，即使当前高速节点尚无 `avg_time` 历史统计，也允许直接抢片并向旧节点发送 `CANCEL`。
