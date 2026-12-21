//! C Foreign Function Interface (FFI) bindings for Java 21 Project Panama.

use crate::pheromone::PheromoneGrid;
use crate::spatial::SpatialGrid;
use std::sync::atomic::{AtomicUsize, Ordering};
use std::sync::{Arc, Condvar, Mutex};
use std::thread::{self, JoinHandle};

// ── Persistent Zero-Crate Worker Thread Pool ──────────────────────────────────

struct PoolTask {
    func: fn(usize, usize),
    ctx_ptr: usize,
    generation: u64,
    remaining: usize,
    shutdown: bool,
}

struct PersistentThreadPool {
    state: Arc<(Mutex<PoolTask>, Condvar, Condvar)>,
    workers: Vec<JoinHandle<()>>,
    num_threads: usize,
}

impl PersistentThreadPool {
    fn new(num_threads: usize) -> Self {
        let count = num_threads.max(1);
        let state = Arc::new((
            Mutex::new(PoolTask {
                func: |_, _| {},
                ctx_ptr: 0,
                generation: 0,
                remaining: 0,
                shutdown: false,
            }),
            Condvar::new(),
            Condvar::new(),
        ));
        let mut workers = Vec::with_capacity(count.saturating_sub(1));
        for worker_id in 1..count {
            let st = Arc::clone(&state);
            workers.push(thread::spawn(move || {
                let mut seen_gen = 0u64;
                loop {
                    let (func, ctx_ptr) = {
                        let mut guard = st.0.lock().unwrap();
                        while !guard.shutdown && guard.generation == seen_gen {
                            guard = st.1.wait(guard).unwrap();
                        }
                        if guard.shutdown {
                            return;
                        }
                        seen_gen = guard.generation;
                        (guard.func, guard.ctx_ptr)
                    };
                    func(worker_id, ctx_ptr);
                    let mut guard = st.0.lock().unwrap();
                    guard.remaining -= 1;
                    if guard.remaining == 0 {
                        st.2.notify_one();
                    }
                }
            }));
        }
        Self {
            state,
            workers,
            num_threads: count,
        }
    }

    #[inline]
    fn execute(&self, func: fn(usize, usize), ctx_ptr: usize) {
        if self.num_threads <= 1 {
            func(0, ctx_ptr);
            return;
        }
        {
            let mut guard = self.state.0.lock().unwrap();
            guard.func = func;
            guard.ctx_ptr = ctx_ptr;
            guard.remaining = self.num_threads - 1;
            guard.generation += 1;
            self.state.1.notify_all();
        }
        // Main thread processes slice 0 concurrently with worker threads 1..num_threads
        func(0, ctx_ptr);
        let mut guard = self.state.0.lock().unwrap();
        while guard.remaining > 0 {
            guard = self.state.2.wait(guard).unwrap();
        }
    }
}

impl Drop for PersistentThreadPool {
    fn drop(&mut self) {
        {
            let mut guard = self.state.0.lock().unwrap();
            guard.shutdown = true;
            self.state.1.notify_all();
        }
        for h in self.workers.drain(..) {
            let _ = h.join();
        }
    }
}

// ── Native SoA Engine ─────────────────────────────────────────────────────────

pub struct NativeSimulationEngine {
    pub width: f32,
    pub depth: f32,
    pub height: f32,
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
    pub hunger: Vec<f32>,
    pub thirst: Vec<f32>,
    pub age_in_seconds: Vec<f32>,
    pub life_stage: Vec<u8>,
    pub carried_item: Vec<u8>,
    pub cognitive_state: Vec<u8>,
    pub active_count: usize,
    pub next_id: u32,
    pub free_slots: Vec<usize>,
    pub spatial: SpatialGrid,
    pub spatial_dirty: bool,
    pub pheromones: PheromoneGrid,
    pub surface_temp: f32,
    pub surface_moisture: f32,
    pub leaf_litter: f32,
    pool: PersistentThreadPool,
}

