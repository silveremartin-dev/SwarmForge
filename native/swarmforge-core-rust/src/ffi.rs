//! C Foreign Function Interface (FFI) bindings for Java 21 Project Panama.

use crate::pheromone::PheromoneGrid;
use crate::spatial::SpatialGrid;

/// Structure-of-Arrays (SoA) Data-Oriented Design (DOD) native engine
/// maintaining 1:1 field and physics parity with Java's CompactDodEntityBuffer.
pub struct NativeSimulationEngine {
    pub width: f32,
    pub depth: f32,
    pub height: f32,
    // Contiguous SoA primitive arrays (zero per-entity heap fragmentation, auto-SIMD)
    pub pos_x: Vec<f32>,
    pub pos_y: Vec<f32>,
    pub pos_z: Vec<f32>,
    pub vel_x: Vec<f32>,
    pub vel_y: Vec<f32>,
    pub vel_z: Vec<f32>,
    pub heading: Vec<f32>,
    pub health: Vec<f32>,
    pub energy: Vec<f32>,
    pub caste: Vec<u8>,
    pub alive: Vec<u8>,
    pub active_count: usize,
    pub next_id: u32,
    pub spatial: SpatialGrid,
    pub pheromones: PheromoneGrid,
    pub surface_temp: f32,
    pub surface_moisture: f32,
    pub leaf_litter: f32,
}

impl NativeSimulationEngine {
    pub fn new(w: i32, d: i32, h: i32) -> Self {
        let cap = 16384;
        Self {
            width: w as f32,
            depth: d as f32,
            height: h as f32,
            pos_x: Vec::with_capacity(cap),
            pos_y: Vec::with_capacity(cap),
            pos_z: Vec::with_capacity(cap),
            vel_x: Vec::with_capacity(cap),
            vel_y: Vec::with_capacity(cap),
            vel_z: Vec::with_capacity(cap),
            heading: Vec::with_capacity(cap),
            health: Vec::with_capacity(cap),
            energy: Vec::with_capacity(cap),
            caste: Vec::with_capacity(cap),
            alive: Vec::with_capacity(cap),
            active_count: 0,
            next_id: 0,
            spatial: SpatialGrid::new(),
            pheromones: PheromoneGrid::new(w.max(1) as usize, d.max(1) as usize, h.max(1) as usize),
            surface_temp: 20.0,
            surface_moisture: 0.5,
            leaf_litter: 100.0,
        }
    }

    pub fn step(&mut self, dt: f32) {
        self.spatial.clear();
        self.pheromones.step_diffusion(dt);

        let w = self.width;
        let d = self.depth;
        let h = self.height;
        let energy_decay = 0.01 * dt;
        let starve_damage = 5.0 * dt;
        let n = self.alive.len();

        for i in 0..n {
            if self.alive[i] == 0 {
                continue;
            }
            let mut nx = self.pos_x[i] + self.vel_x[i] * dt;
            let mut ny = self.pos_y[i] + self.vel_y[i] * dt;
            let mut nz = self.pos_z[i] + self.vel_z[i] * dt;

            if nx < 0.0 {
                nx = 0.0;
                self.vel_x[i] = -self.vel_x[i];
            } else if nx > w {
                nx = w;
                self.vel_x[i] = -self.vel_x[i];
            }
            if ny < 0.0 {
                ny = 0.0;
                self.vel_y[i] = -self.vel_y[i];
            } else if ny > d {
                ny = d;
                self.vel_y[i] = -self.vel_y[i];
            }
            if nz < 0.0 {
                nz = 0.0;
                self.vel_z[i] = -self.vel_z[i];
            } else if nz > h {
                nz = h;
                self.vel_z[i] = -self.vel_z[i];
            }

            self.pos_x[i] = nx;
            self.pos_y[i] = ny;
            self.pos_z[i] = nz;

            let ne = (self.energy[i] - energy_decay).max(0.0);
            self.energy[i] = ne;
            if ne <= 0.0 {
                let nh = (self.health[i] - starve_damage).max(0.0);
                self.health[i] = nh;
                if nh <= 0.0 {
                    self.alive[i] = 0;
                    self.active_count = self.active_count.saturating_sub(1);
                    continue;
                }
            }
            self.spatial.insert(i as u32, nx, ny, nz);
        }
    }
}

// ── C ABI Exported Functions ──────────────────────────────────────────────────

