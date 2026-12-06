//! Compact linked-list 3D Spatial Hash Grid (256 KB bucket table, unlimited entities per cell).

const CELL_SIZE: f32 = 4.0;
const TABLE_SIZE: usize = 65536; // 64K buckets = 256 KB (fits in L2 cache)
const EMPTY: u32 = u32::MAX;

pub struct SpatialGrid {
    heads: Vec<u32>,
    dirty: Vec<u32>,
    next: Vec<u32>,
    cell_keys: Vec<u64>,
    entity_ids: Vec<u32>,
}

impl SpatialGrid {
    pub fn new() -> Self {
        Self {
            heads: vec![EMPTY; TABLE_SIZE],
            dirty: Vec::with_capacity(4096),
            next: Vec::with_capacity(16384),
            cell_keys: Vec::with_capacity(16384),
            entity_ids: Vec::with_capacity(16384),
        }
    }

    #[inline(always)]
    pub fn clear(&mut self) {
        for &bucket in &self.dirty {
            self.heads[bucket as usize] = EMPTY;
        }
        self.dirty.clear();
        self.next.clear();
        self.cell_keys.clear();
        self.entity_ids.clear();
    }

    #[inline(always)]
    fn pack_cell(cx: i32, cy: i32, cz: i32) -> u64 {
        let ux = (cx & 0x1FFFFF) as u64;
        let uy = (cy & 0x1FFFFF) as u64;
        let uz = (cz & 0x1FFFFF) as u64;
        (ux << 42) | (uy << 21) | uz
    }

    #[inline(always)]
    fn hash_bucket(key: u64) -> usize {
        // 64-bit Fibonacci avalanche hash mixes all X, Y, Z coordinate bits uniformly
        ((key.wrapping_mul(0x9E37_79B9_7F4A_7C15)) >> 48) as usize
    }

    #[inline(always)]
    pub fn insert(&mut self, entity_id: u32, x: f32, y: f32, z: f32) {
        let cx = (x / CELL_SIZE).floor() as i32;
        let cy = (y / CELL_SIZE).floor() as i32;
        let cz = (z / CELL_SIZE).floor() as i32;
        let key = Self::pack_cell(cx, cy, cz);
        let bucket = Self::hash_bucket(key);

        let node = self.entity_ids.len() as u32;
        let prev_head = self.heads[bucket];
        if prev_head == EMPTY {
            self.dirty.push(bucket as u32);
        }
        self.heads[bucket] = node;
        self.next.push(prev_head);
        self.cell_keys.push(key);
        self.entity_ids.push(entity_id);
    }

    /// Broadphase radius query (for Rust unit tests).
    pub fn query_radius(&self, cx: f32, cy: f32, cz: f32, radius: f32, out_buf: &mut [u32]) -> usize {
        let start_cx = ((cx - radius) / CELL_SIZE).floor() as i32;
        let end_cx = ((cx + radius) / CELL_SIZE).floor() as i32;
        let start_cy = ((cy - radius) / CELL_SIZE).floor() as i32;
        let end_cy = ((cy + radius) / CELL_SIZE).floor() as i32;
        let start_cz = ((cz - radius) / CELL_SIZE).floor() as i32;
        let end_cz = ((cz + radius) / CELL_SIZE).floor() as i32;

        let mut written = 0;
        let max_out = out_buf.len();

        for x in start_cx..=end_cx {
            for y in start_cy..=end_cy {
                for z in start_cz..=end_cz {
                    let key = Self::pack_cell(x, y, z);
                    let mut node = self.heads[Self::hash_bucket(key)];
                    while node != EMPTY {
                        let idx = node as usize;
                        if self.cell_keys[idx] == key {
                            if written >= max_out {
                                return written;
                            }
                            out_buf[written] = self.entity_ids[idx];
                            written += 1;
                        }
                        node = self.next[idx];
                    }
                }
            }
        }
        written
    }

    /// Zero-allocation exact spherical radius query filtering alive & d^2 <= r^2 inline into FFI buffer.
    #[allow(clippy::too_many_arguments)]
    pub unsafe fn query_radius_exact(
        &self,
        cx: f32,
        cy: f32,
        cz: f32,
        radius: f32,
        pos_x: &[f32],
        pos_y: &[f32],
        pos_z: &[f32],
        alive: &[u8],
        out_buf: *mut i32,
        max_out: usize,
    ) -> usize {
        let r2 = radius * radius;
        let start_cx = ((cx - radius) / CELL_SIZE).floor() as i32;
        let end_cx = ((cx + radius) / CELL_SIZE).floor() as i32;
        let start_cy = ((cy - radius) / CELL_SIZE).floor() as i32;
        let end_cy = ((cy + radius) / CELL_SIZE).floor() as i32;
        let start_cz = ((cz - radius) / CELL_SIZE).floor() as i32;
        let end_cz = ((cz + radius) / CELL_SIZE).floor() as i32;

        let mut written = 0usize;
        let n_alive = alive.len();

        for x in start_cx..=end_cx {
            for y in start_cy..=end_cy {
                for z in start_cz..=end_cz {
                    let key = Self::pack_cell(x, y, z);
                    let mut node = self.heads[Self::hash_bucket(key)];
                    while node != EMPTY {
                        let n_idx = node as usize;
                        if self.cell_keys[n_idx] == key {
                            let eid = self.entity_ids[n_idx] as usize;
                            if eid < n_alive && alive[eid] != 0 {
                                let dx = pos_x[eid] - cx;
                                let dy = pos_y[eid] - cy;
                                let dz = pos_z[eid] - cz;
                                if dx * dx + dy * dy + dz * dz <= r2 {
                                    *out_buf.add(written) = eid as i32;
                                    written += 1;
                                    if written >= max_out {
                                        return written;
                                    }
                                }
                            }
                        }
                        node = self.next[n_idx];
                    }
                }
            }
        }
        written
    }
}
