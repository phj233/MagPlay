use std::any::TypeId;
use std::collections::{HashMap, VecDeque};
use std::io::IoSlice;
use std::path::Path;
use std::sync::{Arc, Mutex};

use librqbit::storage::filesystem::FilesystemStorageFactory;
use librqbit::storage::{BoxStorageFactory, StorageFactory, StorageFactoryExt, TorrentStorage};
use librqbit::{ManagedTorrentShared, TorrentMetadata};

const BLOCK_SIZE: usize = 256 * 1024;
const DEFAULT_CACHE_BYTES: usize = 32 * 1024 * 1024;

type CacheKey = (usize, usize, u64);

struct LruBlockCache {
    max_bytes: usize,
    used_bytes: usize,
    entries: HashMap<CacheKey, Arc<[u8]>>,
    order: VecDeque<CacheKey>,
}

impl LruBlockCache {
    fn new(max_bytes: usize) -> Self {
        Self {
            max_bytes,
            used_bytes: 0,
            entries: HashMap::new(),
            order: VecDeque::new(),
        }
    }

    fn get(&mut self, key: &CacheKey) -> Option<Arc<[u8]>> {
        let data = self.entries.get(key)?.clone();
        self.touch(key);
        Some(data)
    }

    fn insert(&mut self, key: CacheKey, data: Arc<[u8]>) {
        if data.len() > self.max_bytes {
            return;
        }
        if let Some(old) = self.entries.remove(&key) {
            self.used_bytes = self.used_bytes.saturating_sub(old.len());
            self.order.retain(|k| k != &key);
        }
        while self.used_bytes + data.len() > self.max_bytes {
            let Some(evict) = self.order.pop_front() else {
                break;
            };
            if let Some(removed) = self.entries.remove(&evict) {
                self.used_bytes = self.used_bytes.saturating_sub(removed.len());
            }
        }
        self.used_bytes += data.len();
        self.entries.insert(key, data);
        self.order.push_back(key);
    }

    fn invalidate_range(&mut self, torrent_id: usize, file_id: usize, offset: u64, len: usize) {
        if len == 0 {
            return;
        }
        let start_block = offset / BLOCK_SIZE as u64;
        let end_block = (offset.saturating_add(len as u64).saturating_sub(1)) / BLOCK_SIZE as u64;
        for block_idx in start_block..=end_block {
            let key = (torrent_id, file_id, block_idx);
            if let Some(removed) = self.entries.remove(&key) {
                self.used_bytes = self.used_bytes.saturating_sub(removed.len());
                self.order.retain(|k| k != &key);
            }
        }
    }

    fn invalidate_file(&mut self, torrent_id: usize, file_id: usize) {
        let mut removed_keys = Vec::new();
        self.entries.retain(|k, v| {
            if k.0 == torrent_id && k.1 == file_id {
                self.used_bytes = self.used_bytes.saturating_sub(v.len());
                removed_keys.push(*k);
                false
            } else {
                true
            }
        });
        if !removed_keys.is_empty() {
            self.order.retain(|k| !(k.0 == torrent_id && k.1 == file_id));
        }
    }

    fn touch(&mut self, key: &CacheKey) {
        if self.order.back() == Some(key) {
            return;
        }
        self.order.retain(|k| k != key);
        self.order.push_back(*key);
    }
}

/// 在 FilesystemStorage 外层叠加有界 LRU 读缓存（写直通并按块失效），加速边播回拖与并发上传。
#[derive(Clone)]
pub struct CachedStorageFactory {
    inner: FilesystemStorageFactory,
    cache: Arc<Mutex<LruBlockCache>>,
}

impl Default for CachedStorageFactory {
    fn default() -> Self {
        Self::with_capacity(DEFAULT_CACHE_BYTES)
    }
}

impl CachedStorageFactory {
    pub fn with_capacity(max_bytes: usize) -> Self {
        Self {
            inner: FilesystemStorageFactory::default(),
            cache: Arc::new(Mutex::new(LruBlockCache::new(max_bytes))),
        }
    }
}

impl StorageFactory for CachedStorageFactory {
    type Storage = CachedStorage;

    fn create(
        &self,
        shared: &ManagedTorrentShared,
        metadata: &TorrentMetadata,
    ) -> anyhow::Result<Self::Storage> {
        let inner = self.inner.create(shared, metadata)?;
        let file_lengths = metadata.file_infos.iter().map(|fi| fi.len).collect();
        Ok(CachedStorage {
            torrent_id: shared.id,
            inner: Box::new(inner),
            cache: self.cache.clone(),
            file_lengths,
        })
    }

    // 透传 FilesystemStorageFactory 的 TypeId，保证 librqbit 会话持久化正常识别
    fn is_type_id(&self, type_id: TypeId) -> bool {
        self.inner.is_type_id(type_id)
    }

    fn clone_box(&self) -> BoxStorageFactory {
        self.clone().boxed()
    }
}

pub struct CachedStorage {
    torrent_id: usize,
    inner: Box<dyn TorrentStorage>,
    cache: Arc<Mutex<LruBlockCache>>,
    file_lengths: Vec<u64>,
}

