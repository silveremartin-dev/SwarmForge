/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import org.swarmforge.core.spatial.Morton3D;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Represents the 3D voxel world where the simulation takes place.
 * Uses Morton encoding for efficient sparse voxel storage.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
@com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
public class Terrarium {

    private static final TerrariumCell.Material[] MATERIAL_VALUES = TerrariumCell.Material.values();
    private static final int MAX_FLAT_VOXELS = 16_777_216;

    private int width;
    private int height;
    private int depth;
    private ConcurrentHashMap<Long, TerrariumCell> cells;
    private transient byte[] flatMaterials;
    private transient float[] surfaceHeightMap;
    private transient boolean heightMapDirty = true;

    // Environmental parameters
    private double latitude;
    private double longitude;
    private double altitude;
    private float ambientTemperature;
    private float ambientHumidity;

    private ConcurrentHashMap<java.util.UUID, Colony> colonies;

    public Terrarium() {
        this.cells = new ConcurrentHashMap<>();
        this.colonies = new ConcurrentHashMap<>();
    }

    /**
     * Create a new terrarium with the given dimensions.
     *
     * @param width  Width in cells (X axis)
     * @param height Height in cells (Y axis)
     * @param depth  Depth in cells (Z axis)
     */
    public Terrarium(int width, int height, int depth) {
        this();
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.surfaceHeightMap = (width > 0 && height > 0) ? new float[width * height] : null;
        long totalVoxels = (long) width * (long) height * (long) depth;
        if (totalVoxels > 0 && totalVoxels <= MAX_FLAT_VOXELS) {
            this.flatMaterials = new byte[(int) totalVoxels];
            java.util.Arrays.fill(this.flatMaterials, (byte) TerrariumCell.Material.AIR.ordinal());
        }
        this.heightMapDirty = true;
        this.ambientTemperature = 20f;
        this.ambientHumidity = 50f;
    }

    public void addColony(Colony colony) {
        if (colony != null) {
            colony.setTerrarium(this);
            colonies.put(colony.getId(), colony);
        }
    }

    public java.util.Collection<Colony> getColonies() {
        return colonies.values();
    }

    /**
     * Get cell at the specified coordinates.
     * Returns an air cell if no cell exists at that position.
     */
    public TerrariumCell getCell(int x, int y, int z) {
        if (!inBounds(x, y, z)) {
            return TerrariumCell.earth(x, y, z); // Out of bounds = rock
        }
        long key = Morton3D.encode(x, y, z);
        TerrariumCell cell = cells.get(key);
        return cell != null ? cell : TerrariumCell.air(x, y, z);
    }

    /**
     * Zero-allocation O(1) material lookup backed by a flat primitive {@code byte[]} grid
     * (zero Morton hashing, zero {@code Long} boxing, zero {@link TerrariumCell} allocation).
     */
    public TerrariumCell.Material getMaterial(int x, int y, int z) {
        if (!inBounds(x, y, z)) {
            return TerrariumCell.Material.EARTH;
        }
        if (flatMaterials != null) {
            int ord = flatMaterials[(z * height + y) * width + x] & 0xFF;
            if (ord < MATERIAL_VALUES.length) {
                return MATERIAL_VALUES[ord];
            }
        }
        TerrariumCell cell = cells.get(Morton3D.encode(x, y, z));
        return cell != null ? cell.material() : TerrariumCell.Material.AIR;
    }

    /**
     * Returns the stored cell at (x, y, z) if present, or {@code null} for implicit air voxels.
     * Prevents callers like pheromone sync from polluting the sparse map with empty AIR cells.
     */
    public TerrariumCell getExistingCell(int x, int y, int z) {
        if (!inBounds(x, y, z)) {
            return null;
        }
        return cells.get(Morton3D.encode(x, y, z));
    }

    /**
     * Set cell at the specified coordinates.
     */
    public void setCell(TerrariumCell cell) {
        int x = cell.x(), y = cell.y(), z = cell.z();
        long key = Morton3D.encode(x, y, z);
        cells.put(key, cell);
        if (flatMaterials != null && inBounds(x, y, z)) {
            flatMaterials[(z * height + y) * width + x] = (byte) cell.material().ordinal();
        }
        updateHeightMapColumn(x, y, z, cell.material());
    }

