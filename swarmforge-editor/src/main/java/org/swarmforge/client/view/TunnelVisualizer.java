package org.swarmforge.client.view;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Sphere;
import org.swarmforge.client.ui.WorldEditorPane.RenderMode;
import org.swarmforge.core.simulation.TunnelNetwork;
import org.swarmforge.core.simulation.TunnelNetwork.TunnelEdge;
import org.swarmforge.core.simulation.TunnelNetwork.TunnelNode;

import java.util.HashMap;
import java.util.Map;

/**
 * Multi-mode visualizer for the underground tunnel network:
 * - REALISTIC: Organic lenticular ellipsoidal chambers under lithostatic soil pressure & textured galleries
 * - SCIENTIFIC: Metric volumetric nodes with functional chamber markers, exact diameter calibration & pipe gauges
 * - GAMIFIED: Cubic Minecraft voxel blocks and square corridor shafts
 */
public class TunnelVisualizer {

    private final AssetManager assetManager;
    private final Node rootNode;
    private final Map<java.util.UUID, Geometry> nodeGeometries = new HashMap<>();
    private final java.util.Set<String> edgeKeys = new java.util.HashSet<>();
    private org.swarmforge.core.domain.Terrarium terrarium;
    private RenderMode currentRenderMode = RenderMode.REALISTIC;

    public TunnelVisualizer(AssetManager assetManager) {
        this.assetManager = assetManager;
        this.rootNode = new Node("TunnelNetwork");
    }

    public void setTerrarium(org.swarmforge.core.domain.Terrarium terrarium) {
        if (this.terrarium != terrarium) {
            this.terrarium = terrarium;
            rootNode.detachAllChildren();
            nodeGeometries.clear();
            edgeKeys.clear();
        }
    }

    public void setRenderMode(RenderMode mode) {
        if (this.currentRenderMode != mode) {
            this.currentRenderMode = mode;
            rootNode.detachAllChildren();
            nodeGeometries.clear();
            edgeKeys.clear();
        }
    }

    public Node getRootNode() {
        return rootNode;
    }

    public void update(TunnelNetwork network) {
        if (network == null)
            return;

        for (TunnelNode node : network.getNodes()) {
            if (!nodeGeometries.containsKey(node.id())) {
                Geometry geom = createNodeGeometry(node);
                rootNode.attachChild(geom);
                nodeGeometries.put(node.id(), geom);
            }
        }

        // Edges (draw as connected cylinders or voxel shafts following curved path points if present)
        for (TunnelEdge edge : network.getEdges()) {
            String edgeName = "Edge_" + edge.fromNode() + "_" + edge.toNode();
            if (!edgeKeys.contains(edgeName)) {
                TunnelNode n1 = network.getNode(edge.fromNode());
                TunnelNode n2 = network.getNode(edge.toNode());
                if (n1 != null && n2 != null) {
                    attachEdgeGeometry(n1, n2, edge, edgeName);
                    edgeKeys.add(edgeName);
                }
            }
        }
    }

    private float terrainSideMeters = 10.0f; // Default terrain side length in meters
    private int gridWidth = 64; // Default 3D scene grid dimension

    public void setTerrainDimensions(float terrainSideMeters, int gridWidth) {
        if (terrainSideMeters > 0) this.terrainSideMeters = terrainSideMeters;
        if (gridWidth > 0) this.gridWidth = gridWidth;
    }

    private final java.util.Map<String, Material> nodeMaterialCache = new java.util.HashMap<>();
    private final Sphere sharedChamberSphere = new Sphere(14, 14, 1.0f);
    private final Box sharedHiddenTunnelBox = new Box(0.001f, 0.001f, 0.001f);

