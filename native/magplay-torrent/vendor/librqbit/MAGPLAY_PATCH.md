# MagPlay 对 librqbit 9.1.0 的最小补丁说明

1. **暴露节点真实完成率**
   - `src/torrent_state/live/peer/stats/snapshot.rs`：`PeerStats` 新增 `is_seeder`、`have_pieces`、`total_pieces` 字段，新增 `PeerStats::from_peer(peer, total_pieces)`。
   - `src/torrent_state/live/mod.rs`：`per_peer_stats_snapshot` 传入 `self.lengths.total_pieces()`。
2. **跳转播放位置时主动取消远离窗口的在飞分片**
   - `src/piece_tracker.rs`：新增 `release_pieces_outside_range(keep_start, keep_end)`，释放远离窗口的在飞分片并重新排队。
   - `src/torrent_state/live/mod.rs`：新增 `cancel_far_inflight_for_seek(keep_start, keep_end)`，先释放写锁再向对应节点调用现有 `cancel_inflight_requests_for_piece`（发送 `Message::Cancel` 并唤醒请求协程）。
   - `src/torrent_state/streaming.rs`：`FileStream::start_seek` 在跳转距离超过 `2 * default_piece_length` 时触发主动取消。
