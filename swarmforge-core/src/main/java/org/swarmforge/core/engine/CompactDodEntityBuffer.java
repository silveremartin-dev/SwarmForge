package org.swarmforge.core.engine;
import org.swarmforge.core.domain.Caste;
import org.swarmforge.core.domain.Job;

import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.VectorSpecies;
import org.swarmforge.core.domain.Vector3f;
import org.swarmforge.core.spatial.Morton3D;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * High-performance Data-Oriented Design (DOD) compact memory buffer for massive entity simulation.
 *
 * Employs a Structure-of-Arrays (SoA) layout with contiguous primitive arrays:
 *  - Eliminates JVM object header overhead (from 32 bytes/entity down to 4-8 bytes/field).
 *  - Delivers maximum L1/L2/L3 CPU cache line utilization and SIMD auto-vectorization.
 *  - 0 GC allocation overhead during steady-state ticks.
 *  - Maintains bit-for-bit mathematical and physical parity with the native Rust simulation engine.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant (Google DeepMind)
 */
public final class CompactDodEntityBuffer {

    private static final int INITIAL_CAPACITY = 16_384;
    private static final float GROWTH_FACTOR = 1.75f;

    // SoA (Structure-of-Arrays) Contiguous Primitive Memory
    public float[] posX;
    public float[] posY;
    public float[] posZ;

    public float[] velX;
    public float[] velY;
    public float[] velZ;

    public float[] health;
    public float[] energy;
    public float[] heading;

    public byte[] caste;
    public byte[] job;
    public byte[] alive;

    public long[] colonyMsb;
    public long[] colonyLsb;
    public long[] mortonCodes;
    public int[] slotToEntityId;
    private int[] entityIdToSlot;
    private int nextEntityId = 0;

    private int count = 0;
    private int capacity = 0;
    private final java.util.concurrent.atomic.AtomicInteger aliveCount = new java.util.concurrent.atomic.AtomicInteger(0);

    public CompactDodEntityBuffer() {
        this(INITIAL_CAPACITY);
    }

    public CompactDodEntityBuffer(int initialCapacity) {
        ensureCapacity(Math.max(128, initialCapacity));
    }

    public synchronized void ensureCapacity(int minCapacity) {
        if (minCapacity <= capacity) {
            return;
        }
        int newCap = (int) Math.max(minCapacity, capacity * GROWTH_FACTOR);
        if (newCap < minCapacity) newCap = minCapacity;

        posX = (posX == null) ? new float[newCap] : Arrays.copyOf(posX, newCap);
        posY = (posY == null) ? new float[newCap] : Arrays.copyOf(posY, newCap);
        posZ = (posZ == null) ? new float[newCap] : Arrays.copyOf(posZ, newCap);

        velX = (velX == null) ? new float[newCap] : Arrays.copyOf(velX, newCap);
        velY = (velY == null) ? new float[newCap] : Arrays.copyOf(velY, newCap);
        velZ = (velZ == null) ? new float[newCap] : Arrays.copyOf(velZ, newCap);

        health = (health == null) ? new float[newCap] : Arrays.copyOf(health, newCap);
        energy = (energy == null) ? new float[newCap] : Arrays.copyOf(energy, newCap);
        heading = (heading == null) ? new float[newCap] : Arrays.copyOf(heading, newCap);

        caste = (caste == null) ? new byte[newCap] : Arrays.copyOf(caste, newCap);
        job = (job == null) ? new byte[newCap] : Arrays.copyOf(job, newCap);
        alive = (alive == null) ? new byte[newCap] : Arrays.copyOf(alive, newCap);

        colonyMsb = (colonyMsb == null) ? new long[newCap] : Arrays.copyOf(colonyMsb, newCap);
        colonyLsb = (colonyLsb == null) ? new long[newCap] : Arrays.copyOf(colonyLsb, newCap);
        mortonCodes = (mortonCodes == null) ? new long[newCap] : Arrays.copyOf(mortonCodes, newCap);
        slotToEntityId = (slotToEntityId == null) ? new int[newCap] : Arrays.copyOf(slotToEntityId, newCap);
        if (entityIdToSlot == null) {
            entityIdToSlot = new int[newCap];
            Arrays.fill(entityIdToSlot, -1);
        } else if (entityIdToSlot.length < newCap) {
            int oldLen = entityIdToSlot.length;
            entityIdToSlot = Arrays.copyOf(entityIdToSlot, newCap);
            Arrays.fill(entityIdToSlot, oldLen, newCap, -1);
        }

        this.capacity = newCap;
    }

