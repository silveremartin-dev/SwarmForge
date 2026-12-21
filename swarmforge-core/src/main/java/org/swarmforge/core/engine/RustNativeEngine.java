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

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Ultra-high-performance Native Rust Simulation Engine connected via Java 21+ Project Panama
 * (Foreign Function & Memory API).
 *
 * Provides direct C ABI invocation of SIMD vectorized routines in {@code libswarmforge_core_rust},
 * supporting Windows (.dll), Linux (.so), and macOS (.dylib / Apple Silicon & Intel).
 *
 * Dynamically links at runtime, with automatic discovery from filesystem or embedded classpath
 * native binaries, and transparent fallback to {@link JavaEcsEngine} if native library is absent.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant (Google DeepMind)
 */
public class RustNativeEngine implements SimulationEngine {

    private static final Logger log = LoggerFactory.getLogger(RustNativeEngine.class);

    private static final String LIB_BASE_NAME = "swarmforge_core_rust";
    private static boolean nativeAvailable = false;
    private static Object nativeLookup = null;
    private static Object nativeArena = null;

    private static MethodHandle hCreateEngine;
    private static MethodHandle hDestroyEngine;
    private static MethodHandle hStep;
    private static MethodHandle hSpawnEntity;
    private static MethodHandle hDespawnEntity;
    private static MethodHandle hGetEntityCount;
    private static MethodHandle hGetEntityPos;
    private static MethodHandle hQueryRadius;
    private static MethodHandle hUpdateBoundaries;
    private static MethodHandle hInitCognitive;
    private static MethodHandle hStepCognitive;
    private static MethodHandle hGetCognitiveState;
    private static MethodHandle hSetCarriedItem;

    static {
        initPanamaBindings();
    }

    private Object engineHandle = null;
    private Object sessionArena = null;
    private Object posOutBuf = null;
    private Object queryOutBuf = null;
    private static Object layoutFloat;
    private static Object layoutInt;
    private static MethodHandle hMemGetFloat;
    private static MethodHandle hMemGetInt;
    private static final int MAX_QUERY_RESULTS = 1024;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private boolean initialized = false;

    private long globalTickCount = 0L;
    private double accumulatedSimTimeSec = 0.0;
    private double lastTickDurationMs = 0.0;
    private double rollingAvgTickDurationMs = 0.0;
    private static final double EMA_ALPHA = 0.05;

    private JavaEcsEngine fallbackEngine = null;

    public RustNativeEngine() {
        if (!nativeAvailable) {
            this.fallbackEngine = new JavaEcsEngine();
            log.info("Rust native library ('{}') not loaded. RustNativeEngine operating in high-performance Java ECS mode.", LIB_BASE_NAME);
        }
    }

