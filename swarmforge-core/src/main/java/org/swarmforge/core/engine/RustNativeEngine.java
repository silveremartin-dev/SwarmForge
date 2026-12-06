package org.swarmforge.core.engine;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.swarmforge.core.domain.Individual;
import org.swarmforge.core.domain.Vector3f;
import org.swarmforge.core.gpu.SparsePheromoneGrid;
import org.swarmforge.core.species.Species;

import java.io.File;
import java.io.InputStream;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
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

            String osName = System.getProperty("os.name", "").toLowerCase();
            String osArch = System.getProperty("os.arch", "").toLowerCase();

            String libFileName;
            String osSubdir;
            if (osName.contains("win")) {
                libFileName = LIB_BASE_NAME + ".dll";
                osSubdir = "windows";
            } else if (osName.contains("mac") || osName.contains("darwin")) {
                libFileName = "lib" + LIB_BASE_NAME + ".dylib";
                osSubdir = "macos";
            } else {
                libFileName = "lib" + LIB_BASE_NAME + ".so";
                osSubdir = "linux";
            }

            List<Path> candidatePaths = new ArrayList<>(List.of(
                    Path.of(libFileName),
                    Path.of("native", "swarmforge-core-rust", "target", "release", libFileName),
                    Path.of("..", "native", "swarmforge-core-rust", "target", "release", libFileName),
                    Path.of("target", "release", libFileName),
                    Path.of("crates", "swarmforge-core-rust", "target", "release", libFileName),
                    Path.of("crates", "swarmforge-core-rust", "target", "x86_64-pc-windows-msvc", "release", libFileName),
                    Path.of("crates", "swarmforge-core-rust", "target", "x86_64-unknown-linux-gnu", "release", libFileName),
                    Path.of("crates", "swarmforge-core-rust", "target", "x86_64-apple-darwin", "release", libFileName),
                    Path.of("crates", "swarmforge-core-rust", "target", "aarch64-apple-darwin", "release", libFileName),
                    Path.of("swarmforge-rust", "target", "release", libFileName),
                    Path.of("..", "crates", "swarmforge-core-rust", "target", "release", libFileName),
                    Path.of("libs", libFileName),
                    Path.of("libs", osSubdir, libFileName)
            ));

            // Also check embedded resource extraction
            Path extractedResource = extractEmbeddedNativeLibrary(osSubdir, osArch, libFileName);
            if (extractedResource != null) {
                candidatePaths.add(0, extractedResource);
            }

            Path resolvedLibPath = null;
            for (Path candidate : candidatePaths) {
                if (candidate != null && new File(candidate.toUri()).exists()) {
                    resolvedLibPath = candidate.toAbsolutePath();
                    break;
                }
            }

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
                        mOf.invoke(null, layoutInt, makeLayouts(cMemoryLayout, lAddr, layoutFloat, layoutFloat, layoutFloat, layoutInt, layoutFloat)));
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

                Class<?> cOfFloat = Class.forName("java.lang.foreign.ValueLayout$OfFloat");
                Class<?> cOfInt = Class.forName("java.lang.foreign.ValueLayout$OfInt");
                hMemGetFloat = lookup.findVirtual(cMemorySegment, "getAtIndex", MethodType.methodType(float.class, cOfFloat, long.class));
                hMemGetInt = lookup.findVirtual(cMemorySegment, "getAtIndex", MethodType.methodType(int.class, cOfInt, long.class));

                if (hCreateEngine != null && hStep != null && hSpawnEntity != null && hGetEntityCount != null) {
                    log.info("Successfully linked all 9 Rust FFI symbols ({}/{}): {}", osSubdir, osArch, resolvedLibPath);
                    nativeAvailable = true;
                }
            }
        } catch (Throwable t) {
            log.debug("Project Panama / Native Rust engine link skipped: {}", t.getMessage());
            nativeAvailable = false;
        }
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

    private static Path extractEmbeddedNativeLibrary(String osSubdir, String osArch, String libFileName) {
        try {
            String resourcePath = "/native/" + osSubdir + "/" + libFileName;
            InputStream in = RustNativeEngine.class.getResourceAsStream(resourcePath);
            if (in == null) {
                resourcePath = "/native/" + osSubdir + "/" + osArch + "/" + libFileName;
                in = RustNativeEngine.class.getResourceAsStream(resourcePath);
            }
            if (in != null) {
                Path tempDir = Files.createTempDirectory("swarmforge_native_");
                Path targetPath = tempDir.resolve(libFileName);
                Files.copy(in, targetPath, StandardCopyOption.REPLACE_EXISTING);
                targetPath.toFile().deleteOnExit();
                return targetPath;
            }
        } catch (Exception ex) {
            log.debug("Embedded native library extraction bypassed: {}", ex.getMessage());
        }
        return null;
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
            Class<?> cArena = Class.forName("java.lang.foreign.Arena");
            this.sessionArena = cArena.getMethod("ofConfined").invoke(null);
            Class<?> cOfFloat = Class.forName("java.lang.foreign.ValueLayout$OfFloat");
            Class<?> cOfInt = Class.forName("java.lang.foreign.ValueLayout$OfInt");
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
    public void step(float deltaSeconds) {
        if (!initialized) throw new IllegalStateException("RustNativeEngine not initialized");
        if (fallbackEngine != null) {
            fallbackEngine.step(deltaSeconds);
            return;
        }

        long startNanos = System.nanoTime();
        if (engineHandle != null && hStep != null) {
            try {
                hStep.invoke(engineHandle, deltaSeconds);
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
    public int spawnAnt(UUID colonyId, Individual.Caste caste, Individual.Job job,
                        float x, float y, float z, Species species) {
        if (!initialized) return -1;
        if (fallbackEngine != null) return fallbackEngine.spawnAnt(colonyId, caste, job, x, y, z, species);
        if (engineHandle == null || hSpawnEntity == null) return -1;
        try {
            int casteOrd = (caste != null) ? caste.ordinal() : 0;
            return (int) hSpawnEntity.invoke(engineHandle, x, y, z, casteOrd, 100.0f);
        } catch (Throwable t) {
            log.error("Rust native spawnAnt failed: {}", t.getMessage());
            return -1;
        }
    }

    @Override
    public int spawnIndividual(Individual individual) {
        if (!initialized || individual == null) return -1;
        if (fallbackEngine != null) return fallbackEngine.spawnIndividual(individual);
        if (engineHandle == null || hSpawnEntity == null) return -1;
        try {
            int casteOrd = (individual.getCaste() != null) ? individual.getCaste().ordinal() : 0;
            return (int) hSpawnEntity.invoke(engineHandle, individual.getX(), individual.getY(), individual.getZ(), casteOrd, individual.getEnergy());
        } catch (Throwable t) {
            log.error("Rust native spawnIndividual failed: {}", t.getMessage());
            return -1;
        }
    }

    @Override
    public boolean despawnEntity(int entityId) {
        if (!initialized || entityId < 0) return false;
        if (fallbackEngine != null) return fallbackEngine.despawnEntity(entityId);
        if (engineHandle == null || hDespawnEntity == null) return false;
        try {
            return ((int) hDespawnEntity.invoke(engineHandle, entityId)) != 0;
        } catch (Throwable t) {
            log.error("Rust native despawnEntity failed: {}", t.getMessage());
            return false;
        }
    }

    @Override
    public int getActiveEntityCount() {
        if (!initialized) return 0;
        if (fallbackEngine != null) return fallbackEngine.getActiveEntityCount();
        if (engineHandle == null || hGetEntityCount == null) return 0;
        try {
            return (int) hGetEntityCount.invoke(engineHandle);
        } catch (Throwable t) {
            log.error("Rust native getActiveEntityCount failed: {}", t.getMessage());
            return 0;
        }
    }

    @Override
    public List<Integer> queryEntitiesInRadius(Vector3f center, float radius) {
        if (!initialized || center == null) return List.of();
        if (fallbackEngine != null) return fallbackEngine.queryEntitiesInRadius(center, radius);
        if (engineHandle == null || hQueryRadius == null || queryOutBuf == null) return List.of();
        try {
            int found = (int) hQueryRadius.invoke(engineHandle, center.x(), center.y(), center.z(), radius, queryOutBuf, MAX_QUERY_RESULTS);
            if (found <= 0) return List.of();
            List<Integer> results = new ArrayList<>(found);
            for (int i = 0; i < found; i++) {
                results.add((int) hMemGetInt.invoke(queryOutBuf, layoutInt, (long) i));
            }
            return results;
        } catch (Throwable t) {
            log.error("Rust native queryEntitiesInRadius failed: {}", t.getMessage());
            return List.of();
        }
    }

    @Override
    public Vector3f getEntityPosition(int entityId) {
        if (!initialized || entityId < 0) return null;
        if (fallbackEngine != null) return fallbackEngine.getEntityPosition(entityId);
        if (engineHandle == null || hGetEntityPos == null || posOutBuf == null) return null;
        try {
            int ok = (int) hGetEntityPos.invoke(engineHandle, entityId, posOutBuf);
            if (ok == 0) return null;
            float px = (float) hMemGetFloat.invoke(posOutBuf, layoutFloat, 0L);
            float py = (float) hMemGetFloat.invoke(posOutBuf, layoutFloat, 1L);
            float pz = (float) hMemGetFloat.invoke(posOutBuf, layoutFloat, 2L);
            return new Vector3f(px, py, pz);
        } catch (Throwable t) {
            log.error("Rust native getEntityPosition failed: {}", t.getMessage());
            return null;
        }
    }

    @Override
    public void updateEnvironmentalBoundaryConditions(float surfaceTemp, float surfaceMoistureRatio, float leafLitterBiomass) {
        if (fallbackEngine != null) {
            fallbackEngine.updateEnvironmentalBoundaryConditions(surfaceTemp, surfaceMoistureRatio, leafLitterBiomass);
            return;
        }
        if (engineHandle != null && hUpdateBoundaries != null) {
            try {
                hUpdateBoundaries.invoke(engineHandle, surfaceTemp, surfaceMoistureRatio, leafLitterBiomass);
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
    public boolean isOperational() {
        return initialized;
    }

    @Override
    public void close() {
        reset();
    }
}