struct StepCtx {
    px: *mut f32,
    py: *mut f32,
    pz: *mut f32,
    vx: *mut f32,
    vy: *mut f32,
    vz: *mut f32,
    en: *mut f32,
    hp: *mut f32,
    al: *mut u8,
    n: usize,
    threads: usize,
    dt: f32,
    w: f32,
    d: f32,
    h: f32,
    deaths: AtomicUsize,
}

fn step_worker(tid: usize, ctx_ptr: usize) {
    let ctx = unsafe { &*(ctx_ptr as *const StepCtx) };
    let chunk = (ctx.n + ctx.threads - 1) / ctx.threads;
    let start = tid * chunk;
    if start >= ctx.n {
        return;
    }
    let end = (start + chunk).min(ctx.n);
    let dt = ctx.dt;
    let w = ctx.w;
    let d = ctx.d;
    let h = ctx.h;
    let energy_decay = 0.01 * dt;
    let starve_damage = 5.0 * dt;
    let mut local_deaths = 0usize;

    unsafe {
        for i in start..end {
            if *ctx.al.add(i) == 0 {
                continue;
            }
            let vx = *ctx.vx.add(i);
            let vy = *ctx.vy.add(i);
            let vz = *ctx.vz.add(i);
            let mut nx = *ctx.px.add(i) + vx * dt;
            let mut ny = *ctx.py.add(i) + vy * dt;
            let mut nz = *ctx.pz.add(i) + vz * dt;

            if nx < 0.0 {
                nx = 0.0;
                *ctx.vx.add(i) = -vx;
            } else if nx > w {
                nx = w;
                *ctx.vx.add(i) = -vx;
            }
            if ny < 0.0 {
                ny = 0.0;
                *ctx.vy.add(i) = -vy;
            } else if ny > d {
                ny = d;
                *ctx.vy.add(i) = -vy;
            }
            if nz < 0.0 {
                nz = 0.0;
                *ctx.vz.add(i) = -vz;
            } else if nz > h {
                nz = h;
                *ctx.vz.add(i) = -vz;
            }

            *ctx.px.add(i) = nx;
            *ctx.py.add(i) = ny;
            *ctx.pz.add(i) = nz;

            let ne = (*ctx.en.add(i) - energy_decay).max(0.0);
            *ctx.en.add(i) = ne;
            if ne <= 0.0 {
                let nh = (*ctx.hp.add(i) - starve_damage).max(0.0);
                *ctx.hp.add(i) = nh;
                if nh <= 0.0 {
                    *ctx.al.add(i) = 2; // Sentinel for newly starved slot to reclaim into free_slots
                    local_deaths += 1;
                }
            }
        }
    }
    if local_deaths > 0 {
        ctx.deaths.fetch_add(local_deaths, Ordering::Relaxed);
    }
}

struct CogCtx {
    al: *const u8,
    en: *const f32,
    cs: *const u8,
    ls: *const u8,
    ci: *const u8,
    ag: *mut f32,
    hu: *mut f32,
    th: *mut f32,
    st: *mut u8,
    n: usize,
    threads: usize,
    dt: f32,
    hunger_inc: f32,
    thirst_inc: f32,
}

fn cog_worker(tid: usize, ctx_ptr: usize) {
    let ctx = unsafe { &*(ctx_ptr as *const CogCtx) };
    let chunk = (ctx.n + ctx.threads - 1) / ctx.threads;
    let start = tid * chunk;
    if start >= ctx.n {
        return;
    }
    let end = (start + chunk).min(ctx.n);
    const ADULT_ORD: u8 = 3;
    const SOLDIER_ORD: u8 = 3;
    const NONE_ITEM: u8 = 0;

    unsafe {
        for i in start..end {
            if *ctx.al.add(i) == 0 {
                continue;
            }
            *ctx.ag.add(i) += ctx.dt;
            let h = (*ctx.hu.add(i) + ctx.hunger_inc).min(100.0);
            let t = (*ctx.th.add(i) + ctx.thirst_inc).min(100.0);
            *ctx.hu.add(i) = h;
            *ctx.th.add(i) = t;
            if *ctx.ls.add(i) != ADULT_ORD {
                *ctx.st.add(i) = 0;
                continue;
            }
            if *ctx.ci.add(i) != NONE_ITEM {
                *ctx.st.add(i) = 2;
            } else if *ctx.cs.add(i) == SOLDIER_ORD && *ctx.en.add(i) > 30.0 {
                *ctx.st.add(i) = 4;
            } else if h > 40.0 || *ctx.en.add(i) < 60.0 {
                *ctx.st.add(i) = 1;
            } else {
                *ctx.st.add(i) = 3;
            }
        }
    }
}