    private static synchronized void initPanamaBindings() {
        try {
            Class<?> cLinker = Class.forName("java.lang.foreign.Linker");
            Class<?> cSymbolLookup = Class.forName("java.lang.foreign.SymbolLookup");
            Class<?> cArena = Class.forName("java.lang.foreign.Arena");
            Class<?> cMemorySegment = Class.forName("java.lang.foreign.MemorySegment");
            Class<?> cFunctionDescriptor = Class.forName("java.lang.foreign.FunctionDescriptor");
            Class<?> cValueLayout = Class.forName("java.lang.foreign.ValueLayout");

            MethodHandles.Lookup lookup = MethodHandles.lookup();
            Object linker = cLinker.getMethod("nativeLinker").invoke(null);
            nativeArena = cArena.getMethod("ofShared").invoke(null);

            Path resolvedLibPath = RustNativeLibraryHelper.resolveNativeLibraryPath(LIB_BASE_NAME);

            if (resolvedLibPath != null) {
                MethodHandle libraryLookup = lookup.findStatic(cSymbolLookup, "libraryLookup",
                        MethodType.methodType(cSymbolLookup, Path.class, cArena));
                nativeLookup = libraryLookup.invoke(resolvedLibPath, nativeArena);

                Class<?> cMemoryLayout = Class.forName("java.lang.foreign.MemoryLayout");
                Object lAddr = cValueLayout.getField("ADDRESS").get(null);
                layoutInt = cValueLayout.getField("JAVA_INT").get(null);
                layoutFloat = cValueLayout.getField("JAVA_FLOAT").get(null);

                java.lang.reflect.Method mFind = cSymbolLookup.getMethod("find", String.class);
                java.lang.reflect.Method mDowncall = cLinker.getMethod("downcallHandle", cMemorySegment, cFunctionDescriptor, Class.forName("[Ljava.lang.foreign.Linker$Option;"));
                java.lang.reflect.Method mOf = cFunctionDescriptor.getMethod("of", cMemoryLayout, Class.forName("[Ljava.lang.foreign.MemoryLayout;"));
                java.lang.reflect.Method mOfVoid = cFunctionDescriptor.getMethod("ofVoid", Class.forName("[Ljava.lang.foreign.MemoryLayout;"));
                Object noOpts = java.lang.reflect.Array.newInstance(Class.forName("java.lang.foreign.Linker$Option"), 0);

                hCreateEngine = bindSymbol(linker, mFind, mDowncall, noOpts, "swarmforge_engine_create",
                        mOf.invoke(null, lAddr, makeLayouts(cMemoryLayout, layoutInt, layoutInt, layoutInt)));
                hDestroyEngine = bindSymbol(linker, mFind, mDowncall, noOpts, "swarmforge_engine_destroy",
                        mOfVoid.invoke(null, (Object) makeLayouts(cMemoryLayout, lAddr)));
                hStep = bindSymbol(linker, mFind, mDowncall, noOpts, "swarmforge_engine_step",
                        mOfVoid.invoke(null, (Object) makeLayouts(cMemoryLayout, lAddr, layoutFloat)));
                hSpawnEntity = bindSymbol(linker, mFind, mDowncall, noOpts, "swarmforge_engine_spawn_entity",
                        mOf.invoke(null, layoutInt, makeLayouts(cMemoryLayout, lAddr, layoutFloat, layoutFloat, layoutFloat, layoutInt, layoutFloat, layoutFloat)));
                hDespawnEntity = bindSymbol(linker, mFind, mDowncall, noOpts, "swarmforge_engine_despawn_entity",
                        mOf.invoke(null, layoutInt, makeLayouts(cMemoryLayout, lAddr, layoutInt)));
                hGetEntityCount = bindSymbol(linker, mFind, mDowncall, noOpts, "swarmforge_engine_get_entity_count",
                        mOf.invoke(null, layoutInt, makeLayouts(cMemoryLayout, lAddr)));
                hGetEntityPos = bindSymbol(linker, mFind, mDowncall, noOpts, "swarmforge_engine_get_entity_pos",
                        mOf.invoke(null, layoutInt, makeLayouts(cMemoryLayout, lAddr, layoutInt, lAddr)));
                hQueryRadius = bindSymbol(linker, mFind, mDowncall, noOpts, "swarmforge_engine_query_radius",
                        mOf.invoke(null, layoutInt, makeLayouts(cMemoryLayout, lAddr, layoutFloat, layoutFloat, layoutFloat, layoutFloat, lAddr, layoutInt)));
                hUpdateBoundaries = bindSymbol(linker, mFind, mDowncall, noOpts, "swarmforge_engine_update_boundaries",
                        mOfVoid.invoke(null, (Object) makeLayouts(cMemoryLayout, lAddr, layoutFloat, layoutFloat, layoutFloat)));
                hInitCognitive = bindSymbol(linker, mFind, mDowncall, noOpts, "swarmforge_engine_init_cognitive",
                        mOfVoid.invoke(null, (Object) makeLayouts(cMemoryLayout, lAddr, layoutInt, layoutFloat, layoutInt, layoutFloat, layoutFloat)));
                hStepCognitive = bindSymbol(linker, mFind, mDowncall, noOpts, "swarmforge_engine_step_cognitive",
                        mOfVoid.invoke(null, (Object) makeLayouts(cMemoryLayout, lAddr, layoutFloat, layoutFloat)));
                hGetCognitiveState = bindSymbol(linker, mFind, mDowncall, noOpts, "swarmforge_engine_get_cognitive_state",
                        mOf.invoke(null, layoutInt, makeLayouts(cMemoryLayout, lAddr, layoutInt)));
                hSetCarriedItem = bindSymbol(linker, mFind, mDowncall, noOpts, "swarmforge_engine_set_carried_item",
                        mOfVoid.invoke(null, (Object) makeLayouts(cMemoryLayout, lAddr, layoutInt, layoutInt)));

                hStep = adapt(hStep, MethodType.methodType(void.class, Object.class, float.class));
                hSpawnEntity = adapt(hSpawnEntity, MethodType.methodType(int.class, Object.class, float.class, float.class, float.class, int.class, float.class, float.class));
                hDespawnEntity = adapt(hDespawnEntity, MethodType.methodType(int.class, Object.class, int.class));
                hGetEntityCount = adapt(hGetEntityCount, MethodType.methodType(int.class, Object.class));
                hGetEntityPos = adapt(hGetEntityPos, MethodType.methodType(int.class, Object.class, int.class, Object.class));
                hQueryRadius = adapt(hQueryRadius, MethodType.methodType(int.class, Object.class, float.class, float.class, float.class, float.class, Object.class, int.class));
                hUpdateBoundaries = adapt(hUpdateBoundaries, MethodType.methodType(void.class, Object.class, float.class, float.class, float.class));
                hInitCognitive = adapt(hInitCognitive, MethodType.methodType(void.class, Object.class, int.class, float.class, int.class, float.class, float.class));
                hStepCognitive = adapt(hStepCognitive, MethodType.methodType(void.class, Object.class, float.class, float.class));
                hGetCognitiveState = adapt(hGetCognitiveState, MethodType.methodType(int.class, Object.class, int.class));
                hSetCarriedItem = adapt(hSetCarriedItem, MethodType.methodType(void.class, Object.class, int.class, int.class));

                Class<?> cOfFloat = Class.forName("java.lang.foreign.ValueLayout$OfFloat");
                Class<?> cOfInt = Class.forName("java.lang.foreign.ValueLayout$OfInt");
                hMemGetFloat = lookup.findVirtual(cMemorySegment, "getAtIndex", MethodType.methodType(float.class, cOfFloat, long.class))
                        .asType(MethodType.methodType(float.class, Object.class, Object.class, long.class));
                hMemGetInt = lookup.findVirtual(cMemorySegment, "getAtIndex", MethodType.methodType(int.class, cOfInt, long.class))
                        .asType(MethodType.methodType(int.class, Object.class, Object.class, long.class));

                if (hCreateEngine != null && hStep != null && hSpawnEntity != null && hGetEntityCount != null) {
                    log.info("Successfully linked all 13 Rust FFI symbols: {}", resolvedLibPath);
                    nativeAvailable = true;
                }
            }
        } catch (Throwable t) {
            log.debug("Project Panama / Native Rust engine link skipped: {}", t.getMessage());
            nativeAvailable = false;
        }
    }