    private void updateHeightMapColumn(int x, int y, int z, TerrariumCell.Material mat) {
        if (surfaceHeightMap == null || x < 0 || x >= width || y < 0 || y >= height) {
            heightMapDirty = true;
            return;
        }
        int idx = y * width + x;
        float top = z + 0.5f;
        if (mat != TerrariumCell.Material.AIR) {
            if (top > surfaceHeightMap[idx]) {
                surfaceHeightMap[idx] = top;
            }
        } else if (Math.abs(surfaceHeightMap[idx] - top) < 0.01f) {
            // Recompute only this single column when its topmost solid voxel is carved
            float newSurf = 0.0f;
            for (int cz = z - 1; cz >= 0; cz--) {
                if (getMaterial(x, y, cz) != TerrariumCell.Material.AIR) {
                    newSurf = cz + 0.5f;
                    break;
                }
            }
            surfaceHeightMap[idx] = newSurf;
        }
    }

    /**
     * Check if coordinates are within bounds.
     */
    public boolean inBounds(int x, int y, int z) {
        return x >= 0 && x < width && y >= 0 && y < height && z >= 0 && z < depth;
    }

    /**
     * Get the number of cells currently stored (sparse count).
     */
    public int getCellCount() {
        return cells.size();
    }

    public java.util.Collection<TerrariumCell> getAllCells() {
        return cells.values();
    }

    /**
     * Check if the terrarium contains active water cells (rivers, lakes, streams).
     */
    public boolean hasWater() {
        for (TerrariumCell c : cells.values()) {
            if (c.material() == TerrariumCell.Material.WATER) return true;
        }
        return false;
    }

    public boolean hasRiver() {
        return hasWater();
    }

    public void clear() {
        cells.clear();
        colonies.clear();
        if (flatMaterials != null) {
            java.util.Arrays.fill(flatMaterials, (byte) TerrariumCell.Material.AIR.ordinal());
        }
        if (surfaceHeightMap != null) {
            java.util.Arrays.fill(surfaceHeightMap, 0.0f);
        }
        heightMapDirty = false;
    }

    /**
     * Computes the exact ground surface elevation Z at coordinates (x, y) in O(1) via cached primitive heightmap.
     */
    public float getSurfaceElevation(float x, float y) {
        if (width <= 0 || height <= 0) return 0.0f;
        if (surfaceHeightMap == null || surfaceHeightMap.length != width * height) {
            surfaceHeightMap = new float[width * height];
            heightMapDirty = true;
        }
        if (heightMapDirty) {
            rebuildHeightMap();
        }
        int ix = Math.max(0, Math.min(width - 1, Math.round(x)));
        int iy = Math.max(0, Math.min(height - 1, Math.round(y)));
        return surfaceHeightMap[iy * width + ix];
    }

    private void rebuildHeightMap() {
        java.util.Arrays.fill(surfaceHeightMap, 0.0f);
        for (TerrariumCell cell : cells.values()) {
            if (cell != null && cell.material() != TerrariumCell.Material.AIR
                    && cell.x() >= 0 && cell.x() < width && cell.y() >= 0 && cell.y() < height) {
                int idx = cell.y() * width + cell.x();
                float top = cell.z() + 0.5f;
                if (top > surfaceHeightMap[idx]) {
                    surfaceHeightMap[idx] = top;
                }
            }
        }
        heightMapDirty = false;
    }

    // === Continuous Physical Field Trilinear Interpolation ===

    /**
     * Samples temperature at continuous floating coordinates (x, y, z) via 3D trilinear interpolation.
     */
    public float getInterpolatedTemperature(float x, float y, float z) {
        return sampleTrilinearScalar(x, y, z, TerrariumCell::temperature);
    }

    /**
     * Samples relative humidity (%) at continuous floating coordinates (x, y, z) via 3D trilinear interpolation.
     */
    public float getInterpolatedHumidity(float x, float y, float z) {
        return sampleTrilinearScalar(x, y, z, TerrariumCell::humidity);
    }

    /**
     * Samples CO2 concentration (ppm) at continuous floating coordinates (x, y, z) via 3D trilinear interpolation.
     */
    public float getInterpolatedCO2(float x, float y, float z) {
        return sampleTrilinearScalar(x, y, z, TerrariumCell::co2);
    }

    /**
     * Samples atmospheric pressure (hPa) at continuous floating coordinates (x, y, z) via 3D trilinear interpolation.
     */
    public float getInterpolatedPressure(float x, float y, float z) {
        return sampleTrilinearScalar(x, y, z, TerrariumCell::pressure);
    }