impl NativeSimulationEngine {
    pub fn new(w: i32, d: i32, h: i32) -> Self {
        let cap = 16384;
        let threads = thread::available_parallelism().map(|p| p.get()).unwrap_or(1);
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
            free_slots: Vec::new(),
            spatial: SpatialGrid::new(),
            spatial_dirty: false,
            pheromones: PheromoneGrid::new(w.max(1) as usize, d.max(1) as usize, h.max(1) as usize),
            surface_temp: 20.0,
            surface_moisture: 0.5,
            leaf_litter: 100.0,
            pool: PersistentThreadPool::new(threads),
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
        let n = self.alive.len();
        if n == 0 {
            return;
        }
        let use_threads = if n <= 10_000 { 1 } else { self.pool.num_threads };
        let ctx = StepCtx {
            px: self.pos_x.as_mut_ptr(),
            py: self.pos_y.as_mut_ptr(),
            pz: self.pos_z.as_mut_ptr(),
            vx: self.vel_x.as_mut_ptr(),
            vy: self.vel_y.as_mut_ptr(),
            vz: self.vel_z.as_mut_ptr(),
            en: self.energy.as_mut_ptr(),
            hp: self.health.as_mut_ptr(),
            al: self.alive.as_mut_ptr(),
            n,
            threads: use_threads,
            dt,
            w: self.width,
            d: self.depth,
            h: self.height,
            deaths: AtomicUsize::new(0),
        };
        let ptr = &ctx as *const StepCtx as usize;
        if use_threads <= 1 {
            step_worker(0, ptr);
        } else {
            self.pool.execute(step_worker, ptr);
        }
        let total_deaths = ctx.deaths.load(Ordering::Relaxed);
        if total_deaths > 0 {
            self.active_count = self.active_count.saturating_sub(total_deaths);
            for i in 0..n {
                if self.alive[i] == 2 {
                    self.alive[i] = 0;
                    self.free_slots.push(i);
                }
            }
        }
        self.spatial_dirty = true;
    }

    pub fn step_cognitive(&mut self, dt: f32, q10_factor: f32) {
        let n = self.alive.len();
        if n == 0 || dt <= 0.0 {
            return;
        }
        let q10 = q10_factor.clamp(0.2, 5.0);
        let use_threads = if n <= 10_000 { 1 } else { self.pool.num_threads };
        let ctx = CogCtx {
            al: self.alive.as_ptr(),
            en: self.energy.as_ptr(),
            cs: self.caste.as_ptr(),
            ls: self.life_stage.as_ptr(),
            ci: self.carried_item.as_ptr(),
            ag: self.age_in_seconds.as_mut_ptr(),
            hu: self.hunger.as_mut_ptr(),
            th: self.thirst.as_mut_ptr(),
            st: self.cognitive_state.as_mut_ptr(),
            n,
            threads: use_threads,
            dt,
            hunger_inc: 0.05 * dt * q10,
            thirst_inc: 0.03 * dt * q10,
        };
        let ptr = &ctx as *const CogCtx as usize;
        if use_threads <= 1 {
            cog_worker(0, ptr);
        } else {
            self.pool.execute(cog_worker, ptr);
        }
    }
}

// ── C ABI Exported Functions (13 Symbols) ─────────────────────────────────────