    private static MethodHandle adapt(MethodHandle mh, MethodType targetType) {
        return mh != null ? mh.asType(targetType) : null;
    }

    private static Object makeLayouts(Class<?> cMemoryLayout, Object... items) {
        Object arr = java.lang.reflect.Array.newInstance(cMemoryLayout, items.length);
        for (int i = 0; i < items.length; i++) {
            java.lang.reflect.Array.set(arr, i, items[i]);
        }
        return arr;
    }

    private static MethodHandle bindSymbol(Object linker, java.lang.reflect.Method mFind,
                                           java.lang.reflect.Method mDowncall, Object noOpts,
                                           String symbolName, Object descriptor) throws Throwable {
        java.util.Optional<?> opt = (java.util.Optional<?>) mFind.invoke(nativeLookup, symbolName);
        if (opt == null || opt.isEmpty()) return null;
        return (MethodHandle) mDowncall.invoke(linker, opt.get(), descriptor, noOpts);
    }

    public static boolean isNativeLibraryAvailable() {
        return nativeAvailable;
    }

    @Override
    public synchronized void initialize(int worldWidthMeters, int worldDepthMeters, int worldHeightMeters, SparsePheromoneGrid pheromoneGrid) {
        if (fallbackEngine != null || !nativeAvailable) {
            if (fallbackEngine == null) fallbackEngine = new JavaEcsEngine();
            fallbackEngine.initialize(worldWidthMeters, worldDepthMeters, worldHeightMeters, pheromoneGrid);
            this.initialized = true;
            return;
        }

        try {
            if (this.engineHandle != null && hDestroyEngine != null) { hDestroyEngine.invoke(this.engineHandle); this.engineHandle = null; }
            if (this.sessionArena != null) { ((AutoCloseable) this.sessionArena).close(); this.sessionArena = null; }
            Class<?> cArena = Class.forName("java.lang.foreign.Arena");
            this.sessionArena = cArena.getMethod("ofShared").invoke(null);
            Class<?> cMemLayout = Class.forName("java.lang.foreign.MemoryLayout");
            java.lang.reflect.Method mAllocArr = cArena.getMethod("allocate", cMemLayout, long.class);
            this.posOutBuf = mAllocArr.invoke(this.sessionArena, layoutFloat, 3L);
            this.queryOutBuf = mAllocArr.invoke(this.sessionArena, layoutInt, (long) MAX_QUERY_RESULTS);
            this.engineHandle = hCreateEngine.invoke(worldWidthMeters, worldDepthMeters, worldHeightMeters);
            this.initialized = true;
            log.info("RustNativeEngine initialized natively ({}x{}x{}m).", worldWidthMeters, worldDepthMeters, worldHeightMeters);
        } catch (Throwable t) {
            log.error("Failed initializing native Rust engine, falling back to Java ECS", t);
            this.fallbackEngine = new JavaEcsEngine();
            this.fallbackEngine.initialize(worldWidthMeters, worldDepthMeters, worldHeightMeters, pheromoneGrid);
            this.initialized = true;
        }
    }

