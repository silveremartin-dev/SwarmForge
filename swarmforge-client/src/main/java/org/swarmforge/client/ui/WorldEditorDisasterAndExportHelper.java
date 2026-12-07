package org.swarmforge.client.ui;

import org.swarmforge.client.ui.world.TerrainProceduralGenerator;
import org.swarmforge.core.domain.Terrarium;
import org.swarmforge.core.domain.TerrariumCell;

/**
 * Handles disaster simulations (wildfire, flood, drought) and terrarium model exports for {@link WorldEditorPane}.
 */
public final class WorldEditorDisasterAndExportHelper {

    private WorldEditorDisasterAndExportHelper() {}

    public static void triggerWildfire(WorldEditorPane pane, int cx, int cy, int radius) {
        if (pane.surfaceFloraItems != null) {
            for (WorldEditorPane.SurfaceFloraItem item : pane.surfaceFloraItems) {
                double distSq = (item.gx - cx) * (item.gx - cx) + (item.gy - cy) * (item.gy - cy);
                if (distSq <= radius * radius) {
                    item.isCharred = true;
                    if (item.type < 4) item.type = 5;
                }
            }
        }
        if (pane.tempGrid != null && pane.humidityGrid != null && pane.phGrid != null) {
            for (int x = Math.max(0, cx - radius); x <= Math.min(WorldEditorPane.GRID_SIZE - 1, cx + radius); x++) {
                for (int y = Math.max(0, cy - radius); y <= Math.min(WorldEditorPane.GRID_SIZE - 1, cy + radius); y++) {
                    double distSq = (x - cx) * (x - cx) + (y - cy) * (y - cy);
                    if (distSq <= radius * radius) {
                        for (int d = 0; d < WorldEditorPane.SOIL_DEPTH; d++) {
                            pane.humidityGrid[x][y][d] = 0.0f;
                            pane.phGrid[x][y][d] = Math.min(10.0f, pane.phGrid[x][y][d] + 1.2f);
                            pane.tempGrid[x][y][d] = Math.min(120.0f, pane.tempGrid[x][y][d] + 85.0f);
                        }
                    }
                }
            }
        }
        pane.repaintAllViews();
    }

    public static void triggerFlood(WorldEditorPane pane, int cx, int cy, int radius) {
        if (pane.tempGrid != null && pane.humidityGrid != null) {
            for (int x = Math.max(0, cx - radius); x <= Math.min(WorldEditorPane.GRID_SIZE - 1, cx + radius); x++) {
                for (int y = Math.max(0, cy - radius); y <= Math.min(WorldEditorPane.GRID_SIZE - 1, cy + radius); y++) {
                    double distSq = (x - cx) * (x - cx) + (y - cy) * (y - cy);
                    if (distSq <= radius * radius) {
                        for (int d = 0; d < WorldEditorPane.SOIL_DEPTH; d++) {
                            pane.humidityGrid[x][y][d] = 1.0f;
                            pane.tempGrid[x][y][d] = Math.max(5.0f, pane.tempGrid[x][y][d] - 12.0f);
                        }
                    }
                }
            }
        }
        pane.repaintAllViews();
    }

    public static void triggerDrought(WorldEditorPane pane) {
        if (pane.tempGrid != null && pane.humidityGrid != null) {
            for (int x = 0; x < WorldEditorPane.GRID_SIZE; x++) {
                for (int y = 0; y < WorldEditorPane.GRID_SIZE; y++) {
                    for (int d = 0; d < WorldEditorPane.SOIL_DEPTH; d++) {
                        pane.humidityGrid[x][y][d] = Math.max(0.02f, pane.humidityGrid[x][y][d] * 0.25f);
                        pane.tempGrid[x][y][d] = Math.min(45.0f, pane.tempGrid[x][y][d] + 8.0f);
                    }
                }
            }
        }
        pane.repaintAllViews();
    }