    /**
     * Spawns an ant entity into the compact DOD buffer.
     * @return Index (entity ID) in the DOD buffer.
     */
    public synchronized int spawn(UUID colonyId, Caste casteType, Job jobType, float x, float y, float z) {
        ensureCapacity(count + 1);
        return spawnUnchecked(colonyId, casteType, jobType, x, y, z);
    }

    /**
     * Lock-free entity spawn for batch synchronization when capacity is already ensured.
     */
    public int spawnUnchecked(UUID colonyId, Caste casteType, Job jobType,
                              float x, float y, float z) {
        int idx = count;

        posX[idx] = x;
        posY[idx] = y;
        posZ[idx] = z;

        // Deterministic initial velocities matching standard scenario behavior
        float randVx = (float) ((Math.sin(idx * 0.137) * 0.2));
        float randVy = (float) ((Math.cos(idx * 0.173) * 0.2));
        float randVz = 0.0f;

        velX[idx] = randVx;
        velY[idx] = randVy;
        velZ[idx] = randVz;

        health[idx] = 100.0f;
        energy[idx] = 100.0f;
        heading[idx] = 0.0f;

        caste[idx] = casteType != null ? (byte) casteType.ordinal() : 0;
        job[idx] = jobType != null ? (byte) jobType.ordinal() : 0;
        alive[idx] = 1;

        if (colonyId != null) {
            colonyMsb[idx] = colonyId.getMostSignificantBits();
            colonyLsb[idx] = colonyId.getLeastSignificantBits();
        } else {
            colonyMsb[idx] = 0L;
            colonyLsb[idx] = 0L;
        }

        mortonCodes[idx] = Morton3D.encode((int) Math.max(0, x), (int) Math.max(0, y), (int) Math.max(0, z));
        int eid = nextEntityId++;
        if (eid >= entityIdToSlot.length) {
            int oldLen = entityIdToSlot.length;
            int newLen = Math.max(eid + 1, (int) (oldLen * GROWTH_FACTOR) + 16);
            entityIdToSlot = Arrays.copyOf(entityIdToSlot, newLen);
            Arrays.fill(entityIdToSlot, oldLen, newLen, -1);
        }
        slotToEntityId[idx] = eid;
        entityIdToSlot[eid] = idx;
        count++;
        aliveCount.incrementAndGet();
        return eid;
    }

    /** Resolves an external stable entity ID to its current compacted SoA array slot in O(1) time. */
    public int resolveSlot(int entityId) {
        return (entityId < 0 || entityId >= nextEntityId) ? -1 : entityIdToSlot[entityId];
    }

    /** Marks an entity as dead/despawned in the DOD buffer in O(1) time. */
    public synchronized boolean despawn(int entityId) {
        return despawnSlot(resolveSlot(entityId));
    }

    /** Marks a specific SoA slot as dead in O(1) time. */
    public synchronized boolean despawnSlot(int slot) {
        if (slot < 0 || slot >= count || alive[slot] == 0) return false;
        alive[slot] = 0;
        aliveCount.decrementAndGet();
        return true;
    }

    /** Removes a SoA slot in O(1) time via swap-with-last compaction across paired SoA buffers. */
    public synchronized int removeSlotSwapWithLast(int slot, DodCognitiveStateBuffer cog) {
        return removeSlotSwapWithLast(slot, cog, null);
    }

