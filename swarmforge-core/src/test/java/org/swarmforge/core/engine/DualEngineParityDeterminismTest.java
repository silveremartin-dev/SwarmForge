package org.swarmforge.core.engine;
import org.swarmforge.core.domain.Caste;
import org.swarmforge.core.domain.Job;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.swarmforge.core.domain.EntityRef;
import org.swarmforge.core.domain.Vector3f;
import org.swarmforge.core.gpu.SparsePheromoneGrid;
import org.swarmforge.core.species.Species;
import org.swarmforge.core.species.SpeciesRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive Deterministic & Mathematical Parity Test Suite between
 * the Java 21 DOD SoA Engine ({@link JavaEcsEngine}) and the Native Rust FFM Engine ({@link RustNativeEngine}).
 *
 * <p>Validates 1:1 convergence across:
 * <ol>
 *   <li>Native Rust DLL availability and active FFM execution (no silent fallback).</li>
 *   <li>Kinematic trajectory integration and world boundary reflection.</li>
 *   <li>Basal metabolic decay and starvation mortality timing.</li>
 *   <li>Entity despawning, active counts, and dead-entity exclusion.</li>
 *   <li>Multi-radius 3D Euclidean spatial neighborhood queries.</li>
 *   <li>Full engine lifecycle (start, pause, stop, reset, re-initialize).</li>
 *   <li>High-scale stress parity (2,000 entities) and invalid-argument edge cases.</li>
 * </ol>
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant (Google DeepMind)
 */
public class DualEngineParityDeterminismTest {

    private static final float EPSILON = 1e-4f;
    private static final UUID TEST_COLONY_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private Species defaultSpecies() {
        return SpeciesRegistry.getInstance().getSpecies("formica-rufa");
    }

    private void assertVectorParity(Vector3f expected, Vector3f actual, float eps, String label) {
        assertNotNull(expected, label + " (Java) must not be null");
        assertNotNull(actual, label + " (Rust) must not be null");
        assertEquals(expected.x(), actual.x(), eps, label + " X mismatch");
        assertEquals(expected.y(), actual.y(), eps, label + " Y mismatch");
        assertEquals(expected.z(), actual.z(), eps, label + " Z mismatch");
    }

    private void assertSortedIdParity(List<Integer> javaIds, List<Integer> rustIds, String label) {
        List<Integer> jSorted = new ArrayList<>(javaIds);
        List<Integer> rSorted = new ArrayList<>(rustIds);
        Collections.sort(jSorted);
        Collections.sort(rSorted);
        assertEquals(jSorted, rSorted, label + " returned different entity ID sets");
    }

    @Test
    @DisplayName("Dual Engine Parity: Native Rust FFM Library Loaded and Active")
    void testNativeRustLibraryIsLoadedAndActive() {
        assertTrue(RustNativeEngine.isNativeLibraryAvailable(),
                "Native Rust FFM shared library must be loaded (not running in Java fallback)");

        try (RustNativeEngine rustEngine = new RustNativeEngine()) {
            SparsePheromoneGrid grid = new SparsePheromoneGrid(50, 50, 20);
            rustEngine.initialize(50, 50, 20, grid);
            assertEquals(SimulationEngineType.RUST_NATIVE, rustEngine.getEngineType());
            assertEquals(SimulationEngineType.RUST_NATIVE, rustEngine.getTelemetry().engineType());
            assertTrue(rustEngine.isOperational());
        }
    }

    @Test
    @DisplayName("Dual Engine Parity: Deterministic Kinematics & Energy Decay")
    void testKinematicsAndMetabolismParity() {
        int width = 100;
        int depth = 100;
        int height = 50;

        SparsePheromoneGrid pheromoneGrid = new SparsePheromoneGrid(width, depth, height);
        try (SimulationEngine javaEngine = new JavaEcsEngine();
             SimulationEngine rustEngine = new RustNativeEngine()) {

            javaEngine.initialize(width, depth, height, pheromoneGrid);
            rustEngine.initialize(width, depth, height, pheromoneGrid);
            javaEngine.start();
            rustEngine.start();

            Species species = defaultSpecies();
            int count = 10;
            int[] javaIds = new int[count];
            int[] rustIds = new int[count];

            for (int i = 0; i < count; i++) {
                float initialX = 10.0f + i * 5.0f;
                float initialY = 20.0f + i * 3.0f;
                javaIds[i] = javaEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, initialX, initialY, 0.0f, species);
                rustIds[i] = rustEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, initialX, initialY, 0.0f, species);
                assertEquals(i + 1, javaEngine.getActiveEntityCount());
                assertEquals(i + 1, rustEngine.getActiveEntityCount());
            }