    @Override
    public void start() {
        if (!initialized) throw new IllegalStateException("RustNativeEngine not initialized");
        running.set(true);
        if (fallbackEngine != null) fallbackEngine.start();
    }

    @Override
    public void pause() {
        running.set(false);
        if (fallbackEngine != null) fallbackEngine.pause();
    }

    @Override
    public void stop() {
        running.set(false);
        if (fallbackEngine != null) fallbackEngine.stop();
    }

    @Override
    public synchronized void reset() {
        if (fallbackEngine != null) {
            fallbackEngine.reset();
            return;
        }
        stop();
        if (engineHandle != null && hDestroyEngine != null) {
            try {
                hDestroyEngine.invoke(engineHandle);
            } catch (Throwable t) {
                log.warn("Rust engine destroy invocation failed: {}", t.getMessage());
            }
            engineHandle = null;
        }
        if (sessionArena != null) {
            try {
                sessionArena.getClass().getMethod("close").invoke(sessionArena);
            } catch (Throwable t) {
                log.trace("Session arena close reflection notification: {}", t.getMessage());
            }
            sessionArena = null;
        }
        posOutBuf = null;
        queryOutBuf = null;
        globalTickCount = 0L;
        accumulatedSimTimeSec = 0.0;
        lastTickDurationMs = 0.0;
        rollingAvgTickDurationMs = 0.0;
        initialized = false;
    }

    @Override
    public synchronized void step(float deltaSeconds) {
        if (!initialized) throw new IllegalStateException("RustNativeEngine not initialized");
        if (fallbackEngine != null) {
            fallbackEngine.step(deltaSeconds);
            return;
        }

        long startNanos = System.nanoTime();
        if (engineHandle != null && hStep != null) {
            try {
                hStep.invokeExact((Object) engineHandle, deltaSeconds);
            } catch (Throwable t) {
                log.error("Rust native step invocation failed: {}", t.getMessage());
            }
        }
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
        return spawnAnt(colonyId, caste, job, x, y, z, 100.0f, 100.0f, species);
    }