    /** Removes a SoA slot in O(1) time via swap-with-last compaction across all 3 paired SoA buffers. */
    public synchronized int removeSlotSwapWithLast(int slot, DodCognitiveStateBuffer cog, DodEntityMetadataBuffer meta) {
        if (slot < 0 || slot >= count) return -1;
        if (alive[slot] != 0) aliveCount.decrementAndGet();
        int removedEid = slotToEntityId[slot];
        if (removedEid >= 0 && removedEid < entityIdToSlot.length) entityIdToSlot[removedEid] = -1;
        int last = count - 1;
        if (slot != last) {
            posX[slot] = posX[last]; posY[slot] = posY[last]; posZ[slot] = posZ[last];
            velX[slot] = velX[last]; velY[slot] = velY[last]; velZ[slot] = velZ[last];
            health[slot] = health[last]; energy[slot] = energy[last]; heading[slot] = heading[last];
            caste[slot] = caste[last]; job[slot] = job[last]; alive[slot] = alive[last];
            colonyMsb[slot] = colonyMsb[last]; colonyLsb[slot] = colonyLsb[last]; mortonCodes[slot] = mortonCodes[last];
            int movedEid = slotToEntityId[last];
            slotToEntityId[slot] = movedEid;
            if (movedEid >= 0 && movedEid < entityIdToSlot.length) entityIdToSlot[movedEid] = slot;
            if (cog != null) cog.copySlot(last, slot);
            if (meta != null) meta.copySlot(last, slot);
        }
        if (meta != null) meta.clearRefs(last);
        alive[last] = 0;
        count = last;
        return last;
    }

    /**
     * Executes a high-throughput, cache-aligned SIMD vectorized physical step over all entities.
     *
     * @param dt Timestep duration in seconds.
     * @param boundX Domain maximum X bound.
     * @param boundY Domain maximum Y bound.
     * @param boundZ Domain maximum Z bound.
     */
    public void step(float dt, float boundX, float boundY, float boundZ) {
        stepChunk(0, count, dt, boundX, boundY, boundZ);
    }

    /**
     * Executes parallelized SIMD physical updates partitioned across available CPU worker threads.
     */
    public void stepParallel(float dt, float boundX, float boundY, float boundZ, int numThreads) {
        final int n = count;
        if (n <= 10_000 || numThreads <= 1) {
            stepChunk(0, n, dt, boundX, boundY, boundZ);
            return;
        }

        int threads = Math.min(numThreads, Runtime.getRuntime().availableProcessors());
        int chunkSize = (n + threads - 1) / threads;

        java.util.stream.IntStream.range(0, threads).parallel().forEach(t -> {
            int start = t * chunkSize;
            int end = Math.min(n, start + chunkSize);
            if (start < end) {
                stepChunk(start, end, dt, boundX, boundY, boundZ);
            }
        });
    }

    private static final VectorSpecies<Float> SPECIES = FloatVector.SPECIES_PREFERRED;

    private void stepChunk(int start, int end, float dt, float boundX, float boundY, float boundZ) {
        final float[] px = posX;
        final float[] py = posY;
        final float[] pz = posZ;
        final float[] vx = velX;
        final float[] vy = velY;
        final float[] vz = velZ;
        final float[] e = energy;
        final long[] m = mortonCodes;

        final float energyDecay = 0.01f * dt;

        // Hardware-accelerated SIMD vectorization across AVX2 / AVX-512 registers
        final int vectorBound = SPECIES.loopBound(end - start);
        final int limit = start + vectorBound;

        for (int i = start; i < limit; i += SPECIES.length()) {
            FloatVector pxVec = FloatVector.fromArray(SPECIES, px, i);
            FloatVector vxVec = FloatVector.fromArray(SPECIES, vx, i);
            pxVec.add(vxVec.mul(dt)).intoArray(px, i);

            FloatVector pyVec = FloatVector.fromArray(SPECIES, py, i);
            FloatVector vyVec = FloatVector.fromArray(SPECIES, vy, i);
            pyVec.add(vyVec.mul(dt)).intoArray(py, i);

            FloatVector pzVec = FloatVector.fromArray(SPECIES, pz, i);
            FloatVector vzVec = FloatVector.fromArray(SPECIES, vz, i);
            pzVec.add(vzVec.mul(dt)).intoArray(pz, i);

            FloatVector eVec = FloatVector.fromArray(SPECIES, e, i);
            eVec.sub(energyDecay).max(0.0f).intoArray(e, i);
        }

        // Tail processing for remaining boundary elements
        for (int i = limit; i < end; i++) {
            px[i] += vx[i] * dt;
            py[i] += vy[i] * dt;
            pz[i] += vz[i] * dt;
            e[i] = Math.max(0.0f, e[i] - energyDecay);
        }

        // Boundary reflection constraints, starvation parity with Rust, and Morton 3D spatial indexing
        final float[] h = health;
        final byte[] al = alive;
        final float starveDamage = 5.0f * dt;
        int deaths = 0;
        for (int i = start; i < end; i++) {
            if (al[i] == 0) continue;
            float x = px[i];
            float y = py[i];
            float z = pz[i];

            if (x < 0.0f) { px[i] = 0.0f; vx[i] = -vx[i]; x = 0.0f; }
            else if (x > boundX) { px[i] = boundX; vx[i] = -vx[i]; x = boundX; }

            if (y < 0.0f) { py[i] = 0.0f; vy[i] = -vy[i]; y = 0.0f; }
            else if (y > boundY) { py[i] = boundY; vy[i] = -vy[i]; y = boundY; }

            if (z < 0.0f) { pz[i] = 0.0f; vz[i] = -vz[i]; z = 0.0f; }
            else if (z > boundZ) { pz[i] = boundZ; vz[i] = -vz[i]; z = boundZ; }

            if (e[i] <= 0.0f) {
                h[i] = Math.max(0.0f, h[i] - starveDamage);
                if (h[i] <= 0.0f) {
                    al[i] = 0;
                    deaths++;
                }
            }
        }
        if (deaths > 0) {
            aliveCount.addAndGet(-deaths);
        }
    }