            final float dt = 0.1f;
            for (int step = 0; step < 50; step++) {
                javaEngine.step(dt);
                rustEngine.step(dt);
                assertEquals(javaEngine.getTelemetry().currentTick(), rustEngine.getTelemetry().currentTick(),
                        "Tick count must remain identical between engines");
                assertEquals(javaEngine.getTelemetry().totalSimulationTimeSec(), rustEngine.getTelemetry().totalSimulationTimeSec(), 1e-6,
                        "Total simulation time must be identical");
            }

            for (int i = 0; i < count; i++) {
                assertVectorParity(javaEngine.getEntityPosition(javaIds[i]),
                        rustEngine.getEntityPosition(rustIds[i]), EPSILON, "Kinematics entity " + i);
            }

            Vector3f searchCenter = new Vector3f(25.0f, 29.0f, 0.0f);
            assertSortedIdParity(javaEngine.queryEntitiesInRadius(searchCenter, 15.0f),
                    rustEngine.queryEntitiesInRadius(searchCenter, 15.0f), "Kinematics spatial query");
        }
    }

    @Test
    @DisplayName("Dual Engine Parity: World Boundary Reflection Physics")
    void testBoundaryReflectionParity() {
        int w = 50;
        int d = 50;
        int h = 20;
        SparsePheromoneGrid grid = new SparsePheromoneGrid(w, d, h);

        try (SimulationEngine javaEngine = new JavaEcsEngine();
             SimulationEngine rustEngine = new RustNativeEngine()) {

            javaEngine.initialize(w, d, h, grid);
            rustEngine.initialize(w, d, h, grid);
            javaEngine.start();
            rustEngine.start();

            Species species = defaultSpecies();
            float[][] edgePositions = {
                    {0.05f, 25.0f, 0.0f},
                    {49.95f, 25.0f, 0.0f},
                    {25.0f, 0.05f, 0.0f},
                    {25.0f, 49.95f, 0.0f},
                    {0.02f, 0.02f, 0.0f},
                    {49.98f, 49.98f, 0.0f},
                    {0.10f, 49.90f, 5.0f},
                    {49.90f, 0.10f, 10.0f}
            };

            int[] jIds = new int[edgePositions.length];
            int[] rIds = new int[edgePositions.length];
            for (int i = 0; i < edgePositions.length; i++) {
                float[] p = edgePositions[i];
                jIds[i] = javaEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, p[0], p[1], p[2], species);
                rIds[i] = rustEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, p[0], p[1], p[2], species);
            }

            // Large enough dt and step count to trigger multiple wall bounces
            for (int step = 0; step < 60; step++) {
                javaEngine.step(0.5f);
                rustEngine.step(0.5f);
            }

            for (int i = 0; i < edgePositions.length; i++) {
                Vector3f jp = javaEngine.getEntityPosition(jIds[i]);
                Vector3f rp = rustEngine.getEntityPosition(rIds[i]);
                assertVectorParity(jp, rp, 1e-3f, "Reflected entity " + i);
                assertTrue(jp.x() >= 0.0f && jp.x() <= w, "Java X within bounds");
                assertTrue(jp.y() >= 0.0f && jp.y() <= d, "Java Y within bounds");
            }
        }
    }

    @Test
    @DisplayName("Dual Engine Parity: Despawn, Active Count & Query Exclusion")
    void testDespawnAndActiveCountParity() {
        SparsePheromoneGrid grid = new SparsePheromoneGrid(100, 100, 30);

        try (SimulationEngine javaEngine = new JavaEcsEngine();
             SimulationEngine rustEngine = new RustNativeEngine()) {

            javaEngine.initialize(100, 100, 30, grid);
            rustEngine.initialize(100, 100, 30, grid);
            javaEngine.start();
            rustEngine.start();

            Species species = defaultSpecies();
            int count = 10;
            int[] jIds = new int[count];
            int[] rIds = new int[count];
            for (int i = 0; i < count; i++) {
                jIds[i] = javaEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, 50.0f + i, 50.0f, 0.0f, species);
                rIds[i] = rustEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, 50.0f + i, 50.0f, 0.0f, species);
            }

            int[] toRemove = {2, 5, 9};
            for (int idx : toRemove) {
                assertTrue(javaEngine.despawnEntity(jIds[idx]), "Java first despawn must return true");
                assertTrue(rustEngine.despawnEntity(rIds[idx]), "Rust first despawn must return true");
                assertFalse(javaEngine.despawnEntity(jIds[idx]), "Java duplicate despawn must return false");
                assertFalse(rustEngine.despawnEntity(rIds[idx]), "Rust duplicate despawn must return false");
            }

            assertEquals(7, javaEngine.getActiveEntityCount(), "Java active count after 3 despawns");
            assertEquals(7, rustEngine.getActiveEntityCount(), "Rust active count after 3 despawns");

            for (int idx : toRemove) {
                assertNull(javaEngine.getEntityPosition(jIds[idx]), "Java despawned entity position must be null");
                assertNull(rustEngine.getEntityPosition(rIds[idx]), "Rust despawned entity position must be null");
            }

            javaEngine.step(0.1f);
            rustEngine.step(0.1f);

            assertEquals(7, javaEngine.getActiveEntityCount());
            assertEquals(7, rustEngine.getActiveEntityCount());

            Vector3f center = new Vector3f(54.0f, 50.0f, 0.0f);
            List<Integer> jFound = javaEngine.queryEntitiesInRadius(center, 20.0f);
            List<Integer> rFound = rustEngine.queryEntitiesInRadius(center, 20.0f);
            assertEquals(7, jFound.size(), "Despawned entities must not appear in Java radius query");
            assertSortedIdParity(jFound, rFound, "Post-despawn radius query");
        }
    }

    @Test
    @DisplayName("Dual Engine Parity: Starvation Mortality Timing")
    void testStarvationMortalityParity() {
        SparsePheromoneGrid grid = new SparsePheromoneGrid(60, 60, 20);

        try (SimulationEngine javaEngine = new JavaEcsEngine();
             SimulationEngine rustEngine = new RustNativeEngine()) {

            javaEngine.initialize(60, 60, 20, grid);
            rustEngine.initialize(60, 60, 20, grid);
            javaEngine.start();
            rustEngine.start();

            int jId = javaEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, 30.0f, 30.0f, 0.0f, 0.05f, 100.0f, null);
            int rId = rustEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, 30.0f, 30.0f, 0.0f, 0.05f, 100.0f, null);

            assertEquals(1, javaEngine.getActiveEntityCount());
            assertEquals(1, rustEngine.getActiveEntityCount());

            // At dt=1.0s: energy decays 0.01/s -> hits 0 at tick 5; then health decays 5.0/s -> dies at tick 25
            for (int tick = 1; tick <= 30; tick++) {
                javaEngine.step(1.0f);
                rustEngine.step(1.0f);
                assertEquals(javaEngine.getActiveEntityCount(), rustEngine.getActiveEntityCount(),
                        "Active entity count diverged during starvation at tick " + tick);
            }

            assertEquals(0, javaEngine.getActiveEntityCount(), "Java starving ant must die within 30 ticks");
            assertEquals(0, rustEngine.getActiveEntityCount(), "Rust starving ant must die within 30 ticks");
            assertNull(javaEngine.getEntityPosition(jId), "Java dead ant position must be null");
            assertNull(rustEngine.getEntityPosition(rId), "Rust dead ant position must be null");
        }
    }

    @Test
    @DisplayName("Dual Engine Parity: Multi-Radius 3D Spatial Queries")
    void testMultiRadiusSpatialQueryParity() {
        SparsePheromoneGrid grid = new SparsePheromoneGrid(100, 100, 40);

        try (SimulationEngine javaEngine = new JavaEcsEngine();
             SimulationEngine rustEngine = new RustNativeEngine()) {

            javaEngine.initialize(100, 100, 40, grid);
            rustEngine.initialize(100, 100, 40, grid);
            javaEngine.start();
            rustEngine.start();

            Species species = defaultSpecies();
            for (int i = 0; i < 50; i++) {
                float x = 5.0f + (i % 10) * 9.0f;
                float y = 5.0f + (i / 10) * 18.0f;
                float z = (i % 4) * 3.0f;
                javaEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, x, y, z, species);
                rustEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, x, y, z, species);
            }

            for (int s = 0; s < 5; s++) {
                javaEngine.step(0.1f);
                rustEngine.step(0.1f);
            }

            Vector3f center = new Vector3f(45.0f, 45.0f, 3.0f);
            float[] radii = {0.1f, 5.0f, 15.0f, 35.0f, 120.0f};
            for (float r : radii) {
                assertSortedIdParity(javaEngine.queryEntitiesInRadius(center, r),
                        rustEngine.queryEntitiesInRadius(center, r), "Multi-radius r=" + r);
            }

            // Empty corner query
            Vector3f emptyCorner = new Vector3f(99.5f, 99.5f, 39.5f);
            assertTrue(javaEngine.queryEntitiesInRadius(emptyCorner, 0.2f).isEmpty());
            assertTrue(rustEngine.queryEntitiesInRadius(emptyCorner, 0.2f).isEmpty());
        }
    }

    @Test
    @DisplayName("Dual Engine Parity: Lifecycle Reset & Re-Initialization")
    void testLifecycleResetAndReinitializeParity() {
        SparsePheromoneGrid grid = new SparsePheromoneGrid(80, 80, 20);

        try (SimulationEngine javaEngine = new JavaEcsEngine();
             SimulationEngine rustEngine = new RustNativeEngine()) {

            javaEngine.initialize(80, 80, 20, grid);
            rustEngine.initialize(80, 80, 20, grid);
            javaEngine.start();
            rustEngine.start();

            Species species = defaultSpecies();
            javaEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, 10.0f, 10.0f, 0.0f, species);
            rustEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, 10.0f, 10.0f, 0.0f, species);

            javaEngine.step(0.1f);
            rustEngine.step(0.1f);
            assertEquals(1L, javaEngine.getTelemetry().currentTick());
            assertEquals(1L, rustEngine.getTelemetry().currentTick());

            javaEngine.pause();
            rustEngine.pause();
            javaEngine.stop();
            rustEngine.stop();
            javaEngine.reset();
            rustEngine.reset();

            assertEquals(0L, javaEngine.getTelemetry().currentTick());
            assertEquals(0L, rustEngine.getTelemetry().currentTick());
            assertEquals(0, javaEngine.getActiveEntityCount());
            assertEquals(0, rustEngine.getActiveEntityCount());

            // Re-initialize and verify clean state parity
            javaEngine.initialize(80, 80, 20, grid);
            rustEngine.initialize(80, 80, 20, grid);
            javaEngine.start();
            rustEngine.start();

            int jNew = javaEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, 20.0f, 30.0f, 0.0f, species);
            int rNew = rustEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, 20.0f, 30.0f, 0.0f, species);

            for (int s = 0; s < 10; s++) {
                javaEngine.step(0.1f);
                rustEngine.step(0.1f);
            }

            assertEquals(1, javaEngine.getActiveEntityCount());
            assertEquals(1, rustEngine.getActiveEntityCount());
            assertVectorParity(javaEngine.getEntityPosition(jNew), rustEngine.getEntityPosition(rNew), EPSILON, "Post-reset entity");
        }
    }

    @Test
    @DisplayName("Dual Engine Parity: High-Scale 2,000-Entity Stress Determinism")
    void testHighScaleStressParity() {
        SparsePheromoneGrid grid = new SparsePheromoneGrid(200, 200, 40);

        try (SimulationEngine javaEngine = new JavaEcsEngine();
             SimulationEngine rustEngine = new RustNativeEngine()) {

            javaEngine.initialize(200, 200, 40, grid);
            rustEngine.initialize(200, 200, 40, grid);
            javaEngine.start();
            rustEngine.start();

            Species species = defaultSpecies();
            final int total = 2_000;
            int[] jIds = new int[total];
            int[] rIds = new int[total];

            for (int i = 0; i < total; i++) {
                float x = 5.0f + (i % 50) * 3.8f;
                float y = 5.0f + (i / 50) * 4.7f;
                jIds[i] = javaEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, x, y, 0.0f, species);
                rIds[i] = rustEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, x, y, 0.0f, species);
            }

            assertEquals(total, javaEngine.getActiveEntityCount());
            assertEquals(total, rustEngine.getActiveEntityCount());

            for (int s = 0; s < 20; s++) {
                javaEngine.step(0.1f);
                rustEngine.step(0.1f);
            }

            assertEquals(total, javaEngine.getActiveEntityCount());
            assertEquals(total, rustEngine.getActiveEntityCount());

            for (int i = 0; i < total; i += 100) {
                assertVectorParity(javaEngine.getEntityPosition(jIds[i]),
                        rustEngine.getEntityPosition(rIds[i]), 1e-3f, "Stress entity " + i);
            }

            Vector3f probe = new Vector3f(100.0f, 100.0f, 0.0f);
            assertSortedIdParity(javaEngine.queryEntitiesInRadius(probe, 25.0f),
                    rustEngine.queryEntitiesInRadius(probe, 25.0f), "Stress spatial query");
        }
    }

    @Test
    @DisplayName("Dual Engine Parity: Environmental Boundaries & Invalid ID Edge Cases")
    void testBoundaryAndEdgeCasesParity() {
        SparsePheromoneGrid grid = new SparsePheromoneGrid(50, 50, 20);

        try (SimulationEngine javaEngine = new JavaEcsEngine();
             SimulationEngine rustEngine = new RustNativeEngine()) {

            javaEngine.initialize(50, 50, 20, grid);
            rustEngine.initialize(50, 50, 20, grid);

            javaEngine.updateEnvironmentalBoundaryConditions(28.5f, 0.72f, 240.0f);
            rustEngine.updateEnvironmentalBoundaryConditions(28.5f, 0.72f, 240.0f);

            // Invalid IDs and null spatial center must behave identically
            assertNull(javaEngine.getEntityPosition(-1));
            assertNull(rustEngine.getEntityPosition(-1));
            assertNull(javaEngine.getEntityPosition(99999));
            assertNull(rustEngine.getEntityPosition(99999));
            assertFalse(javaEngine.despawnEntity(-1));
            assertFalse(rustEngine.despawnEntity(-1));
            assertFalse(javaEngine.despawnEntity(99999));
            assertFalse(rustEngine.despawnEntity(99999));
            assertTrue(javaEngine.queryEntitiesInRadius(null, 10.0f).isEmpty());
            assertTrue(rustEngine.queryEntitiesInRadius(null, 10.0f).isEmpty());

            for (int i = 0; i < 10; i++) {
                javaEngine.step(0.2f);
                rustEngine.step(0.2f);
            }

            assertEquals(10L, javaEngine.getTelemetry().currentTick());
            assertEquals(10L, rustEngine.getTelemetry().currentTick());
        }
    }

    @Test
    @DisplayName("Dual Engine Parity: Custom Initial Energy & Health Starvation Timing")
    void testCustomInitialHealthAndEnergyParity() {
        SparsePheromoneGrid grid = new SparsePheromoneGrid(60, 60, 20);
        try (SimulationEngine javaEngine = new JavaEcsEngine();
             SimulationEngine rustEngine = new RustNativeEngine()) {
            javaEngine.initialize(60, 60, 20, grid);
            rustEngine.initialize(60, 60, 20, grid);
            javaEngine.start();
            rustEngine.start();

            Species sp = defaultSpecies();
            // Fragile ant (health=10) dies at ~2s of starvation; tougher ant (health=30) dies at ~6s
            int jLow = javaEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, 10f, 10f, 0f, 0.01f, 10.0f, sp);
            int rLow = rustEngine.spawnAnt(TEST_COLONY_ID, Caste.WORKER, Job.FORAGER, 10f, 10f, 0f, 0.01f, 10.0f, sp);
            int jHigh = javaEngine.spawnAnt(TEST_COLONY_ID, Caste.SOLDIER, Job.GUARD, 20f, 20f, 0f, 0.01f, 30.0f, sp);
            int rHigh = rustEngine.spawnAnt(TEST_COLONY_ID, Caste.SOLDIER, Job.GUARD, 20f, 20f, 0f, 0.01f, 30.0f, sp);
            assertEquals(jLow, rLow);
            assertEquals(jHigh, rHigh);

            for (int tick = 1; tick <= 20; tick++) {
                javaEngine.step(0.5f);
                rustEngine.step(0.5f);
                assertEquals(javaEngine.getActiveEntityCount(), rustEngine.getActiveEntityCount(),
                        "Active entity count diverged at tick " + tick);
            }
            assertEquals(0, javaEngine.getActiveEntityCount());
            assertEquals(0, rustEngine.getActiveEntityCount());
        }
    }
}