    private Geometry createNodeGeometry(TunnelNode node) {
        float mmPerWorldUnit = (terrainSideMeters * 1000.0f) / Math.max(1, gridWidth);

        // Biological chamber radii calibrated in mm to real-world nest architectures
        float radiusMm = switch (node.type()) {
            case QUEEN_CHAMBER -> 24.0f; // 48 mm royal chamber
            case FUNGUS_GARDEN -> 22.0f; // 44 mm fungus vault
            case HIBERNATION -> 18.0f;
            case BROOD_CHAMBER, FOOD_STORAGE, LEAF_CACHE -> 16.0f; // 32 mm brood/granary chamber
            case ENTRANCE -> 9.0f; // 18 mm entrance vestibule
            default -> 8.0f;
        };
        float bioRadius = radiusMm / mmPerWorldUnit;
        // Clamp any oversized architect radii so chambers never inflate into giant surface clouds
        float maxRadius = Math.max(bioRadius * 1.8f, 0.30f);
        float rx = (node.radiusX() > 0.01f) ? Math.min(node.radiusX(), maxRadius) : bioRadius;
        float ry = (node.radiusY() > 0.01f) ? Math.min(node.radiusY(), maxRadius) : bioRadius;
        float rz = (node.radiusZ() > 0.01f) ? Math.min(node.radiusZ(), maxRadius * 0.65f) : bioRadius * 0.60f;

        Geometry geom;
        if (currentRenderMode == RenderMode.GAMIFIED) {
            Box box = new Box(rx, rz, ry);
            geom = new Geometry("Node_" + node.id(), box);
        } else {
            if (node.type() == TunnelNetwork.ChamberType.TUNNEL) {
                geom = new Geometry("Node_" + node.id(), sharedHiddenTunnelBox);
                geom.setCullHint(com.jme3.scene.Spatial.CullHint.Always);
            } else {
                geom = new Geometry("Node_" + node.id(), sharedChamberSphere);
                geom.setLocalScale(rx, rz, ry);
            }
        }

        float posY = resolveNodeElevation(node, rz);
        geom.setLocalTranslation(node.x(), posY, node.y());
        geom.setUserData("ChamberID", node.id().toString());
        geom.setUserData("ChamberType", node.type().name());

        String matKey = currentRenderMode.name() + "_" + node.type().name();
        Material mat = nodeMaterialCache.computeIfAbsent(matKey, k -> {
            Material m = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
            m.setBoolean("UseMaterialColors", true);
            ColorRGBA col = getNodeColor(node.type());
            m.setColor("Diffuse", col);
            m.setColor("Ambient", col.mult(0.55f));
            if (currentRenderMode == RenderMode.REALISTIC) {
                m.setColor("Specular", new ColorRGBA(0.28f, 0.22f, 0.16f, 1.0f));
                m.setFloat("Shininess", 16.0f);
            }
            return m;
        });

        geom.setMaterial(mat);
        return geom;
    }

    private float resolveNodeElevation(TunnelNode node, float halfHeight) {
        float surfaceY = terrarium != null ? terrarium.getSurfaceElevation(node.x(), node.y()) : 0f;
        float posY = (node.z() < 0f) ? (surfaceY + node.z()) : node.z();
        if (terrarium != null && node.type() != TunnelNetwork.ChamberType.ENTRANCE) {
            posY = Math.min(surfaceY - Math.max(0.15f, halfHeight), posY);
        } else if (terrarium != null) {
            posY = Math.min(surfaceY - 0.04f, posY);
        }
        return Math.max(0.2f, posY);
    }

    private float customGalleryDiameterMm = -1.0f;

    public void setCustomGalleryDiameterMm(float customGalleryDiameterMm) {
        this.customGalleryDiameterMm = customGalleryDiameterMm;
    }

    private void attachEdgeGeometry(TunnelNode n1, TunnelNode n2, TunnelEdge edge, String baseName) {
        Vector3f pStart = new Vector3f(n1.x(), resolveNodeElevation(n1, 0.12f), n1.y());
        Vector3f pEnd = new Vector3f(n2.x(), resolveNodeElevation(n2, 0.12f), n2.y());

        java.util.List<float[]> pts = edge.pathPoints();
        if (pts != null && pts.size() >= 2) {
            Vector3f prev = pStart;
            for (int i = 1; i < pts.size() - 1; i++) {
                float[] pt = pts.get(i);
                float surf = terrarium != null ? terrarium.getSurfaceElevation(pt[0], pt[1]) : 0f;
                float py = (pt[2] < 0f) ? (surf + pt[2]) : pt[2];
                if (terrarium != null) py = Math.min(surf - 0.10f, py);
                Vector3f curr = new Vector3f(pt[0], Math.max(0.2f, py), pt[1]);
                rootNode.attachChild(createSegmentGeometry(prev, curr, baseName + "_s" + i));
                prev = curr;
            }
            rootNode.attachChild(createSegmentGeometry(prev, pEnd, baseName + "_end"));
        } else {
            rootNode.attachChild(createSegmentGeometry(pStart, pEnd, baseName));
        }
    }

