/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.gpu;

import org.swarmforge.core.spatial.Morton3D;
import org.swarmforge.core.domain.Terrarium;
import org.swarmforge.core.domain.TerrariumCell;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;

/**
 * Chunked sparse Structure-of-Arrays (SoA) pheromone grid with lazy decay and terrain-aware diffusion.
 *
 * <p>Partitions 3D space into 16x16x16 flat primitive chunks ({@code float[4096 * 8]}) backed by a
 * 64-word active-voxel bitmask, eliminating per-voxel heap allocations, {@code Long} boxing, and
 * fine-grained monitor contention while preserving O(active) iteration complexity.
 *
 * @author Gemini AI Assistant
 * @author Silvère Martin-Michiellot
 */
public class SparsePheromoneGrid {

    private static final float PRUNE_THRESHOLD = 0.001f;
    public static final int PHEROMONE_TYPES = 8;

    static final int CHUNK_SHIFT = 4;
    static final int CHUNK_MASK = 15;
    static final int CHUNK_VOXELS = 4096;

    // Default Pheromone Properties in real-world seconds (0=HOME, 1=FOOD, 2=DANGER, 3=RECRUIT, 4=MARK, 5=GATHER, 6=ATTACK, 7=UNKNOWN)
    private static final float[] DEFAULT_HALF_LIFE_SECONDS = {
            1.6667f, 3.3333f, 0.5000f, 1.3333f, 8.3333f, 5.0000f, 0.3333f, 2.5000f
    };

    private static final float[] DEFAULT_DIFFUSION_RATE = {
            0.05f, 0.08f, 0.15f, 0.06f, 0.02f, 0.03f, 0.10f, 0.04f
    };

    /** Contiguous 16x16x16 flat SoA pheromone chunk with 64-word active bitmask. */
    static final class PheromoneChunk {
        final int baseX, baseY, baseZ;
        final float[] concentrations = new float[CHUNK_VOXELS * PHEROMONE_TYPES];
        final long[] lastUpdatedTick = new long[CHUNK_VOXELS * PHEROMONE_TYPES];
        final long[] activeBitmask = new long[CHUNK_VOXELS >>> 6];
        int activeCount = 0;

        PheromoneChunk(int baseX, int baseY, int baseZ) {
            this.baseX = baseX;
            this.baseY = baseY;
            this.baseZ = baseZ;
        }

        synchronized void markActive(int localIdx) {
            int word = localIdx >>> 6;
            long bit = 1L << (localIdx & 63);
            if ((activeBitmask[word] & bit) == 0L) {
                activeBitmask[word] |= bit;
                activeCount++;
            }
        }

        synchronized void markInactive(int localIdx) {
            int word = localIdx >>> 6;
            long bit = 1L << (localIdx & 63);
            if ((activeBitmask[word] & bit) != 0L) {
                activeBitmask[word] &= ~bit;
                activeCount--;
            }
        }

        synchronized boolean isActive(int localIdx) {
            return (activeBitmask[localIdx >>> 6] & (1L << (localIdx & 63))) != 0L;
        }
    }

    private final float[] halfLifeSeconds;
    private final float[] diffusionRate;
    private final float[] perTickSurfaceDecay = new float[PHEROMONE_TYPES];
    private final float[] perTickSubDecay = new float[PHEROMONE_TYPES];
    private final ConcurrentHashMap<Long, PheromoneChunk> chunks;
    private volatile long currentTick = 0;
    private volatile float simulationStepSeconds = 0.016666667f;
    private volatile float evaporationMultiplier = 1.0f;
    private final int width, height, depth;

    private volatile float windVx = 0.0f;
    private volatile float windVy = 0.0f;
    private volatile float surfaceRainIntensity = 0.0f;

    private Terrarium terrarium;
    private int maxHeightAboveGround = 10;
    private BiPredicate<Integer, TerrariumCell> passabilityChecker;
    private boolean customPassabilityChecker = false;

