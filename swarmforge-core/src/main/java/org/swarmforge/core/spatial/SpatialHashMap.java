/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.spatial;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Zero-boxing, flat primitive-array Spatial Hash Map implementation.
 *
 * <p>Uses a power-of-two open-chained primitive bucket table ({@code int[] bucketHead} + {@code int[] next})
 * paired with contiguous coordinate arrays ({@code xs}, {@code ys}, {@code zs}), eliminating
 * {@code Long} autoboxing, per-cell {@code ArrayList} allocations, and {@code Entry} wrapper objects
 * during high-frequency {@link #insert}, {@link #queryRange}, and {@link #queryRadius} calls.
 *
 * @param <T> Type of element stored in the spatial index.
 */
public class SpatialHashMap<T> implements SpatialPartition<T> {

    private static final int TABLE_BITS = 12;
    private static final int TABLE_SIZE = 1 << TABLE_BITS; // 4096 buckets (16 KB, fits in L1 cache)
    private static final int TABLE_MASK = TABLE_SIZE - 1;
    private static final int INITIAL_CAPACITY = 256;

    private final float cellSize;
    private final float invCellSize;
    private final int[] bucketHead = new int[TABLE_SIZE];

    private Object[] items = new Object[INITIAL_CAPACITY];
    private float[] xs = new float[INITIAL_CAPACITY];
    private float[] ys = new float[INITIAL_CAPACITY];
    private float[] zs = new float[INITIAL_CAPACITY];
    private int[] cellX = new int[INITIAL_CAPACITY];
    private int[] cellY = new int[INITIAL_CAPACITY];
    private int[] cellZ = new int[INITIAL_CAPACITY];
    private int[] bucketOf = new int[INITIAL_CAPACITY];
    private int[] next = new int[INITIAL_CAPACITY];
    private int[] freeSlots = new int[INITIAL_CAPACITY];
    private int freeCount = 0;
    private int count = 0;
    private int activeCount = 0;

    private final Map<T, Integer> reverseLookup = new HashMap<>(INITIAL_CAPACITY);

    public SpatialHashMap(float cellSize) {
        this.cellSize = Math.max(0.001f, cellSize);
        this.invCellSize = 1.0f / this.cellSize;
        Arrays.fill(this.bucketHead, -1);
    }

    private static int bucketIndex(int cx, int cy, int cz) {
        long h = (cx * 73856093L) ^ (cy * 19349663L) ^ (cz * 83492791L);
        h ^= (h >>> 33);
        h *= 0xff51afd7ed558ccdL;
        return (int) (h >>> (64 - TABLE_BITS)) & TABLE_MASK;
    }

    private void ensureCapacity(int minCap) {
        if (minCap <= items.length) return;
        int newCap = Math.max(minCap, items.length + (items.length >>> 1));
        items = Arrays.copyOf(items, newCap);
        xs = Arrays.copyOf(xs, newCap);
        ys = Arrays.copyOf(ys, newCap);
        zs = Arrays.copyOf(zs, newCap);
        cellX = Arrays.copyOf(cellX, newCap);
        cellY = Arrays.copyOf(cellY, newCap);
        cellZ = Arrays.copyOf(cellZ, newCap);
        bucketOf = Arrays.copyOf(bucketOf, newCap);
        next = Arrays.copyOf(next, newCap);
    }

    @Override
    public synchronized void insert(T element, float x, float y, float z) {
        if (element == null) return;
        Integer existing = reverseLookup.get(element);
        if (existing != null) {
            removeSlot(existing);
        }
        int slot = (freeCount > 0) ? freeSlots[--freeCount] : count++;
        ensureCapacity(Math.max(count, slot + 1));
        int cx = (int) Math.floor(x * invCellSize);
        int cy = (int) Math.floor(y * invCellSize);
        int cz = (int) Math.floor(z * invCellSize);
        int b = bucketIndex(cx, cy, cz);

        items[slot] = element;
        xs[slot] = x;
        ys[slot] = y;
        zs[slot] = z;
        cellX[slot] = cx;
        cellY[slot] = cy;
        cellZ[slot] = cz;
        bucketOf[slot] = b;
        next[slot] = bucketHead[b];
        bucketHead[b] = slot;
        reverseLookup.put(element, slot);
        activeCount++;
    }

    /**
     * Zero-boxing bulk insertion used during full per-tick index rebuilds after {@link #clear()}.
     * Assumes elements are unique within the current rebuild pass and skips {@code reverseLookup} boxing.
     */
    public synchronized void insertBulk(T element, float x, float y, float z) {
        if (element == null) return;
        int slot = (freeCount > 0) ? freeSlots[--freeCount] : count++;
        ensureCapacity(Math.max(count, slot + 1));
        int cx = (int) Math.floor(x * invCellSize);
        int cy = (int) Math.floor(y * invCellSize);
        int cz = (int) Math.floor(z * invCellSize);
        int b = bucketIndex(cx, cy, cz);

        items[slot] = element;
        xs[slot] = x;
        ys[slot] = y;
        zs[slot] = z;
        cellX[slot] = cx;
        cellY[slot] = cy;
        cellZ[slot] = cz;
        bucketOf[slot] = b;
        next[slot] = bucketHead[b];
        bucketHead[b] = slot;
        activeCount++;
    }

    private void removeSlot(int slot) {
        removeSlot(slot, true);
    }

    private void removeSlot(int slot, boolean recycleSlot) {
        int b = bucketOf[slot];
        if (b < 0) return;
        int cur = bucketHead[b];
        int prev = -1;
        while (cur != -1) {
            if (cur == slot) {
                if (prev == -1) {
                    bucketHead[b] = next[cur];
                } else {
                    next[prev] = next[cur];
                }
                next[cur] = -1;
                bucketOf[cur] = -1;
                items[cur] = null;
                activeCount--;
                if (recycleSlot) {
                    if (freeCount >= freeSlots.length) {
                        freeSlots = Arrays.copyOf(freeSlots, freeSlots.length + (freeSlots.length >>> 1));
                    }
                    freeSlots[freeCount++] = cur;
                }
                return;
            }
            prev = cur;
            cur = next[cur];
        }
    }

    @Override
    public synchronized boolean remove(T element) {
        Integer slot = reverseLookup.remove(element);
        if (slot == null) return false;
        removeSlot(slot, true);
        return true;
    }

    @Override
    public synchronized void update(T element, float oldX, float oldY, float oldZ, float newX, float newY, float newZ) {
        Integer slotObj = reverseLookup.get(element);
        if (slotObj == null) {
            insert(element, newX, newY, newZ);
            return;
        }
        int slot = slotObj;
        int ncx = (int) Math.floor(newX * invCellSize);
        int ncy = (int) Math.floor(newY * invCellSize);
        int ncz = (int) Math.floor(newZ * invCellSize);
        if (ncx == cellX[slot] && ncy == cellY[slot] && ncz == cellZ[slot]) {
            xs[slot] = newX;
            ys[slot] = newY;
            zs[slot] = newZ;
            return;
        }
        removeSlot(slot, false);
        int b = bucketIndex(ncx, ncy, ncz);
        items[slot] = element;
        xs[slot] = newX;
        ys[slot] = newY;
        zs[slot] = newZ;
        cellX[slot] = ncx;
        cellY[slot] = ncy;
        cellZ[slot] = ncz;
        bucketOf[slot] = b;
        next[slot] = bucketHead[b];
        bucketHead[b] = slot;
        activeCount++;
    }

    @Override
    @SuppressWarnings("unchecked")
    public synchronized List<T> queryRange(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        List<T> results = new ArrayList<>();
        int startX = (int) Math.floor(minX * invCellSize);
        int endX = (int) Math.floor(maxX * invCellSize);
        int startY = (int) Math.floor(minY * invCellSize);
        int endY = (int) Math.floor(maxY * invCellSize);
        int startZ = (int) Math.floor(minZ * invCellSize);
        int endZ = (int) Math.floor(maxZ * invCellSize);

        for (int ix = startX; ix <= endX; ix++) {
            for (int iy = startY; iy <= endY; iy++) {
                for (int iz = startZ; iz <= endZ; iz++) {
                    int idx = bucketHead[bucketIndex(ix, iy, iz)];
                    while (idx != -1) {
                        if (cellX[idx] == ix && cellY[idx] == iy && cellZ[idx] == iz) {
                            float ex = xs[idx], ey = ys[idx], ez = zs[idx];
                            if (ex >= minX && ex <= maxX && ey >= minY && ey <= maxY && ez >= minZ && ez <= maxZ) {
                                results.add((T) items[idx]);
                            }
                        }
                        idx = next[idx];
                    }
                }
            }
        }
        return results;
    }

    @Override
    @SuppressWarnings("unchecked")
    public synchronized List<T> queryRadius(float x, float y, float z, float radius) {
        List<T> results = new ArrayList<>();
        float rSq = radius * radius;
        int startX = (int) Math.floor((x - radius) * invCellSize);
        int endX = (int) Math.floor((x + radius) * invCellSize);
        int startY = (int) Math.floor((y - radius) * invCellSize);
        int endY = (int) Math.floor((y + radius) * invCellSize);
        int startZ = (int) Math.floor((z - radius) * invCellSize);
        int endZ = (int) Math.floor((z + radius) * invCellSize);

        for (int ix = startX; ix <= endX; ix++) {
            for (int iy = startY; iy <= endY; iy++) {
                for (int iz = startZ; iz <= endZ; iz++) {
                    int idx = bucketHead[bucketIndex(ix, iy, iz)];
                    while (idx != -1) {
                        if (cellX[idx] == ix && cellY[idx] == iy && cellZ[idx] == iz) {
                            float dx = xs[idx] - x;
                            float dy = ys[idx] - y;
                            float dz = zs[idx] - z;
                            if (dx * dx + dy * dy + dz * dz <= rSq) {
                                results.add((T) items[idx]);
                            }
                        }
                        idx = next[idx];
                    }
                }
            }
        }
        return results;
    }

    @Override
    public synchronized void clear() {
        Arrays.fill(bucketHead, -1);
        Arrays.fill(items, 0, count, null);
        count = 0;
        freeCount = 0;
        activeCount = 0;
        reverseLookup.clear();
    }

    @Override
    public int size() {
        return activeCount;
    }
}