    private Geometry createSegmentGeometry(Vector3f p1, Vector3f p2, String name) {
        Vector3f diff = p2.subtract(p1);
        float len = diff.length();

        float mmPerWorldUnit = (terrainSideMeters * 1000.0f) / Math.max(1, gridWidth);
        float galleryDiameterMm = customGalleryDiameterMm > 0 ? customGalleryDiameterMm : 8.0f;
        float galleryRadius3D = (galleryDiameterMm * 0.5f) / mmPerWorldUnit;

        Geometry geom;
        if (currentRenderMode == RenderMode.GAMIFIED) {
            Box box = new Box(galleryRadius3D, galleryRadius3D, Math.max(0.01f, len * 0.5f));
            geom = new Geometry(name, box);
        } else {
            Cylinder shape = new Cylinder(8, 12, galleryRadius3D, Math.max(0.01f, len), true);
            geom = new Geometry(name, shape);
        }

        // Position at exact midpoint and orient via Quaternion.lookAt(dir, up)
        // (Avoids Spatial.lookAt(p2, up) which wrongly uses worldTranslation=(0,0,0) prior to scene attach)
        geom.setLocalTranslation(p1.add(diff.mult(0.5f)));
        if (len > 0.001f) {
            Vector3f dir = diff.normalize();
            Vector3f up = Math.abs(dir.y) > 0.95f ? Vector3f.UNIT_X : Vector3f.UNIT_Y;
            Quaternion rot = new Quaternion();
            rot.lookAt(dir, up);
            geom.setLocalRotation(rot);
        }

        Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        ColorRGBA col = new ColorRGBA(0.48f, 0.32f, 0.20f, 1.0f);
        mat.setColor("Diffuse", col);
        mat.setColor("Ambient", col.mult(0.55f));
        if (currentRenderMode == RenderMode.REALISTIC) {
            mat.setColor("Specular", new ColorRGBA(0.32f, 0.25f, 0.18f, 1.0f));
            mat.setFloat("Shininess", 12.0f);
        }
        geom.setMaterial(mat);
        return geom;
    }

    private ColorRGBA getNodeColor(TunnelNetwork.ChamberType type) {
        if (currentRenderMode == RenderMode.REALISTIC) {
            return switch (type) {
                case QUEEN_CHAMBER -> new ColorRGBA(0.52f, 0.38f, 0.28f, 1.0f);
                case BROOD_CHAMBER -> new ColorRGBA(0.56f, 0.44f, 0.34f, 1.0f);
                case FOOD_STORAGE, LEAF_CACHE -> new ColorRGBA(0.48f, 0.40f, 0.26f, 1.0f);
                case FUNGUS_GARDEN -> new ColorRGBA(0.45f, 0.35f, 0.38f, 1.0f);
                case HIBERNATION -> new ColorRGBA(0.38f, 0.32f, 0.28f, 1.0f);
                case WASTE_DUMP -> new ColorRGBA(0.28f, 0.22f, 0.16f, 1.0f);
                case ENTRANCE -> new ColorRGBA(0.42f, 0.32f, 0.22f, 1.0f);
                default -> new ColorRGBA(0.40f, 0.30f, 0.20f, 1.0f);
            };
        }
        return switch (type) {
            case QUEEN_CHAMBER -> ColorRGBA.Magenta;
            case BROOD_CHAMBER -> new ColorRGBA(0.95f, 0.92f, 0.85f, 1.0f);
            case FOOD_STORAGE, LEAF_CACHE -> ColorRGBA.Green;
            case FUNGUS_GARDEN -> new ColorRGBA(0.66f, 0.33f, 0.97f, 1.0f);
            case HIBERNATION -> ColorRGBA.Cyan;
            case WASTE_DUMP -> ColorRGBA.DarkGray;
            case ENTRANCE -> ColorRGBA.Yellow;
            default -> ColorRGBA.Brown;
        };
    }
}