    public SparsePheromoneGrid(int width, int height, int depth) {
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.chunks = new ConcurrentHashMap<>();
        this.halfLifeSeconds = DEFAULT_HALF_LIFE_SECONDS.clone();
        this.diffusionRate = DEFAULT_DIFFUSION_RATE.clone();
        recomputeDecayFactors();
        this.passabilityChecker = (type, cell) -> cell.isPassable();
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getDepth() { return depth; }
    public float getSimulationStepSeconds() { return simulationStepSeconds; }

    public void setSimulationStepSeconds(float stepSeconds) {
        this.simulationStepSeconds = Math.max(0.0001f, stepSeconds);
        recomputeDecayFactors();
    }

    public void setEvaporationMultiplier(float multiplier) {
        this.evaporationMultiplier = Math.max(0.1f, Math.min(5.0f, multiplier));
        recomputeDecayFactors();
    }

    public void setWindVector(float vx, float vy) {
        this.windVx = vx;
        this.windVy = vy;
    }

    public void setSurfaceRainIntensity(float rain) {
        this.surfaceRainIntensity = Math.max(0.0f, rain);
        recomputeDecayFactors();
    }

    private void recomputeDecayFactors() {
        double surfMult = evaporationMultiplier * (surfaceRainIntensity > 0.0f ? (1.0 + surfaceRainIntensity * 0.08) : 1.0);
        double subMult = Math.max(0.4, evaporationMultiplier * 0.65);
        double dt = simulationStepSeconds;
        for (int t = 0; t < PHEROMONE_TYPES; t++) {
            double hl = halfLifeSeconds[t];
            perTickSurfaceDecay[t] = (float) Math.pow(0.5, (dt * surfMult) / hl);
            perTickSubDecay[t] = (float) Math.pow(0.5, (dt * subMult) / hl);
        }
    }

    public void setTerrarium(Terrarium terrarium) { this.terrarium = terrarium; }
    public Terrarium getTerrarium() { return this.terrarium; }
    public void setMaxHeightAboveGround(int layers) { this.maxHeightAboveGround = Math.max(1, layers); }
    public void setPassabilityChecker(BiPredicate<Integer, TerrariumCell> checker) {
        this.passabilityChecker = checker;
        this.customPassabilityChecker = (checker != null);
    }

    static long chunkKey(int x, int y, int z) {
        return Morton3D.encode(x >>> CHUNK_SHIFT, y >>> CHUNK_SHIFT, z >>> CHUNK_SHIFT);
    }

    static int localIdx(int x, int y, int z) {
        return ((z & CHUNK_MASK) << 8) | ((y & CHUNK_MASK) << 4) | (x & CHUNK_MASK);
    }

    PheromoneChunk getOrCreateChunk(int x, int y, int z) {
        long cKey = chunkKey(x, y, z);
        PheromoneChunk chunk = chunks.get(cKey);
        if (chunk == null) {
            int bx = x & ~CHUNK_MASK, by = y & ~CHUNK_MASK, bz = z & ~CHUNK_MASK;
            chunk = chunks.computeIfAbsent(cKey, k -> new PheromoneChunk(bx, by, bz));
        }
        return chunk;
    }

    boolean isPassable(int x, int y, int z, int pheromoneType) {
        if (terrarium == null) return true;
        if (!inBounds(x, y, z)) return false;
        if (maxHeightAboveGround > 0) {
            int groundZ = (int) terrarium.getSurfaceElevation(x, y);
            if (z - groundZ > maxHeightAboveGround) return false;
        }
        if (customPassabilityChecker) {
            return passabilityChecker == null || passabilityChecker.test(pheromoneType, terrarium.getCell(x, y, z));
        }
        TerrariumCell.Material mat = terrarium.getMaterial(x, y, z);
        return mat == TerrariumCell.Material.AIR || mat == TerrariumCell.Material.CHAMBER;
    }

    public record PheromoneDeposit(int x, int y, int z, int type, float amount) {}

    public void deposit(int x, int y, int z, int type, float amount) {
        if (!inBounds(x, y, z) || type < 0 || type >= PHEROMONE_TYPES || !(amount > 0.0f) || Float.isNaN(amount)) return;
        if (!isPassable(x, y, z, type)) return;
        PheromoneChunk chunk = getOrCreateChunk(x, y, z);
        int local = localIdx(x, y, z);
        int off = local * PHEROMONE_TYPES + type;
        float decayed = computeDecay(chunk.concentrations[off], chunk.lastUpdatedTick[off], type, x, y, z);
        chunk.concentrations[off] = Math.min(1.0f, decayed + amount);
        chunk.lastUpdatedTick[off] = currentTick;
        chunk.markActive(local);
    }

    public void depositBatch(java.util.Collection<PheromoneDeposit> deposits) {
        if (deposits == null || deposits.isEmpty()) return;
        for (PheromoneDeposit d : deposits) {
            deposit(d.x(), d.y(), d.z(), d.type(), d.amount());
        }
    }

    public float read(int x, int y, int z, int type) {
        if (!inBounds(x, y, z) || type < 0 || type >= PHEROMONE_TYPES) return 0f;
        PheromoneChunk chunk = chunks.get(chunkKey(x, y, z));
        if (chunk == null) return 0f;
        int local = localIdx(x, y, z);
        if (!chunk.isActive(local)) return 0f;
        int off = local * PHEROMONE_TYPES + type;
        return computeDecay(chunk.concentrations[off], chunk.lastUpdatedTick[off], type, x, y, z);
    }

    public void clearAt(int x, int y, int z) {
        if (!inBounds(x, y, z)) return;
        PheromoneChunk chunk = chunks.get(chunkKey(x, y, z));
        if (chunk == null) return;
        int local = localIdx(x, y, z);
        if (!chunk.isActive(local)) return;
        int base = local * PHEROMONE_TYPES;
        for (int t = 0; t < PHEROMONE_TYPES; t++) {
            chunk.concentrations[base + t] = 0f;
        }
        chunk.markInactive(local);
        if (terrarium != null) {
            TerrariumCell cell = terrarium.getExistingCell(x, y, z);
            if (cell != null && cell.pheromones() != null) java.util.Arrays.fill(cell.pheromones(), 0f);
        }
    }

    public float getIntensity(int x, int y, int z, int type) { return read(x, y, z, type); }
    public float getConcentration(int x, int y, int z, int type) { return read(x, y, z, type); }

    public float[] readAll(int x, int y, int z) {
        if (!inBounds(x, y, z)) return null;
        PheromoneChunk chunk = chunks.get(chunkKey(x, y, z));
        if (chunk == null) return null;
        int local = localIdx(x, y, z);
        if (!chunk.isActive(local)) return null;
        float[] result = new float[PHEROMONE_TYPES];
        int base = local * PHEROMONE_TYPES;
        for (int t = 0; t < PHEROMONE_TYPES; t++) {
            result[t] = computeDecay(chunk.concentrations[base + t], chunk.lastUpdatedTick[base + t], t, x, y, z);
        }
        return result;
    }

    public float[] getPheromones(int x, int y, int z) {
        float[] all = readAll(x, y, z);
        return all != null ? all : new float[PHEROMONE_TYPES];
    }

    public void setPheromones(int x, int y, int z, float[] values) {
        if (!inBounds(x, y, z) || values == null) return;
        putEntry(Morton3D.encode(x, y, z), values);
    }

    private float computeDecay(float original, long depositTick, int type, int x, int y, int z) {
        if (original <= 0f) return 0f;
        long elapsedTicks = currentTick - depositTick;
        if (elapsedTicks <= 0L) return original;
        float surfaceZ = terrarium != null ? terrarium.getSurfaceElevation(x, y) : 16.0f;
        float singleTickFactor = (z >= surfaceZ) ? perTickSurfaceDecay[type] : perTickSubDecay[type];
        if (elapsedTicks == 1L) return original * singleTickFactor;
        if (elapsedTicks == 2L) return original * singleTickFactor * singleTickFactor;
        return (float) (original * Math.pow(singleTickFactor, elapsedTicks));
    }

    public void tick() {
        currentTick++;
        if (currentTick % 100 == 0) prune();
        if (currentTick % 10 == 0) syncToTerrarium();
    }

    public void syncToTerrarium() {
        if (terrarium == null) return;
        for (PheromoneChunk chunk : chunks.values()) {
            if (chunk.activeCount == 0) continue;
            for (int w = 0; w < chunk.activeBitmask.length; w++) {
                long bits = chunk.activeBitmask[w];
                while (bits != 0L) {
                    int bitIdx = Long.numberOfTrailingZeros(bits);
                    bits &= (bits - 1L);
                    int local = (w << 6) | bitIdx;
                    int x = chunk.baseX + (local & CHUNK_MASK);
                    int y = chunk.baseY + ((local >>> 4) & CHUNK_MASK);
                    int z = chunk.baseZ + (local >>> 8);
                    TerrariumCell cell = terrarium.getExistingCell(x, y, z);
                    if (cell != null && cell.pheromones() != null) {
                        float[] p = cell.pheromones();
                        int base = local * PHEROMONE_TYPES;
                        for (int t = 0; t < PHEROMONE_TYPES; t++) {
                            p[t] = computeDecay(chunk.concentrations[base + t], chunk.lastUpdatedTick[base + t], t, x, y, z);
                        }
                    }
                }
            }
        }
    }

    public void prune() {
        chunks.entrySet().removeIf(e -> {
            PheromoneChunk chunk = e.getValue();
            for (int w = 0; w < chunk.activeBitmask.length; w++) {
                long bits = chunk.activeBitmask[w];
                while (bits != 0L) {
                    int bitIdx = Long.numberOfTrailingZeros(bits);
                    bits &= (bits - 1L);
                    int local = (w << 6) | bitIdx;
                    int x = chunk.baseX + (local & CHUNK_MASK);
                    int y = chunk.baseY + ((local >>> 4) & CHUNK_MASK);
                    int z = chunk.baseZ + (local >>> 8);
                    int base = local * PHEROMONE_TYPES;
                    boolean alive = false;
                    for (int t = 0; t < PHEROMONE_TYPES; t++) {
                        if (computeDecay(chunk.concentrations[base + t], chunk.lastUpdatedTick[base + t], t, x, y, z) >= PRUNE_THRESHOLD) {
                            alive = true;
                            break;
                        }
                    }
                    if (!alive) {
                        for (int t = 0; t < PHEROMONE_TYPES; t++) chunk.concentrations[base + t] = 0f;
                        chunk.markInactive(local);
                        if (terrarium != null) {
                            TerrariumCell cell = terrarium.getExistingCell(x, y, z);
                            if (cell != null && cell.pheromones() != null) java.util.Arrays.fill(cell.pheromones(), 0f);
                        }
                    }
                }
            }
            return chunk.activeCount <= 0;
        });
    }

    ConcurrentHashMap<Long, PheromoneChunk> getChunks() { return chunks; }
    float[] getDiffusionRates() { return diffusionRate; }
    float getWindVx() { return windVx; }
    float getWindVy() { return windVy; }

    float computeDecayInternal(float original, long depositTick, int type, int x, int y, int z) {
        return computeDecay(original, depositTick, type, x, y, z);
    }

    public void diffuse() {
        SparsePheromoneDiffusionKernel.diffuse(this);
    }

    private boolean inBounds(int x, int y, int z) {
        return x >= 0 && x < width && y >= 0 && y < height && z >= 0 && z < depth;
    }

    public int getActiveEntryCount() {
        int total = 0;
        for (PheromoneChunk c : chunks.values()) {
            total += c.activeCount;
        }
        return total;
    }

    public void clear() { chunks.clear(); }
    public long getCurrentTick() { return currentTick; }

    public void setHalfLifeSeconds(int type, float seconds) {
        if (type >= 0 && type < PHEROMONE_TYPES) {
            halfLifeSeconds[type] = Math.max(0.01f, seconds);
            recomputeDecayFactors();
        }
    }

    public void setDiffusionRate(int type, float rate) {
        if (type >= 0 && type < PHEROMONE_TYPES) {
            diffusionRate[type] = Math.max(0, Math.min(1, rate));
        }
    }

    public Map<Long, float[]> getAllEntries() {
        Map<Long, float[]> snapshot = new java.util.HashMap<>();
        for (PheromoneChunk chunk : chunks.values()) {
            if (chunk.activeCount == 0) continue;
            for (int w = 0; w < chunk.activeBitmask.length; w++) {
                long bits = chunk.activeBitmask[w];
                while (bits != 0L) {
                    int bitIdx = Long.numberOfTrailingZeros(bits);
                    bits &= (bits - 1L);
                    int local = (w << 6) | bitIdx;
                    int x = chunk.baseX + (local & CHUNK_MASK);
                    int y = chunk.baseY + ((local >>> 4) & CHUNK_MASK);
                    int z = chunk.baseZ + (local >>> 8);
                    int base = local * PHEROMONE_TYPES;
                    float[] vals = new float[PHEROMONE_TYPES];
                    for (int t = 0; t < PHEROMONE_TYPES; t++) {
                        float v = computeDecay(chunk.concentrations[base + t], chunk.lastUpdatedTick[base + t], t, x, y, z);
                        vals[t] = (v < PRUNE_THRESHOLD) ? 0f : v;
                    }
                    snapshot.put(Morton3D.encode(x, y, z), vals);
                }
            }
        }
        return snapshot;
    }

    public void putEntry(long key, float[] values) {
        if (values == null) return;
        int x = Morton3D.decodeX(key);
        int y = Morton3D.decodeY(key);
        int z = Morton3D.decodeZ(key);
        if (!inBounds(x, y, z)) return;
        PheromoneChunk chunk = getOrCreateChunk(x, y, z);
        int local = localIdx(x, y, z);
        int base = local * PHEROMONE_TYPES;
        int len = Math.min(values.length, PHEROMONE_TYPES);
        for (int t = 0; t < len; t++) {
            chunk.concentrations[base + t] = values[t];
            chunk.lastUpdatedTick[base + t] = currentTick;
        }
        chunk.markActive(local);
    }

    public byte[] serialize() {
        try {
            Map<Long, float[]> entries = getAllEntries();
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            java.io.DataOutputStream dos = new java.io.DataOutputStream(baos);
            dos.writeInt(1);
            dos.writeInt(entries.size());
            for (Map.Entry<Long, float[]> e : entries.entrySet()) {
                dos.writeLong(e.getKey());
                for (float val : e.getValue()) {
                    dos.writeFloat(val);
                }
            }
            return baos.toByteArray();
        } catch (java.io.IOException e) {
            return new byte[0];
        }
    }
}