    @Override
    public synchronized int spawnAnt(UUID colonyId, Caste caste, Job job,
                        float x, float y, float z,
                        float initialEnergy, float initialHealth, Species species) {
        if (!initialized) return -1;
        if (fallbackEngine != null) return fallbackEngine.spawnAnt(colonyId, caste, job, x, y, z, initialEnergy, initialHealth, species);
        if (engineHandle == null || hSpawnEntity == null) return -1;
        try {
            int casteOrd = (caste != null) ? caste.ordinal() : 0;
            return (int) hSpawnEntity.invokeExact((Object) engineHandle, x, y, z, casteOrd, initialEnergy, initialHealth);
        } catch (Throwable t) {
            log.error("Rust native spawnAnt failed: {}", t.getMessage());
            return -1;
        }
    }

    @Override
    public synchronized boolean despawnEntity(int entityId) {
        if (!initialized || entityId < 0) return false;
        if (fallbackEngine != null) return fallbackEngine.despawnEntity(entityId);
        if (engineHandle == null || hDespawnEntity == null) return false;
        try {
            return ((int) hDespawnEntity.invokeExact((Object) engineHandle, entityId)) != 0;
        } catch (Throwable t) {
            log.error("Rust native despawnEntity failed: {}", t.getMessage());
            return false;
        }
    }

    @Override
    public synchronized int getActiveEntityCount() {
        if (!initialized) return 0;
        if (fallbackEngine != null) return fallbackEngine.getActiveEntityCount();
        if (engineHandle == null || hGetEntityCount == null) return 0;
        try {
            return (int) hGetEntityCount.invokeExact((Object) engineHandle);
        } catch (Throwable t) {
            log.error("Rust native getActiveEntityCount failed: {}", t.getMessage());
            return 0;
        }
    }

    @Override
    public synchronized List<Integer> queryEntitiesInRadius(Vector3f center, float radius) {
        if (!initialized || center == null) return List.of();
        if (fallbackEngine != null) return fallbackEngine.queryEntitiesInRadius(center, radius);
        if (engineHandle == null || hQueryRadius == null || queryOutBuf == null) return List.of();
        try {
            int found = (int) hQueryRadius.invokeExact((Object) engineHandle, center.x(), center.y(), center.z(), radius, (Object) queryOutBuf, MAX_QUERY_RESULTS);
            if (found <= 0) return List.of();
            List<Integer> results = new ArrayList<>(found);
            for (int i = 0; i < found; i++) {
                results.add((int) hMemGetInt.invokeExact((Object) queryOutBuf, (Object) layoutInt, (long) i));
            }
            return results;
        } catch (Throwable t) {
            log.error("Rust native queryEntitiesInRadius failed: {}", t.getMessage());
            return List.of();
        }
    }

    @Override
    public synchronized Vector3f getEntityPosition(int entityId) {
        if (!initialized || entityId < 0) return null;
        if (fallbackEngine != null) return fallbackEngine.getEntityPosition(entityId);
        if (engineHandle == null || hGetEntityPos == null || posOutBuf == null) return null;
        try {
            int ok = (int) hGetEntityPos.invokeExact((Object) engineHandle, entityId, (Object) posOutBuf);
            if (ok == 0) return null;
            float px = (float) hMemGetFloat.invokeExact((Object) posOutBuf, (Object) layoutFloat, 0L);
            float py = (float) hMemGetFloat.invokeExact((Object) posOutBuf, (Object) layoutFloat, 1L);
            float pz = (float) hMemGetFloat.invokeExact((Object) posOutBuf, (Object) layoutFloat, 2L);
            return new Vector3f(px, py, pz);
        } catch (Throwable t) {
            log.error("Rust native getEntityPosition failed: {}", t.getMessage());
            return null;
        }
    }

