package org.swarmforge.core.engine;
import org.swarmforge.core.domain.Caste;
import org.swarmforge.core.domain.Job;
import org.swarmforge.core.domain.LifeStage;
import org.swarmforge.core.domain.CarriedItem;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.swarmforge.core.domain.Vector3f;
import org.swarmforge.core.gpu.SparsePheromoneGrid;
import org.swarmforge.core.species.Species;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Pure Java 21 Data-Oriented Design (DOD) Structure-of-Arrays (SoA) implementation of {@link SimulationEngine}.
 *
 * <p>Backed by {@link CompactDodEntityBuffer}, this engine provides SIMD-vectorized entity stepping,
 * Morton 3D Z-order spatial cache compaction with O(1) stable entity ID indirection,
 * zero GC allocations during steady-state ticks, and 1:1 deterministic parity with {@link RustNativeEngine}.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant (Google DeepMind)
 */
public class JavaEcsEngine implements SimulationEngine {

    private static final Logger log = LoggerFactory.getLogger(JavaEcsEngine.class);
    private static final double EMA_ALPHA = 0.05;
    private static final int MORTON_SORT_INTERVAL_TICKS = 50;

    private SparsePheromoneGrid pheromoneGrid;
    private int widthMeters;
    private int depthMeters;
    private int heightMeters;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private boolean initialized = false;

    private long globalTickCount = 0L;
    private double accumulatedSimTimeSec = 0.0;
    private double lastTickDurationMs = 0.0;
    private double rollingAvgTickDurationMs = 0.0;

    private float surfaceTemperatureC = 20.0f;
    private float surfaceMoistureRatio = 0.5f;
    private float leafLitterBiomass = 100.0f;

    private final CompactDodEntityBuffer dodBuffer = new CompactDodEntityBuffer();
    private final DodCognitiveStateBuffer cognitiveBuffer = new DodCognitiveStateBuffer();
    private int parallelThreads = Runtime.getRuntime().availableProcessors();

    public JavaEcsEngine() {
        // Default constructor
    }

    public boolean isDodCompactionEnabled() {
        return true;
    }

    public CompactDodEntityBuffer getDodBuffer() {
        return dodBuffer;
    }

    public void setParallelThreads(int threads) {
        this.parallelThreads = Math.max(1, threads);
    }

    public int getParallelThreads() {
        return parallelThreads;
    }

    @Override
    public synchronized void initialize(int worldWidthMeters, int worldDepthMeters, int worldHeightMeters, SparsePheromoneGrid pheromoneGrid) {
        this.widthMeters = worldWidthMeters;
        this.depthMeters = worldDepthMeters;
        this.heightMeters = worldHeightMeters;
        this.pheromoneGrid = pheromoneGrid;

        this.dodBuffer.clear();
        this.initialized = true;
        log.info("JavaEcsEngine initialized: domain={}x{}x{}m, DOD SoA Compaction active.",
                worldWidthMeters, worldDepthMeters, worldHeightMeters);
    }

    @Override
    public void start() {
        if (!initialized) {
            throw new IllegalStateException("Cannot start uninitialized JavaEcsEngine");
        }
        running.set(true);
        log.info("JavaEcsEngine started.");
    }

    @Override
    public void pause() {
        running.set(false);
        log.info("JavaEcsEngine paused.");
    }

    @Override
    public void stop() {
        running.set(false);
        log.info("JavaEcsEngine stopped at tick {}", globalTickCount);
    }

    @Override
    public synchronized void reset() {
        stop();
        dodBuffer.clear();
        globalTickCount = 0L;
        accumulatedSimTimeSec = 0.0;
        lastTickDurationMs = 0.0;
        rollingAvgTickDurationMs = 0.0;
        log.info("JavaEcsEngine state reset.");
    }

    @Override
    public void step(float deltaSeconds) {
        if (!initialized) {
            throw new IllegalStateException("JavaEcsEngine is not initialized");
        }

        long startNanos = System.nanoTime();

        if (dodBuffer.getCount() > 0) {
            // Periodic Morton 3D Z-order spatial cache line compaction (every 50 ticks, lockstep with cognitiveBuffer)
            if (globalTickCount > 0 && globalTickCount % MORTON_SORT_INTERVAL_TICKS == 0) {
                dodBuffer.sortSpatialCache(cognitiveBuffer);
            }

            // High-throughput cache-aligned SIMD vectorized physical step
            if (parallelThreads > 1) {
                dodBuffer.stepParallel(deltaSeconds, (float) widthMeters, (float) depthMeters, (float) heightMeters, parallelThreads);
            } else {
                dodBuffer.step(deltaSeconds, (float) widthMeters, (float) depthMeters, (float) heightMeters);
            }
        }

        recordTickMetrics(startNanos, deltaSeconds);
    }

    private void recordTickMetrics(long startNanos, float deltaSeconds) {
        double durationMs = (System.nanoTime() - startNanos) / 1_000_000.0;
        this.lastTickDurationMs = durationMs;
        this.rollingAvgTickDurationMs = (this.rollingAvgTickDurationMs == 0.0)
                ? durationMs
                : (EMA_ALPHA * durationMs) + ((1.0 - EMA_ALPHA) * this.rollingAvgTickDurationMs);
        this.globalTickCount++;
        this.accumulatedSimTimeSec += deltaSeconds;
    }