#[no_mangle]
pub extern "C" fn swarmforge_engine_create(w: i32, d: i32, h: i32) -> *mut NativeSimulationEngine {
    let engine = Box::new(NativeSimulationEngine::new(w, d, h));
    Box::into_raw(engine)
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_destroy(ptr: *mut NativeSimulationEngine) {
    if !ptr.is_null() {
        unsafe {
            drop(Box::from_raw(ptr));
        }
    }
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_step(ptr: *mut NativeSimulationEngine, dt: f32) {
    if let Some(engine) = unsafe { ptr.as_mut() } {
        engine.step(dt);
    }
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_spawn_entity(
    ptr: *mut NativeSimulationEngine,
    x: f32,
    y: f32,
    z: f32,
    caste: i32,
    energy: f32,
) -> i32 {
    if let Some(engine) = unsafe { ptr.as_mut() } {
        let id = engine.next_id;
        engine.next_id += 1;
        let idx = id as usize;
        let vx = ((idx as f32 * 0.137).sin()) * 0.2;
        let vy = ((idx as f32 * 0.173).cos()) * 0.2;
        engine.pos_x.push(x);
        engine.pos_y.push(y);
        engine.pos_z.push(z);
        engine.vel_x.push(vx);
        engine.vel_y.push(vy);
        engine.vel_z.push(0.0);
        engine.heading.push(0.0);
        engine.health.push(100.0);
        engine.energy.push(energy);
        engine.caste.push((caste & 0xFF) as u8);
        engine.alive.push(1);
        engine.active_count += 1;
        engine.spatial.insert(id, x, y, z);
        id as i32
    } else {
        -1
    }
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_despawn_entity(ptr: *mut NativeSimulationEngine, entity_id: i32) -> i32 {
    if entity_id < 0 {
        return 0;
    }
    if let Some(engine) = unsafe { ptr.as_mut() } {
        let idx = entity_id as usize;
        if idx < engine.alive.len() && engine.alive[idx] != 0 {
            engine.alive[idx] = 0;
            engine.active_count = engine.active_count.saturating_sub(1);
            return 1;
        }
    }
    0
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_get_entity_count(ptr: *mut NativeSimulationEngine) -> i32 {
    if let Some(engine) = unsafe { ptr.as_ref() } {
        engine.active_count as i32
    } else {
        0
    }
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_get_entity_pos(
    ptr: *mut NativeSimulationEngine,
    entity_id: i32,
    out_xyz: *mut f32,
) -> i32 {
    if ptr.is_null() || out_xyz.is_null() || entity_id < 0 {
        return 0;
    }
    if let Some(engine) = unsafe { ptr.as_ref() } {
        let idx = entity_id as usize;
        if idx < engine.alive.len() && engine.alive[idx] != 0 {
            unsafe {
                *out_xyz.offset(0) = engine.pos_x[idx];
                *out_xyz.offset(1) = engine.pos_y[idx];
                *out_xyz.offset(2) = engine.pos_z[idx];
            }
            return 1;
        }
    }
    0
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_query_radius(
    ptr: *mut NativeSimulationEngine,
    x: f32,
    y: f32,
    z: f32,
    radius: f32,
    out_buf: *mut i32,
    max_count: i32,
) -> i32 {
    if ptr.is_null() || out_buf.is_null() || max_count <= 0 {
        return 0;
    }
    if let Some(engine) = unsafe { ptr.as_ref() } {
        let mut u32_buf = vec![0u32; max_count as usize];
        let raw_found = engine.spatial.query_radius(x, y, z, radius, &mut u32_buf);
        let r2 = radius * radius;
        let mut out_idx = 0usize;
        for i in 0..raw_found {
            let idx = u32_buf[i] as usize;
            if idx < engine.alive.len() && engine.alive[idx] != 0 {
                let dx = engine.pos_x[idx] - x;
                let dy = engine.pos_y[idx] - y;
                let dz = engine.pos_z[idx] - z;
                if dx * dx + dy * dy + dz * dz <= r2 {
                    unsafe {
                        *out_buf.offset(out_idx as isize) = u32_buf[i] as i32;
                    }
                    out_idx += 1;
                    if out_idx >= max_count as usize {
                        break;
                    }
                }
            }
        }
        out_idx as i32
    } else {
        0
    }
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_update_boundaries(
    ptr: *mut NativeSimulationEngine,
    temp: f32,
    moisture: f32,
    litter: f32,
) {
    if let Some(engine) = unsafe { ptr.as_mut() } {
        engine.surface_temp = temp;
        engine.surface_moisture = moisture;
        engine.leaf_litter = litter;
    }
}