    /**
     * Trilinear interpolation engine for scalar physical fields across 8 neighboring voxel centers.
     */
    public float sampleTrilinearScalar(float x, float y, float z, java.util.function.Function<TerrariumCell, Float> getter) {
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        int z0 = (int) Math.floor(z);
        int x1 = x0 + 1;
        int y1 = y0 + 1;
        int z1 = z0 + 1;

        float fx = x - x0;
        float fy = y - y0;
        float fz = z - z0;

        float c000 = getter.apply(getCell(x0, y0, z0));
        float c100 = getter.apply(getCell(x1, y0, z0));
        float c010 = getter.apply(getCell(x0, y1, z0));
        float c110 = getter.apply(getCell(x1, y1, z0));
        float c001 = getter.apply(getCell(x0, y0, z1));
        float c101 = getter.apply(getCell(x1, y0, z1));
        float c011 = getter.apply(getCell(x0, y1, z1));
        float c111 = getter.apply(getCell(x1, y1, z1));

        float c00 = c000 * (1f - fx) + c100 * fx;
        float c01 = c001 * (1f - fx) + c101 * fx;
        float c10 = c010 * (1f - fx) + c110 * fx;
        float c11 = c011 * (1f - fx) + c111 * fx;

        float c0 = c00 * (1f - fy) + c10 * fy;
        float c1 = c01 * (1f - fy) + c11 * fy;

        return c0 * (1f - fz) + c1 * fz;
    }

    // Getters
    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getDepth() {
        return depth;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public double getAltitude() {
        return altitude;
    }

    public float getAmbientTemperature() {
        return ambientTemperature;
    }

    public float getAmbientHumidity() {
        return ambientHumidity;
    }

    // Setters
    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public void setAltitude(double altitude) {
        this.altitude = altitude;
    }

    public void setAmbientTemperature(float t) {
        this.ambientTemperature = t;
    }

    public void setAmbientHumidity(float h) {
        this.ambientHumidity = h;
    }

    // === GPU Support ===

    /**
     * Export pheromone data to a dense flattened array for GPU processing.
     * Format: [ (x + y*w + z*w*h) * types + typeIndex ]
     * 
     * @return Flattened float array
     */
    public float[] exportPheromones() {
        int totalSize = width * height * depth * TerrariumCell.PHEROMONE_TYPES;
        float[] data = new float[totalSize];

        // Iterate only existing cells to populate
        cells.values().forEach(cell -> {
            int index = (cell.x() + cell.y() * width + cell.z() * width * height) * TerrariumCell.PHEROMONE_TYPES;
            float[] p = cell.pheromones();
            // Manual copy is faster than System.arraycopy for small size 8?
            for (int i = 0; i < TerrariumCell.PHEROMONE_TYPES; i++) {
                data[index + i] = p[i];
            }
        });

        return data;
    }

    /**
     * Import processed pheromone data from GPU dense array.
     * Updates in-place if possible, creates new cells if needed.
     */
    public void importPheromones(float[] data) {
        // Iterate dense array
        // We can optimize by only checking cells that were active or just brute force
        // iterating the array?
        // Iterating 64^3 (262k) blocks is fast on CPU.
        // But 128^3 (2M) might differ.

        int w = width;
        int wh = width * height;
        int types = TerrariumCell.PHEROMONE_TYPES;

        for (int i = 0; i < data.length; i += types) {
            // Check if any pheromone is non-zero (above functional epsilon)
            boolean hasPheromone = false;
            for (int t = 0; t < types; t++) {
                if (data[i + t] > 0.001f) {
                    hasPheromone = true;
                    break;
                }
            }

            int cellIndex = i / types;
            int z = cellIndex / wh;
            int rem = cellIndex % wh;
            int y = rem / w;
            int x = rem % w;

            if (hasPheromone) {
                // Update or Create
                long key = Morton3D.encode(x, y, z);
                TerrariumCell cell = cells.get(key);

                if (cell != null) {
                    // Update existing array in-place
                    float[] p = cell.pheromones();
                    for (int t = 0; t < types; t++) {
                        p[t] = data[i + t];
                    }
                } else {
                    // Create new AIR cell
                    // Note: This breaks "Sparse" nature if pheromone diffuses everywhere.
                    // But if it's significant, it must exist.
                    float[] newP = new float[types];
                    for (int t = 0; t < types; t++) {
                        newP[t] = data[i + t];
                    }
                    // Create AIR node
                    cells.put(key, new TerrariumCell(
                            x, y, z,
                            TerrariumCell.Material.AIR,
                            newP, 20f, 50f,
                            TerrariumCell.DEFAULT_CO2, TerrariumCell.DEFAULT_O2,
                            1f, 0f, 0f, TerrariumCell.DEFAULT_PRESSURE));
                }
            } else {
                // If 0, and cell exists?
                // If it was just an AIR cell for pheromone, we could remove it to save memory.
                // But safer to leave it for now to avoid ConcurrentModification if we were
                // iterating map (we are not).
                // Cleanup can happen separately.
            }
        }
    }
}