    public static Terrarium exportToTerrarium(WorldEditorPane pane) {
        int w = 64, h = 64, d = 32;
        Terrarium terrarium = new Terrarium(w, h, d);
        boolean hasRiver = pane.riverCheck != null && pane.riverCheck.isSelected() && pane.riverPath != null && !pane.riverPath.isEmpty();

        // Compute a smooth, continuous river water surface level across the river channel
        int riverWaterZ = d / 2;
        if (hasRiver) {
            double sumH = 0.0;
            int cnt = 0;
            for (int[] pt : pane.riverPath) {
                int rx = Math.max(0, Math.min(WorldEditorPane.GRID_SIZE - 1, pt[0]));
                int ry = Math.max(0, Math.min(WorldEditorPane.GRID_SIZE - 1, pt[1]));
                sumH += pane.heightGrid[rx][ry];
                cnt++;
            }
            if (cnt > 0) {
                riverWaterZ = Math.max(3, Math.min(d - 3, (int) Math.round((sumH / cnt) * (d - 1))));
            }
        }

        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                int gx = Math.max(0, Math.min(WorldEditorPane.GRID_SIZE - 1, (int) ((x / (double) w) * WorldEditorPane.GRID_SIZE)));
                int gy = Math.max(0, Math.min(WorldEditorPane.GRID_SIZE - 1, (int) ((y / (double) h) * WorldEditorPane.GRID_SIZE)));

                double hFrac = pane.heightGrid[gx][gy];
                int surfaceZ = Math.max(2, Math.min(d - 2, (int) Math.round(hFrac * (d - 1))));
                boolean isRiv = hasRiver && TerrainProceduralGenerator.isNearRiver(pane.riverPath, gx, gy, 2);
                int topZ = isRiv ? Math.max(surfaceZ, riverWaterZ) : surfaceZ;
                int riverBedZ = isRiv ? Math.max(2, riverWaterZ - 2) : surfaceZ;

                for (int z = 0; z < d; z++) {
                    if (z > topZ) continue;
                    int soilIdx = (int) Math.max(0, Math.min(WorldEditorPane.SOIL_DEPTH - 1, ((double) (topZ - z) / Math.max(1, topZ)) * (WorldEditorPane.SOIL_DEPTH - 1)));
                    byte soilMatId = pane.soilLayers[gx][gy][soilIdx];
                    boolean isVoid = pane.voidGrid[gx][gy][soilIdx] || pane.carvedVoxelGrid[gx][gy];

                    TerrariumCell.Material mat;
                    if (isRiv && z > riverBedZ && z <= riverWaterZ) {
                        mat = TerrariumCell.Material.WATER;
                    } else if (isVoid && !isRiv) {
                        mat = TerrariumCell.Material.CAVITY;
                    } else {
                        mat = switch (soilMatId) {
                            case 1 -> TerrariumCell.Material.SAND;
                            case 2 -> TerrariumCell.Material.CLAY;
                            case 3 -> TerrariumCell.Material.ROCK;
                            case 4 -> TerrariumCell.Material.GRAVEL;
                            case 5 -> TerrariumCell.Material.SILT;
                            case 6 -> TerrariumCell.Material.PEAT;
                            case 7 -> TerrariumCell.Material.ROCK;
                            case 8 -> TerrariumCell.Material.ORGANIC;
                            default -> TerrariumCell.Material.EARTH;
                        };
                    }

                    float hum = (mat == TerrariumCell.Material.WATER) ? 100.0f : pane.humidityGrid[gx][gy][soilIdx] * 100.0f;
                    float temp = pane.tempGrid[gx][gy][soilIdx] > 0 ? pane.tempGrid[gx][gy][soilIdx] : 18.0f;
                    terrarium.setCell(new TerrariumCell(x, y, z, mat, new float[TerrariumCell.PHEROMONE_TYPES], temp, hum));
                }
            }
        }
        return terrarium;
    }

    /**
     * Synchronizes {@link WorldEditorPane}'s 2.5D JavaFX scientific grids ({@code heightGrid},
     * {@code soilLayers}, {@code humidityGrid}, {@code tempGrid}, {@code voidGrid}) from a live
     * {@link Terrarium} so Scientific mode always displays the exact active simulation terrain.
     *
     * @param pane target world editor / simulation viewer pane
     * @param terrarium source terrarium from the active simulation
     */
    public static void importFromTerrarium(WorldEditorPane pane, Terrarium terrarium) {
        if (pane == null || terrarium == null) return;
        int tW = Math.max(1, terrarium.getWidth());
        int tH = Math.max(1, terrarium.getHeight());
        int tD = Math.max(2, terrarium.getDepth());

        for (int gx = 0; gx < WorldEditorPane.GRID_SIZE; gx++) {
            int tx = Math.min(tW - 1, (int) ((gx / (double) WorldEditorPane.GRID_SIZE) * tW));
            for (int gy = 0; gy < WorldEditorPane.GRID_SIZE; gy++) {
                int ty = Math.min(tH - 1, (int) ((gy / (double) WorldEditorPane.GRID_SIZE) * tH));
                float surfElev = terrarium.getSurfaceElevation(tx, ty);
                pane.heightGrid[gx][gy] = Math.max(0.05, Math.min(0.95, surfElev / (double) (tD - 1)));
                int surfZ = Math.max(1, Math.min(tD - 1, Math.round(surfElev)));
                for (int d = 0; d < WorldEditorPane.SOIL_DEPTH; d++) {
                    int tz = Math.max(0, Math.min(tD - 1, surfZ - (int) Math.round((d / (double) Math.max(1, WorldEditorPane.SOIL_DEPTH - 1)) * surfZ)));
                    TerrariumCell cell = terrarium.getCell(tx, ty, tz);
                    if (cell != null) {
                        pane.humidityGrid[gx][gy][d] = Math.max(0.0f, Math.min(1.0f, cell.humidity() > 1.0f ? cell.humidity() / 100.0f : cell.humidity()));
                        pane.tempGrid[gx][gy][d] = cell.temperature();
                        pane.voidGrid[gx][gy][d] = (cell.material() == TerrariumCell.Material.CAVITY || cell.material() == TerrariumCell.Material.CHAMBER);
                        pane.soilLayers[gx][gy][d] = switch (cell.material()) {
                            case SAND -> 1;
                            case CLAY -> 2;
                            case ROCK -> 3;
                            case GRAVEL -> 4;
                            case SILT -> 5;
                            case PEAT -> 6;
                            case ORGANIC, LEAF_LITTER -> 8;
                            default -> 0;
                        };
                    }
                }
            }
        }
    }
}
