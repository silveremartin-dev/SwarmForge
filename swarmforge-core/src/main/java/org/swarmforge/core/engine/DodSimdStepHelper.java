/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.engine;

import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.VectorSpecies;

/**
 * Isolated Panama Vector API (SIMD AVX2 / AVX-512) kinematics integration helper for
 * {@link CompactDodEntityBuffer}.
 *
 * <p>Kept in a separate class so {@link CompactDodEntityBuffer} loads cleanly even on JVMs
 * launched without {@code --add-modules jdk.incubator.vector}, falling back transparently to
 * JIT auto-vectorized scalar loops with bit-for-bit identical results.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant (Google DeepMind)
 */
public final class DodSimdStepHelper {

    private static final VectorSpecies<Float> SPECIES = FloatVector.SPECIES_PREFERRED;

    private DodSimdStepHelper() {
    }

    /**
     * Integrates position kinematics and basal metabolic energy decay over {@code [start, end)}
     * using hardware SIMD vector lanes.
     */
    public static void integrateSimd(float[] px, float[] py, float[] pz,
                                     float[] vx, float[] vy, float[] vz,
                                     float[] e, byte[] al, int start, int end, float dt, float energyDecay) {
        final int vectorBound = SPECIES.loopBound(end - start);
        final int limit = start + vectorBound;
        final int laneLen = SPECIES.length();

        for (int i = start; i < limit; i += laneLen) {
            boolean allAlive = true;
            for (int j = 0; j < laneLen; j++) {
                if (al[i + j] == 0) {
                    allAlive = false;
                    break;
                }
            }
            if (allAlive) {
                FloatVector.fromArray(SPECIES, px, i)
                        .add(FloatVector.fromArray(SPECIES, vx, i).mul(dt))
                        .intoArray(px, i);
                FloatVector.fromArray(SPECIES, py, i)
                        .add(FloatVector.fromArray(SPECIES, vy, i).mul(dt))
                        .intoArray(py, i);
                FloatVector.fromArray(SPECIES, pz, i)
                        .add(FloatVector.fromArray(SPECIES, vz, i).mul(dt))
                        .intoArray(pz, i);
                FloatVector.fromArray(SPECIES, e, i)
                        .sub(energyDecay)
                        .max(0.0f)
                        .intoArray(e, i);
            } else {
                for (int j = i; j < i + laneLen; j++) {
                    if (al[j] == 0) continue;
                    px[j] += vx[j] * dt;
                    py[j] += vy[j] * dt;
                    pz[j] += vz[j] * dt;
                    e[j] = Math.max(0.0f, e[j] - energyDecay);
                }
            }
        }

        for (int i = limit; i < end; i++) {
            if (al[i] == 0) continue;
            px[i] += vx[i] * dt;
            py[i] += vy[i] * dt;
            pz[i] += vz[i] * dt;
            e[i] = Math.max(0.0f, e[i] - energyDecay);
        }
    }
}