#[no_mangle]
pub extern "C" fn swarmforge_engine_create(w: i32, d: i32, h: i32) -> *mut NativeSimulationEngine {
    Box::into_raw(Box::new(NativeSimulationEngine::new(w, d, h)))
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_destroy(ptr: *mut NativeSimulationEngine) {
    if !ptr.is_null() {
        unsafe { drop(Box::from_raw(ptr)); }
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
    health: f32,
) -> i32 {
    if let Some(engine) = unsafe { ptr.as_mut() } {
        if let Some(idx) = engine.free_slots.pop() {
            let vx = ((idx as f32 * 0.137).sin()) * 0.2;
            let vy = ((idx as f32 * 0.173).cos()) * 0.2;
            engine.pos_x[idx] = x;
            engine.pos_y[idx] = y;
            engine.pos_z[idx] = z;
            engine.vel_x[idx] = vx;
            engine.vel_y[idx] = vy;
            engine.vel_z[idx] = 0.0;
            engine.heading[idx] = 0.0;
            engine.health[idx] = health;
            engine.energy[idx] = energy;
            engine.caste[idx] = (caste & 0xFF) as u8;
            engine.alive[idx] = 1;
            engine.hunger[idx] = 0.0;
            engine.thirst[idx] = 0.0;
            engine.age_in_seconds[idx] = 0.0;
            engine.life_stage[idx] = 3;
            engine.carried_item[idx] = 0;
            engine.cognitive_state[idx] = 0;
            engine.active_count += 1;
            engine.spatial_dirty = true;
            return idx as i32;
        }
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
        engine.health.push(health);
        engine.energy.push(energy);
        engine.caste.push((caste & 0xFF) as u8);
        engine.alive.push(1);
        engine.hunger.push(0.0);
        engine.thirst.push(0.0);
        engine.age_in_seconds.push(0.0);
        engine.life_stage.push(3);
        engine.carried_item.push(0);
        engine.cognitive_state.push(0);
        engine.active_count += 1;
        engine.spatial_dirty = true;
        id as i32
    } else {
        -1
    }
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_despawn_entity(ptr: *mut NativeSimulationEngine, entity_id: i32) -> i32 {
    if entity_id < 0 { return 0; }
    if let Some(engine) = unsafe { ptr.as_mut() } {
        let idx = entity_id as usize;
        if idx < engine.alive.len() && engine.alive[idx] != 0 {
            engine.alive[idx] = 0;
            engine.active_count = engine.active_count.saturating_sub(1);
            engine.free_slots.push(idx);
            engine.spatial_dirty = true;
            return 1;
        }
    }
    0
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_get_entity_count(ptr: *mut NativeSimulationEngine) -> i32 {
    if let Some(engine) = unsafe { ptr.as_ref() } { engine.active_count as i32 } else { 0 }
}

#[no_mangle]
pub extern "C" fn swarmforge_engine_get_entity_pos(
    ptr: *mut NativeSimulationEngine,
    entity_id: i32,
    out_xyz: *mut f32,
) -> i32 {
    if ptr.is_null() || out_xyz.is_null() || entity_id < 0 { return 0; }
    if let Some(engine) = unsafe { ptr.as_ref() } {
        let idx = entity_id as usize;
        if idx < engine.alive.len() && engine.alive[idx] != 0 {
            unsafe {
                *out_xyz.add(0) = engine.pos_x[idx];
                *out_xyz.add(1) = engine.pos_y[idx];
                *out_xyz.add(2) = engine.pos_z[idx];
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
    if ptr.is_null() || out_buf.is_null() || max_count <= 0 { return 0; }
    if let Some(engine) = unsafe { ptr.as_mut() } {
        engine.ensure_spatial_fresh();
        unsafe {
            engine.spatial.query_radius_exact(
                x, y, z, radius,
                &engine.pos_x, &engine.pos_y, &engine.pos_z, &engine.alive,
                out_buf, max_count as usize,
            ) as i32
        }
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
    if entity_id < 0 { return; }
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
    if entity_id < 0 { return -1; }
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
    if entity_id < 0 { return; }
    if let Some(engine) = unsafe { ptr.as_mut() } {
        let idx = entity_id as usize;
        if idx < engine.alive.len() {
            engine.carried_item[idx] = (item_ord & 0xFF) as u8;
        }
    }
}