    /**
     * Performs in-place Morton 3D Z-order curve sort compaction.
     * Reorders all primitive SoA arrays so spatially proximate entities share adjacent L1/L2 cache lines.
     */
    private float[] scPx, scPy, scPz, scVx, scVy, scVz, scHealth, scEnergy, scHeading;
    private byte[] scCaste, scJob, scAlive;
    private long[] scMsb, scLsb, scMorton;
    private int[] scSlotToEntityId;

    public synchronized void sortSpatialCache() { sortSpatialCache(null, null); }
    public synchronized void sortSpatialCache(DodCognitiveStateBuffer cogBuffer) { sortSpatialCache(cogBuffer, null); }

    public synchronized void sortSpatialCache(DodCognitiveStateBuffer cogBuffer, DodEntityMetadataBuffer metaBuffer) {
        if (count <= 1) return;
        for (int i = 0; i < count; i++) {
            mortonCodes[i] = Morton3D.encode((int) Math.max(0, posX[i]), (int) Math.max(0, posY[i]), (int) Math.max(0, posZ[i]));
        }
        int[] indices = radixSortIndicesByMorton(this.mortonCodes, count);

        if (scPx == null || scPx.length < capacity) {
            scPx = new float[capacity]; scPy = new float[capacity]; scPz = new float[capacity];
            scVx = new float[capacity]; scVy = new float[capacity]; scVz = new float[capacity];
            scHealth = new float[capacity]; scEnergy = new float[capacity]; scHeading = new float[capacity];
            scCaste = new byte[capacity]; scJob = new byte[capacity]; scAlive = new byte[capacity];
            scMsb = new long[capacity]; scLsb = new long[capacity]; scMorton = new long[capacity];
            scSlotToEntityId = new int[capacity];
        }

        for (int dst = 0; dst < count; dst++) {
            int src = indices[dst];
            scPx[dst] = posX[src]; scPy[dst] = posY[src]; scPz[dst] = posZ[src];
            scVx[dst] = velX[src]; scVy[dst] = velY[src]; scVz[dst] = velZ[src];
            scHealth[dst] = health[src]; scEnergy[dst] = energy[src]; scHeading[dst] = heading[src];
            scCaste[dst] = caste[src]; scJob[dst] = job[src]; scAlive[dst] = alive[src];
            scMsb[dst] = colonyMsb[src]; scLsb[dst] = colonyLsb[src]; scMorton[dst] = mortonCodes[src];
            int eid = slotToEntityId[src];
            scSlotToEntityId[dst] = eid;
            entityIdToSlot[eid] = dst;
        }

        float[] tf; byte[] tb; long[] tl; int[] ti;
        tf = posX; posX = scPx; scPx = tf; tf = posY; posY = scPy; scPy = tf; tf = posZ; posZ = scPz; scPz = tf;
        tf = velX; velX = scVx; scVx = tf; tf = velY; velY = scVy; scVy = tf; tf = velZ; velZ = scVz; scVz = tf;
        tf = health; health = scHealth; scHealth = tf; tf = energy; energy = scEnergy; scEnergy = tf; tf = heading; heading = scHeading; scHeading = tf;
        tb = caste; caste = scCaste; scCaste = tb; tb = job; job = scJob; scJob = tb; tb = alive; alive = scAlive; scAlive = tb;
        tl = colonyMsb; colonyMsb = scMsb; scMsb = tl; tl = colonyLsb; colonyLsb = scLsb; scLsb = tl; tl = mortonCodes; mortonCodes = scMorton; scMorton = tl;
        ti = slotToEntityId; slotToEntityId = scSlotToEntityId; scSlotToEntityId = ti;

        if (cogBuffer != null) cogBuffer.permuteByIndices(indices, count);
        if (metaBuffer != null) metaBuffer.permuteByIndices(indices, count);
    }

