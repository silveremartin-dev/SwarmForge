package org.swarmforge.core.structure;

import org.swarmforge.core.simulation.TunnelNetwork;
import org.swarmforge.core.structure.physics.NestVoxelGrid;
import org.swarmforge.core.structure.physics.VoxelMaterial;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Canonical aggregate root for a colony's physical nest architecture.
 *
 * <p>Unifies semantic nest topology ({@link Chamber}s and {@link Tunnel}s with Morton 3D spatial indexing)
 * with its 3D physical {@link NestVoxelGrid} (ventilation, overburden stability, thermal/CO2 fields,
 * propolis coatings, and fungal spore loads) as a single synchronized source of truth.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant (Google DeepMind)
 */
public class Nest implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final List<Chamber> chambers = new CopyOnWriteArrayList<>();
    private final List<Tunnel> tunnels = new CopyOnWriteArrayList<>();
    private transient NestVoxelGrid voxelGrid;
    private float originX;
    private float originY;
    private float originSurfaceZ;

    public Nest() {
        this(null, 0.0f, 0.0f, 0.0f);
    }

    public Nest(NestVoxelGrid voxelGrid, float originX, float originY, float originSurfaceZ) {
        this.voxelGrid = voxelGrid;
        this.originX = originX;
        this.originY = originY;
        this.originSurfaceZ = originSurfaceZ;
    }

    public NestVoxelGrid getVoxelGrid() {
        return voxelGrid;
    }

    public void setVoxelGrid(NestVoxelGrid voxelGrid) {
        this.voxelGrid = voxelGrid;
        if (this.voxelGrid != null) {
            for (Chamber c : chambers) {
                carveChamberIntoVoxels(c);
            }
        }
    }

    public void setOrigin(float x, float y, float surfaceZ) {
        this.originX = x;
        this.originY = y;
        this.originSurfaceZ = surfaceZ;
    }

    /**
     * Synchronizes excavated tunnel geometry into the attached 3D physics voxel grid.
     *
     * @param network Canonical tunnel network for the colony.
     */
    public void syncVoxelGeometry(TunnelNetwork network) {
        if (voxelGrid != null && network != null) {
            voxelGrid.syncFromTunnelNetwork(network, originX, originY, originSurfaceZ);
        }
    }

    /**
     * Calculates 3D Morton Code (Z-order curve) for spatial indexing.
     */
    public static long morton3D(int x, int y, int z) {
        return org.swarmforge.core.spatial.Morton3D.encode(
                Math.max(0, x),
                Math.max(0, y),
                Math.max(0, Math.abs(z))
        );
    }

    public static long morton3D(float x, float y, float z) {
        return morton3D(Math.round(x), Math.round(y), Math.round(z));
    }

    public void clear() {
        chambers.clear();
        tunnels.clear();
    }

    public void addChamber(Chamber chamber) {
        if (chamber == null) return;
        chambers.add(chamber);
        sortChambersByMorton();
        carveChamberIntoVoxels(chamber);
    }

    private void carveChamberIntoVoxels(Chamber chamber) {
        if (voxelGrid == null || chamber == null) return;
        int lx = Math.round(chamber.getX() - originX) + (voxelGrid.getWidth() / 2);
        int lz = Math.round(chamber.getY() - originY) + (voxelGrid.getDepth() / 2);
        int depthBelow = Math.max(0, Math.round(originSurfaceZ - chamber.getZ()));
        int ly = Math.max(0, Math.min(voxelGrid.getHeight() - 1, (voxelGrid.getHeight() - 2) - depthBelow));
        int rad = Math.max(1, Math.min(2, (int) Math.round(Math.cbrt(Math.max(1.0f, chamber.getCapacity()) / 20.0f))));
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -rad; dy <= rad; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    voxelGrid.setMaterial(lx + dx, ly + dy, lz + dz, VoxelMaterial.AIR);
                }
            }
        }
    }

    public void addTunnel(Tunnel tunnel) {
        if (tunnel == null) return;
        tunnels.add(tunnel);
    }

    public List<Chamber> getChambers() {
        return chambers;
    }

    public List<Tunnel> getTunnels() {
        return tunnels;
    }

    public Chamber findChamberById(String id) {
        if (id == null) return null;
        for (Chamber c : chambers) {
            if (id.equalsIgnoreCase(c.getId())) return c;
        }
        return null;
    }

    public List<Chamber> getChambersOfType(Chamber.Type type) {
        List<Chamber> result = new ArrayList<>();
        for (Chamber c : chambers) {
            if (c.getType() == type) {
                result.add(c);
            }
        }
        return result;
    }

    public Chamber findNearestChamberOfType(Chamber.Type type, float x, float y, float z) {
        Chamber nearest = null;
        float minDistSq = Float.MAX_VALUE;

        for (Chamber c : chambers) {
            if (c.getType() == type) {
                float dx = c.getX() - x;
                float dy = c.getY() - y;
                float dz = c.getZ() - z;
                float distSq = dx * dx + dy * dy + dz * dz;
                if (distSq < minDistSq) {
                    minDistSq = distSq;
                    nearest = c;
                }
            }
        }
        return nearest;
    }

    public Chamber findNearestChamber(float x, float y, float z) {
        Chamber nearest = null;
        float minDistSq = Float.MAX_VALUE;

        for (Chamber c : chambers) {
            float dx = c.getX() - x;
            float dy = c.getY() - y;
            float dz = c.getZ() - z;
            float distSq = dx * dx + dy * dy + dz * dz;
            if (distSq < minDistSq) {
                minDistSq = distSq;
                nearest = c;
            }
        }
        return nearest;
    }

    public List<Chamber> findChambersInRadius(float x, float y, float z, float radius) {
        float rSq = radius * radius;
        List<Chamber> result = new ArrayList<>();
        for (Chamber c : chambers) {
            float dx = c.getX() - x;
            float dy = c.getY() - y;
            float dz = c.getZ() - z;
            if (dx * dx + dy * dy + dz * dz <= rSq) {
                result.add(c);
            }
        }
        return result;
    }

    private synchronized void sortChambersByMorton() {
        if (chambers.size() > 1) {
            chambers.sort(Comparator.comparingLong(c -> morton3D(c.getX(), c.getY(), c.getZ())));
        }
    }
}
