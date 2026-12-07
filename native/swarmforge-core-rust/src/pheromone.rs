//! 3D Pheromone grid with diffusion, decay, and evaporation PDE solver.

pub struct PheromoneGrid {
    pub width: usize,
    pub depth: usize,
    pub height: usize,
    pub trail_field: Vec<f32>,
    pub alarm_field: Vec<f32>,
    scratch_field: Vec<f32>,
    pub diffusion_rate: f32,
    pub evaporation_rate: f32,
    pub active: bool,
}

impl PheromoneGrid {
    pub fn new(width: usize, depth: usize, height: usize) -> Self {
        let size = width * depth * height;
        Self {
            width,
            depth,
            height,
            trail_field: vec![0.0; size],
            alarm_field: vec![0.0; size],
            scratch_field: vec![0.0; size],
            diffusion_rate: 0.05,
            evaporation_rate: 0.002,
            active: false,
        }
    }

    #[inline(always)]
    fn index(&self, x: usize, y: usize, z: usize) -> usize {
        (z * self.depth + y) * self.width + x
    }

    pub fn deposit(&mut self, x: f32, y: f32, z: f32, p_type: u8, amount: f32) {
        let ix = (x as usize).min(self.width.saturating_sub(1));
        let iy = (y as usize).min(self.depth.saturating_sub(1));
        let iz = (z as usize).min(self.height.saturating_sub(1));
        let idx = self.index(ix, iy, iz);

        if amount > 0.0 {
            self.active = true;
        }
        if p_type == 0 {
            self.trail_field[idx] = (self.trail_field[idx] + amount).min(100.0);
        } else {
            self.alarm_field[idx] = (self.alarm_field[idx] + amount).min(100.0);
        }
    }

    pub fn sample(&self, x: f32, y: f32, z: f32, p_type: u8) -> f32 {
        let ix = (x as usize).min(self.width.saturating_sub(1));
        let iy = (y as usize).min(self.depth.saturating_sub(1));
        let iz = (z as usize).min(self.height.saturating_sub(1));
        let idx = self.index(ix, iy, iz);

        if p_type == 0 {
            self.trail_field[idx]
        } else {
            self.alarm_field[idx]
        }
    }

    pub fn step_diffusion(&mut self, dt: f32) {
        if !self.active {
            return;
        }
        let decay = (1.0 - self.evaporation_rate * dt).max(0.0);
        let diff = (self.diffusion_rate * dt).clamp(0.0, 0.16);
        let w = self.width;
        let d = self.depth;
        let h = self.height;
        let any_trail = Self::diffuse_field(&mut self.trail_field, &mut self.scratch_field, w, d, h, diff, decay);
        let any_alarm = Self::diffuse_field(&mut self.alarm_field, &mut self.scratch_field, w, d, h, diff, decay);
        self.active = any_trail || any_alarm;
    }

    fn diffuse_field(field: &mut Vec<f32>, next: &mut Vec<f32>, w: usize, d: usize, h: usize, diff: f32, decay: f32) -> bool {
        next.fill(0.0);
        let mut any_nonzero = false;

        for z in 0..h {
            for y in 0..d {
                for x in 0..w {
                    let idx = (z * d + y) * w + x;
                    let c = field[idx];
                    let mut neighbor_sum = 0.0f32;
                    let mut n_count = 0.0f32;
                    if x > 0     { neighbor_sum += field[idx - 1]; n_count += 1.0; }
                    if x + 1 < w { neighbor_sum += field[idx + 1]; n_count += 1.0; }
                    if y > 0     { neighbor_sum += field[idx - w]; n_count += 1.0; }
                    if y + 1 < d { neighbor_sum += field[idx + w]; n_count += 1.0; }
                    if z > 0     { neighbor_sum += field[idx - w * d]; n_count += 1.0; }
                    if z + 1 < h { neighbor_sum += field[idx + w * d]; n_count += 1.0; }

                    let laplacian = if n_count > 0.0 { (neighbor_sum / n_count) - c } else { 0.0 };
                    let updated = (c + diff * laplacian) * decay;
                    if updated > 0.0001 {
                        next[idx] = updated;
                        any_nonzero = true;
                    }
                }
            }
        }
        std::mem::swap(field, next);
        any_nonzero
    }
}