impl CachedStorage {
    fn lock_cache(&self) -> std::sync::MutexGuard<'_, LruBlockCache> {
        self.cache.lock().unwrap_or_else(|e| e.into_inner())
    }
}

impl TorrentStorage for CachedStorage {
    fn init(
        &mut self,
        shared: &ManagedTorrentShared,
        metadata: &TorrentMetadata,
    ) -> anyhow::Result<()> {
        self.file_lengths = metadata.file_infos.iter().map(|fi| fi.len).collect();
        self.inner.init(shared, metadata)
    }

    fn pread_exact(&self, file_id: usize, offset: u64, buf: &mut [u8]) -> anyhow::Result<()> {
        if buf.is_empty() {
            return Ok(());
        }
        let Some(&file_len) = self.file_lengths.get(file_id) else {
            return self.inner.pread_exact(file_id, offset, buf);
        };
        if offset >= file_len || buf.len() > BLOCK_SIZE * 4 {
            return self.inner.pread_exact(file_id, offset, buf);
        }

        let mut remaining = buf.len();
        let mut cur_offset = offset;
        let mut dst_pos = 0usize;
        let block_u64 = BLOCK_SIZE as u64;

        while remaining > 0 {
            let block_idx = cur_offset / block_u64;
            let block_start = block_idx * block_u64;
            let in_block = (cur_offset - block_start) as usize;
            let expected_len = (file_len.saturating_sub(block_start)).min(block_u64) as usize;
            if in_block >= expected_len {
                return self.inner.pread_exact(file_id, offset, buf);
            }
            let copy_len = remaining.min(expected_len - in_block);
            let key = (self.torrent_id, file_id, block_idx);

            let cached = self.lock_cache().get(&key);
            let block_data = match cached {
                Some(data) if data.len() >= expected_len => data,
                _ => {
                    let mut raw = vec![0u8; expected_len];
                    self.inner.pread_exact(file_id, block_start, &mut raw)?;
                    let arc: Arc<[u8]> = Arc::from(raw);
                    self.lock_cache().insert(key, arc.clone());
                    arc
                }
            };

            buf[dst_pos..dst_pos + copy_len].copy_from_slice(&block_data[in_block..in_block + copy_len]);
            cur_offset += copy_len as u64;
            dst_pos += copy_len;
            remaining -= copy_len;
        }
        Ok(())
    }

    fn pwrite_all(&self, file_id: usize, offset: u64, buf: &[u8]) -> anyhow::Result<()> {
        self.inner.pwrite_all(file_id, offset, buf)?;
        self.lock_cache()
            .invalidate_range(self.torrent_id, file_id, offset, buf.len());
        Ok(())
    }

    fn pwrite_all_vectored(
        &self,
        file_id: usize,
        offset: u64,
        bufs: [IoSlice<'_>; 2],
    ) -> anyhow::Result<usize> {
        let written = self.inner.pwrite_all_vectored(file_id, offset, bufs)?;
        self.lock_cache()
            .invalidate_range(self.torrent_id, file_id, offset, written);
        Ok(written)
    }

    fn remove_file(&self, file_id: usize, filename: &Path) -> anyhow::Result<()> {
        self.lock_cache().invalidate_file(self.torrent_id, file_id);
        self.inner.remove_file(file_id, filename)
    }

    fn remove_directory_if_empty(&self, path: &Path) -> anyhow::Result<()> {
        self.inner.remove_directory_if_empty(path)
    }

    fn ensure_file_length(&self, file_id: usize, length: u64) -> anyhow::Result<()> {
        self.inner.ensure_file_length(file_id, length)
    }

    fn take(&self) -> anyhow::Result<Box<dyn TorrentStorage>> {
        let next = self.inner.take()?;
        Ok(Box::new(CachedStorage {
            torrent_id: self.torrent_id,
            inner: next,
            cache: self.cache.clone(),
            file_lengths: self.file_lengths.clone(),
        }))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn lru_eviction_and_invalidation() {
        let mut cache = LruBlockCache::new(BLOCK_SIZE * 2);
        let b1: Arc<[u8]> = Arc::from(vec![1u8; BLOCK_SIZE]);
        let b2: Arc<[u8]> = Arc::from(vec![2u8; BLOCK_SIZE]);
        let b3: Arc<[u8]> = Arc::from(vec![3u8; BLOCK_SIZE]);

        cache.insert((0, 0, 0), b1);
        cache.insert((0, 0, 1), b2);
        assert!(cache.get(&(0, 0, 0)).is_some());
        cache.insert((0, 0, 2), b3);
        // 块 0 被访问后成为最新，因此块 1 被淘汰
        assert!(cache.get(&(0, 0, 0)).is_some());
        assert!(cache.get(&(0, 0, 1)).is_none());
        assert!(cache.get(&(0, 0, 2)).is_some());

        cache.invalidate_range(0, 0, BLOCK_SIZE as u64 * 2 + 10, 32);
        assert!(cache.get(&(0, 0, 2)).is_none());
        assert!(cache.get(&(0, 0, 0)).is_some());

        cache.invalidate_file(0, 0);
        assert_eq!(cache.used_bytes, 0);
    }
}