    /**
     * Deterministic O(N) LSB 8-bit Radix Sort on non-negative 64-bit Morton3D codes (zero worst-case O(N^2) risk).
     */
    private static int[] radixSortIndicesByMorton(long[] morton, int n) {
        int[] src = new int[n];
        int[] dst = new int[n];
        for (int i = 0; i < n; i++) src[i] = i;
        int[] counts = new int[256];
        for (int shift = 0; shift < 64; shift += 8) {
            Arrays.fill(counts, 0);
            boolean allZero = true;
            for (int i = 0; i < n; i++) {
                int bucket = (int) ((morton[src[i]] >>> shift) & 0xFFL);
                if (bucket != 0) allZero = false;
                counts[bucket]++;
            }
            if (allZero && shift > 0) break;
            int sum = 0;
            for (int b = 0; b < 256; b++) {
                int c = counts[b];
                counts[b] = sum;
                sum += c;
            }
            for (int i = 0; i < n; i++) {
                int idx = src[i];
                int bucket = (int) ((morton[idx] >>> shift) & 0xFFL);
                dst[counts[bucket]++] = idx;
            }
            int[] tmp = src; src = dst; dst = tmp;
        }
        return src;
    }

    /**
     * Executes spatial radius query in the compact DOD buffer.
     */
    public List<Vector3f> queryRadius(float cx, float cy, float cz, float radius) {
        List<Vector3f> results = new ArrayList<>();
        final float r2 = radius * radius;
        final int n = count;
        final float[] px = posX;
        final float[] py = posY;
        final float[] pz = posZ;

        for (int i = 0; i < n; i++) {
            if (alive[i] == 0) continue;
            float dx = px[i] - cx;
            float dy = py[i] - cy;
            float dz = pz[i] - cz;
            if ((dx * dx + dy * dy + dz * dz) <= r2) {
                results.add(new Vector3f(px[i], py[i], pz[i]));
            }
        }
        return results;
    }

    public int getEntityPositions(float[] outPositions) {
        if (outPositions == null) return 0;
        final int maxCopy = Math.min(count, outPositions.length / 3);
        for (int i = 0; i < maxCopy; i++) {
            outPositions[i * 3] = posX[i];
            outPositions[i * 3 + 1] = posY[i];
            outPositions[i * 3 + 2] = posZ[i];
        }
        return maxCopy;
    }

    public int getCount() {
        return count;
    }

    public int getAliveCount() {
        return aliveCount.get();
    }

    public int getCapacity() {
        return capacity;
    }

    public void clear() {
        this.count = 0;
        this.nextEntityId = 0;
        if (entityIdToSlot != null) Arrays.fill(entityIdToSlot, -1);
        this.aliveCount.set(0);
    }

    /**
     * Zero-allocation read-only flyweight cursor over SoA primitive arrays for UI and 3D render facades.
     */
    public EntityCursor createReadCursor() {
        return new EntityCursor(this);
    }

    public static final class EntityCursor {
        private final CompactDodEntityBuffer buf;
        private int slot = -1;

        private EntityCursor(CompactDodEntityBuffer buf) { this.buf = buf; }
        public void bind(int slot) { this.slot = slot; }
        public int getSlot() { return slot; }
        public float getX() { return buf.posX[slot]; }
        public float getY() { return buf.posY[slot]; }
        public float getZ() { return buf.posZ[slot]; }
        public float getHeading() { return buf.heading[slot]; }
        public float getHealth() { return buf.health[slot]; }
        public float getEnergy() { return buf.energy[slot]; }
        public byte getCasteOrdinal() { return buf.caste[slot]; }
        public byte getJobOrdinal() { return buf.job[slot]; }
        public boolean isAlive() { return buf.alive[slot] != 0; }
    }
}
