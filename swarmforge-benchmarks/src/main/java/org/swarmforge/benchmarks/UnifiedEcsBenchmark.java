package org.swarmforge.benchmarks;
import org.swarmforge.core.domain.Caste;
import org.swarmforge.core.domain.Job;

import org.swarmforge.core.engine.JavaEcsEngine;
import org.swarmforge.core.gpu.SparsePheromoneGrid;
import java.util.UUID;

/**
 * SwarmForge v1.0.0-beta.3 Unified ECS Performance Benchmark.
 * Measures entity throughput, frame latency, ant-updates/sec, and heap footprint
 * across populations from 1,000 to 1,000,000 entities.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class UnifiedEcsBenchmark {

    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println(" SwarmForge v1.0.0-beta.3 Unified ECS Performance Benchmark");
        System.out.println("=================================================");

        // Populations requested: 5k, 10k, 20k, 50k, 100k, 200k, 500k, 1M, 1.5M, 2M
        int[] testPopulations = {5_000, 10_000, 20_000, 50_000, 100_000, 200_000, 500_000, 1_000_000, 1_500_000, 2_000_000};
        int warmupTicks   = 5;
        int benchmarkTicks = 30;
        float dt = 0.016666667f; // 60 Hz

        for (int popSize : testPopulations) {
            runBenchmark(popSize, warmupTicks, benchmarkTicks, dt);
        }

        System.out.println("\n[DONE] Full ECS benchmark suite completed.");
    }

    private static void runBenchmark(int popSize, int warmupTicks, int benchmarkTicks, float dt) {
        System.out.printf("%n--> Benchmarking Population: %,d ECS Ants...%n", popSize);
        System.gc();
        try { Thread.sleep(100); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }

        long memBefore = usedHeapMB();

        JavaEcsEngine engine = new JavaEcsEngine();
        engine.initialize(100, 100, 40, new SparsePheromoneGrid(100, 100, 40));
        engine.start();
        UUID colonyId = UUID.randomUUID();
        for (int i = 0; i < popSize; i++) {
            engine.spawnAnt(colonyId, Caste.WORKER, Job.FORAGER, 50f, 50f, 0f, null);
        }

        // Warmup
        for (int i = 0; i < warmupTicks; i++) engine.step(dt);

        // Benchmark
        long t0 = System.nanoTime();
        for (int i = 0; i < benchmarkTicks; i++) engine.step(dt);
        long elapsed = System.nanoTime() - t0;
        engine.close();

        long memAfter = usedHeapMB();

        double totalSec  = elapsed / 1e9;
        double tps       = benchmarkTicks / totalSec;
        double msPerTick = (elapsed / (double) benchmarkTicks) / 1e6;
        double antRate   = (popSize * (double) benchmarkTicks) / totalSec;
        long   memMB     = Math.max(0, memAfter - memBefore);

        System.out.printf("   Ticks         : %d%n",            benchmarkTicks);
        System.out.printf("   Time          : %.3f s%n",        totalSec);
        System.out.printf("   Throughput    : %.1f TPS  (%.2f ms/tick)%n", tps, msPerTick);
        System.out.printf("   Ant-Update/s  : %,.0f%n",         antRate);
        System.out.printf("   Heap delta    : %d MB%n",          memMB);
    }

    private static long usedHeapMB() {
        Runtime rt = Runtime.getRuntime();
        return (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
    }
}