    @Override
    public int spawnAnt(UUID colonyId, Caste caste, Job job,
                        float x, float y, float z, Species species) {
        if (!initialized) return -1;
        int id = dodBuffer.spawn(colonyId, caste, job, x, y, z);
        int slot = dodBuffer.resolveSlot(id);
        if (slot >= 0) {
            cognitiveBuffer.initSlot(slot, 0.0f, LifeStage.ADULT, 0.0f, 0.0f, x, y, z);
        }
        return id;
    }

    @Override
    public int spawnAnt(UUID colonyId, Caste caste, Job job,
                        float x, float y, float z,
                        float initialEnergy, float initialHealth, Species species) {
        int id = spawnAnt(colonyId, caste, job, x, y, z, species);
        int slot = dodBuffer.resolveSlot(id);
        if (slot >= 0) {
            dodBuffer.energy[slot] = initialEnergy;
            dodBuffer.health[slot] = initialHealth;
        }
        return id;
    }

    @Override
    public boolean despawnEntity(int entityId) {
        if (!initialized || entityId < 0) return false;
        int slot = dodBuffer.resolveSlot(entityId);
        if (slot < 0) return false;
        return dodBuffer.removeSlotSwapWithLast(slot, cognitiveBuffer) >= 0;
    }

    @Override
    public int getActiveEntityCount() {
        return initialized ? dodBuffer.getAliveCount() : 0;
    }

    @Override
    public List<Integer> queryEntitiesInRadius(Vector3f center, float radius) {
        if (!initialized || center == null) return List.of();
        List<Integer> list = new ArrayList<>();
        float r2 = radius * radius;
        int n = dodBuffer.getCount();
        float[] px = dodBuffer.posX;
        float[] py = dodBuffer.posY;
        float[] pz = dodBuffer.posZ;
        byte[] al = dodBuffer.alive;
        int[] ids = dodBuffer.slotToEntityId;
        for (int i = 0; i < n; i++) {
            if (al[i] == 0) continue;
            float dx = px[i] - center.x();
            float dy = py[i] - center.y();
            float dz = pz[i] - center.z();
            if ((dx * dx + dy * dy + dz * dz) <= r2) {
                list.add(ids[i]);
            }
        }
        return list;
    }

    @Override
    public Vector3f getEntityPosition(int entityId) {
        if (!initialized || entityId < 0) return null;
        int slot = dodBuffer.resolveSlot(entityId);
        if (slot >= 0 && dodBuffer.alive[slot] != 0) {
            return new Vector3f(dodBuffer.posX[slot], dodBuffer.posY[slot], dodBuffer.posZ[slot]);
        }
        return null;
    }

    @Override
    public void updateEnvironmentalBoundaryConditions(float surfaceTemp, float surfaceMoistureRatio, float leafLitterBiomass) {
        this.surfaceTemperatureC = surfaceTemp;
        this.surfaceMoistureRatio = surfaceMoistureRatio;
        this.leafLitterBiomass = leafLitterBiomass;
    }

    @Override
    public void initEntityCognitive(int entityId, float ageSec, LifeStage stage, float hunger, float thirst) {
        if (!initialized || entityId < 0) return;
        int slot = dodBuffer.resolveSlot(entityId);
        if (slot >= 0) {
            cognitiveBuffer.initSlot(slot, ageSec, stage, hunger, thirst,
                    dodBuffer.posX[slot], dodBuffer.posY[slot], dodBuffer.posZ[slot]);
        }
    }

    @Override
    public void stepCognitive(float deltaSeconds, float q10Factor) {
        if (!initialized) return;
        cognitiveBuffer.stepCognitiveSoA(dodBuffer, deltaSeconds, q10Factor);
    }

    @Override
    public int getEntityCognitiveState(int entityId) {
        if (!initialized || entityId < 0) return -1;
        int slot = dodBuffer.resolveSlot(entityId);
        if (slot >= 0 && dodBuffer.alive[slot] != 0 && slot < cognitiveBuffer.getCapacity()) {
            return cognitiveBuffer.cognitiveState[slot];
        }
        return -1;
    }

    @Override
    public void setEntityCarriedItem(int entityId, CarriedItem item) {
        if (!initialized || entityId < 0) return;
        int slot = dodBuffer.resolveSlot(entityId);
        if (slot >= 0 && slot < cognitiveBuffer.getCapacity()) {
            cognitiveBuffer.carriedItem[slot] = item != null ? (byte) item.ordinal() : 0;
        }
    }

    public float getSurfaceTemperatureC() {
        return surfaceTemperatureC;
    }

    public float getSurfaceMoistureRatio() {
        return surfaceMoistureRatio;
    }

    public float getLeafLitterBiomass() {
        return leafLitterBiomass;
    }

    public SparsePheromoneGrid getPheromoneGrid() {
        return pheromoneGrid;
    }

    @Override
    public SimulationEngineType getEngineType() {
        return SimulationEngineType.JAVA_ECS;
    }

    @Override
    public EngineTelemetry getTelemetry() {
        double ups = rollingAvgTickDurationMs > 0.0 ? (1000.0 / rollingAvgTickDurationMs) : 0.0;
        int active = getActiveEntityCount();
        long memBytes = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();

        return new EngineTelemetry(
                SimulationEngineType.JAVA_ECS,
                globalTickCount,
                accumulatedSimTimeSec,
                active,
                lastTickDurationMs,
                rollingAvgTickDurationMs,
                ups,
                memBytes,
                running.get()
        );
    }

    @Override
    public boolean isOperational() {
        return initialized;
    }
}
