//! C Foreign Function Interface (FFI) bindings for Java 21 Project Panama.

use crate::pheromone::PheromoneGrid;
use crate::spatial::SpatialGrid;
use std::sync::atomic::{AtomicUsize, Ordering};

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
    // Cognitive & physiological SoA arrays (1:1 parity with DodCognitiveStateBuffer)
    pub hunger: Vec<f32>,
    pub thirst: Vec<f32>,
    pub age_in_seconds: Vec<f32>,
    pub life_stage: Vec<u8>,
    pub carried_item: Vec<u8>,
    pub cognitive_state: Vec<u8>,
    pub active_count: usize,
    pub next_id: u32,
    pub spatial: SpatialGrid,
    pub spatial_dirty: bool,
    pub pheromones: PheromoneGrid,
    pub surface_temp: f32,
    pub surface_moisture: f32,
    pub leaf_litter: f32,
}

#[inline]
#[allow(clippy::too_many_arguments)]
fn step_slice(
    px: &mut [f32],
    py: &mut [f32],
    pz: &mut [f32],
    vx: &mut [f32],
    vy: &mut [f32],
    vz: &mut [f32],
    en: &mut [f32],
    hp: &mut [f32],
    al: &mut [u8],
    dt: f32,
    w: f32,
    d: f32,
    h: f32,
) -> usize {
    let energy_decay = 0.01 * dt;
    let starve_damage = 5.0 * dt;
    let mut deaths = 0usize;
    let n = al.len();

    for i in 0..n {
        if al[i] == 0 {
            continue;
        }
        let mut nx = px[i] + vx[i] * dt;
        let mut ny = py[i] + vy[i] * dt;
        let mut nz = pz[i] + vz[i] * dt;

        if nx < 0.0 {
            nx = 0.0;
            vx[i] = -vx[i];
        } else if nx > w {
            nx = w;
            vx[i] = -vx[i];
        }
        if ny < 0.0 {
            ny = 0.0;
            vy[i] = -vy[i];
        } else if ny > d {
            ny = d;
            vy[i] = -vy[i];
        }
        if nz < 0.0 {
            nz = 0.0;
            vz[i] = -vz[i];
        } else if nz > h {
            nz = h;
            vz[i] = -vz[i];
        }

        px[i] = nx;
        py[i] = ny;
        pz[i] = nz;

        let ne = (en[i] - energy_decay).max(0.0);
        en[i] = ne;
        if ne <= 0.0 {
            let nh = (hp[i] - starve_damage).max(0.0);
            hp[i] = nh;
            if nh <= 0.0 {
                al[i] = 0;
                deaths += 1;
            }
        }
    }
    deaths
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
            hunger: Vec::with_capacity(cap),
            thirst: Vec::with_capacity(cap),
            age_in_seconds: Vec::with_capacity(cap),
            life_stage: Vec::with_capacity(cap),
            carried_item: Vec::with_capacity(cap),
            cognitive_state: Vec::with_capacity(cap),
            active_count: 0,
            next_id: 0,
            spatial: SpatialGrid::new(),
            spatial_dirty: false,
            pheromones: PheromoneGrid::new(w.max(1) as usize, d.max(1) as usize, h.max(1) as usize),
            surface_temp: 20.0,
            surface_moisture: 0.5,
            leaf_litter: 100.0,
        }
    }

    pub fn ensure_spatial_fresh(&mut self) {
        if !self.spatial_dirty {
            return;
        }
        self.spatial.clear();
        let n = self.alive.len();
        for i in 0..n {
            if self.alive[i] != 0 {
                self.spatial
                    .insert(i as u32, self.pos_x[i], self.pos_y[i], self.pos_z[i]);
            }
        }
        self.spatial_dirty = false;
    }

    pub fn step(&mut self, dt: f32) {
        self.pheromones.step_diffusion(dt);

        let w = self.width;
        let d = self.depth;
        let h = self.height;
        let n = self.alive.len();
        if n == 0 {
            return;
        }

        let threads = std::thread::available_parallelism()
            .map(|p| p.get())
            .unwrap_or(1);

        let total_deaths = if n <= 10_000 || threads <= 1 {
            step_slice(
                &mut self.pos_x,
                &mut self.pos_y,
                &mut self.pos_z,
                &mut self.vel_x,
                &mut self.vel_y,
                &mut self.vel_z,
                &mut self.energy,
                &mut self.health,
                &mut self.alive,
                dt,
                w,
                d,
                h,
            )
        } else {
            let chunk_size = (n + threads - 1) / threads;
            let death_acc = AtomicUsize::new(0);
            std::thread::scope(|s| {
                let mut px_it = self.pos_x.chunks_mut(chunk_size);
                let mut py_it = self.pos_y.chunks_mut(chunk_size);
                let mut pz_it = self.pos_z.chunks_mut(chunk_size);
                let mut vx_it = self.vel_x.chunks_mut(chunk_size);
                let mut vy_it = self.vel_y.chunks_mut(chunk_size);
                let mut vz_it = self.vel_z.chunks_mut(chunk_size);
                let mut en_it = self.energy.chunks_mut(chunk_size);
                let mut hp_it = self.health.chunks_mut(chunk_size);
                let mut al_it = self.alive.chunks_mut(chunk_size);

                while let (
                    Some(px),
                    Some(py),
                    Some(pz),
                    Some(vx),
                    Some(vy),
                    Some(vz),
                    Some(en),
                    Some(hp),
                    Some(al),
                ) = (
                    px_it.next(),
                    py_it.next(),
                    pz_it.next(),
                    vx_it.next(),
                    vy_it.next(),
                    vz_it.next(),
                    en_it.next(),
                    hp_it.next(),
                    al_it.next(),
                ) {
                    let acc = &death_acc;
                    s.spawn(move || {
                        let d_cnt = step_slice(px, py, pz, vx, vy, vz, en, hp, al, dt, w, d, h);
                        if d_cnt > 0 {
                            acc.fetch_add(d_cnt, Ordering::Relaxed);
                        }
                    });
                }
            });
            death_acc.load(Ordering::Relaxed)
        };

        if total_deaths > 0 {
            self.active_count = self.active_count.saturating_sub(total_deaths);
        }
        self.spatial_dirty = true;
    }

    pub fn step_cognitive(&mut self, dt: f32, q10_factor: f32) {
        let n = self.alive.len();
        if n == 0 || dt <= 0.0 {
            return;
        }
        let q10 = q10_factor.clamp(0.2, 5.0);
        let hunger_inc = 0.05 * dt * q10;
        let thirst_inc = 0.03 * dt * q10;
        // Ordinals match Java Individual.LifeStage.ADULT = 3, Caste.SOLDIER = 3, CarriedItem.NONE = 0
        const ADULT_ORD: u8 = 3;
        const SOLDIER_ORD: u8 = 3;
        const NONE_ITEM: u8 = 0;

        let threads = std::thread::available_parallelism()
            .map(|p| p.get())
            .unwrap_or(1);

        if n <= 10_000 || threads <= 1 {
            for i in 0..n {
                if self.alive[i] == 0 {
                    continue;
                }
                self.age_in_seconds[i] += dt;
                let h = (self.hunger[i] + hunger_inc).min(100.0);
                let t = (self.thirst[i] + thirst_inc).min(100.0);
                self.hunger[i] = h;
                self.thirst[i] = t;
                if self.life_stage[i] != ADULT_ORD {
                    self.cognitive_state[i] = 0;
                    continue;
                }
                if self.carried_item[i] != NONE_ITEM {
                    self.cognitive_state[i] = 2; // RETURNING
                } else if self.caste[i] == SOLDIER_ORD && self.energy[i] > 30.0 {
                    self.cognitive_state[i] = 4; // DEFENDING
                } else if h > 40.0 || self.energy[i] < 60.0 {
                    self.cognitive_state[i] = 1; // FORAGING
                } else {
                    self.cognitive_state[i] = 3; // NURSING
                }
            }
        } else {
            let chunk_size = (n + threads - 1) / threads;
            std::thread::scope(|s| {
                let mut al_it = self.alive.chunks(chunk_size);
                let mut en_it = self.energy.chunks(chunk_size);
                let mut cs_it = self.caste.chunks(chunk_size);
                let mut ls_it = self.life_stage.chunks(chunk_size);
                let mut ci_it = self.carried_item.chunks(chunk_size);
                let mut ag_it = self.age_in_seconds.chunks_mut(chunk_size);
                let mut hu_it = self.hunger.chunks_mut(chunk_size);
                let mut th_it = self.thirst.chunks_mut(chunk_size);
                let mut st_it = self.cognitive_state.chunks_mut(chunk_size);

                while let (
                    Some(al), Some(en), Some(cs), Some(ls), Some(ci),
                    Some(ag), Some(hu), Some(th), Some(st),
                ) = (
                    al_it.next(), en_it.next(), cs_it.next(), ls_it.next(), ci_it.next(),
                    ag_it.next(), hu_it.next(), th_it.next(), st_it.next(),
                ) {
                    s.spawn(move || {
                        for i in 0..al.len() {
                            if al[i] == 0 {
                                continue;
                            }
                            ag[i] += dt;
                            let h = (hu[i] + hunger_inc).min(100.0);
                            let t = (th[i] + thirst_inc).min(100.0);
                            hu[i] = h;
                            th[i] = t;
                            if ls[i] != ADULT_ORD {
                                st[i] = 0;
                                continue;
                            }
                            if ci[i] != NONE_ITEM {
                                st[i] = 2;
                            } else if cs[i] == SOLDIER_ORD && en[i] > 30.0 {
                                st[i] = 4;
                            } else if h > 40.0 || en[i] < 60.0 {
                                st[i] = 1;
                            } else {
                                st[i] = 3;
                            }
                        }
                    });
                }
            });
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
        engine.hunger.push(0.0);
        engine.thirst.push(0.0);
        engine.age_in_seconds.push(0.0);
        engine.life_stage.push(3); // ADULT
        engine.carried_item.push(0); // NONE
        engine.cognitive_state.push(0); // IDLE
        engine.active_count += 1;
        engine.spatial_dirty = true;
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
            engine.spatial_dirty = true;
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
    if let Some(engine) = unsafe { ptr.as_mut() } {
        engine.ensure_spatial_fresh();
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

#[no_mangle]
pub extern "C" fn swarmforge_engine_init_cognitive(
    ptr: *mut NativeSimulationEngine,
    entity_id: i32,
    age_sec: f32,
    life_stage: i32,
    hunger: f32,
    thirst: f32,
) {
    if entity_id < 0 {
        return;
    }
    if let Some(engine) = unsafe { ptr.as_mut() } {
        let idx = entity_id as usize;
        if idx < engine.alive.len() {
            engine.age_in_seconds[idx] = age_sec.max(0.0);
            engine.life_stage[idx] = (life_stage & 0xFF) as u8;
            engine.hunger[idx] = hunger.clamp(0.0, 100.0);
            engine.thirst[idx] = thirst.clamp(0.0, 100.0);
        }
    }
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_step_cognitive(
    ptr: *mut NativeSimulationEngine,
    dt: f32,
    q10_factor: f32,
) {
    if let Some(engine) = unsafe { ptr.as_mut() } {
        engine.step_cognitive(dt, q10_factor);
    }
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_get_cognitive_state(
    ptr: *mut NativeSimulationEngine,
    entity_id: i32,
) -> i32 {
    if entity_id < 0 {
        return -1;
    }
    if let Some(engine) = unsafe { ptr.as_ref() } {
        let idx = entity_id as usize;
        if idx < engine.alive.len() && engine.alive[idx] != 0 {
            return engine.cognitive_state[idx] as i32;
        }
    }
    -1
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_set_carried_item(
    ptr: *mut NativeSimulationEngine,
    entity_id: i32,
    item_ord: i32,
) {
    if entity_id < 0 {
        return;
    }
    if let Some(engine) = unsafe { ptr.as_mut() } {
        let idx = entity_id as usize;
        if idx < engine.alive.len() {
            engine.carried_item[idx] = (item_ord & 0xFF) as u8;
        }
    }
}