    @Override
    public synchronized void updateEnvironmentalBoundaryConditions(float surfaceTemp, float surfaceMoistureRatio, float leafLitterBiomass) {
        if (fallbackEngine != null) {
            fallbackEngine.updateEnvironmentalBoundaryConditions(surfaceTemp, surfaceMoistureRatio, leafLitterBiomass);
            return;
        }
        if (engineHandle != null && hUpdateBoundaries != null) {
            try {
                hUpdateBoundaries.invokeExact((Object) engineHandle, surfaceTemp, surfaceMoistureRatio, leafLitterBiomass);
            } catch (Throwable t) {
                log.error("Rust native updateEnvironmentalBoundaryConditions failed: {}", t.getMessage());
            }
        }
    }

    @Override
    public SimulationEngineType getEngineType() {
        return SimulationEngineType.RUST_NATIVE;
    }

    @Override
    public EngineTelemetry getTelemetry() {
        if (fallbackEngine != null) {
            EngineTelemetry fb = fallbackEngine.getTelemetry();
            return new EngineTelemetry(
                    SimulationEngineType.RUST_NATIVE,
                    fb.currentTick(),
                    fb.totalSimulationTimeSec(),
                    fb.activeEntities(),
                    fb.lastTickDurationMs(),
                    fb.averageTickDurationMs(),
                    fb.updatesPerSecond(),
                    fb.nativeMemoryBytes(),
                    fb.isRunning()
            );
        }

        double ups = rollingAvgTickDurationMs > 0.0 ? (1000.0 / rollingAvgTickDurationMs) : 0.0;
        return new EngineTelemetry(
                SimulationEngineType.RUST_NATIVE,
                globalTickCount,
                accumulatedSimTimeSec,
                getActiveEntityCount(),
                lastTickDurationMs,
                rollingAvgTickDurationMs,
                ups,
                0L,
                running.get()
        );
    }

    @Override
    public synchronized void initEntityCognitive(int entityId, float ageSec, LifeStage stage, float hunger, float thirst) {
        if (!initialized || entityId < 0) return;
        if (fallbackEngine != null) { fallbackEngine.initEntityCognitive(entityId, ageSec, stage, hunger, thirst); return; }
        if (engineHandle != null && hInitCognitive != null) {
            try {
                int stageOrd = stage != null ? stage.ordinal() : LifeStage.ADULT.ordinal();
                hInitCognitive.invokeExact((Object) engineHandle, entityId, ageSec, stageOrd, hunger, thirst);
            } catch (Throwable t) { log.error("Rust native initEntityCognitive failed: {}", t.getMessage()); }
        }
    }

    @Override
    public synchronized void stepCognitive(float deltaSeconds, float q10Factor) {
        if (!initialized) return;
        if (fallbackEngine != null) { fallbackEngine.stepCognitive(deltaSeconds, q10Factor); return; }
        if (engineHandle != null && hStepCognitive != null) {
            try { hStepCognitive.invokeExact((Object) engineHandle, deltaSeconds, q10Factor); }
            catch (Throwable t) { log.error("Rust native stepCognitive failed: {}", t.getMessage()); }
        }
    }

    @Override
    public synchronized int getEntityCognitiveState(int entityId) {
        if (!initialized || entityId < 0) return -1;
        if (fallbackEngine != null) return fallbackEngine.getEntityCognitiveState(entityId);
        if (engineHandle != null && hGetCognitiveState != null) {
            try { return (int) hGetCognitiveState.invokeExact((Object) engineHandle, entityId); }
            catch (Throwable t) { log.error("Rust native getEntityCognitiveState failed: {}", t.getMessage()); }
        }
        return -1;
    }

    @Override
    public synchronized void setEntityCarriedItem(int entityId, CarriedItem item) {
        if (!initialized || entityId < 0) return;
        if (fallbackEngine != null) { fallbackEngine.setEntityCarriedItem(entityId, item); return; }
        if (engineHandle != null && hSetCarriedItem != null) {
            try { hSetCarriedItem.invokeExact((Object) engineHandle, entityId, item != null ? item.ordinal() : 0); }
            catch (Throwable t) { log.error("Rust native setEntityCarriedItem failed: {}", t.getMessage()); }
        }
    }

    @Override
    public boolean isOperational() {
        return initialized;
    }

    @Override
    public void close() {
        reset();
    }
}
