/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.view;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.scene.shape.Sphere;
import com.jme3.util.BufferUtils;
import org.swarmforge.core.domain.Individual;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * High-fidelity biological 3D insect visualizer for JMonkeyEngine.
 * Generates smooth anatomical insect meshes (tagmata: head cranium, compound eyes,
 * articulated antennae, mandibles, alitrunk, petiole scale, segmented gaster,
 * and 6 slender articulated legs) and distinct immature stages (translucent egg, C-shaped segmented larva, exarate pupa).
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class InsectVisualizer {

    private final AssetManager assetManager;
    private final Map<Individual.Caste, Mesh> meshCache = new EnumMap<>(Individual.Caste.class);
    private final Map<Individual.Caste, Material> matCache = new EnumMap<>(Individual.Caste.class);
    private final Map<Individual.LifeStage, Mesh> immatureMeshCache = new EnumMap<>(Individual.LifeStage.class);
    private final Map<Individual.LifeStage, Material> immatureMatCache = new EnumMap<>(Individual.LifeStage.class);
    private float visualScaleMultiplier = 1.0f;

    public void setVisualScaleMultiplier(float visualScaleMultiplier) {
        this.visualScaleMultiplier = visualScaleMultiplier;
    }

    public float getVisualScaleMultiplier() {
        return visualScaleMultiplier;
    }

    public InsectVisualizer(AssetManager assetManager) {
        this.assetManager = assetManager;
        precomputeMeshes();
    }

    private void precomputeMeshes() {
        for (Individual.Caste caste : Individual.Caste.values()) {
            meshCache.put(caste, createInsectMesh(caste));

            Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
            mat.setBoolean("UseMaterialColors", true);
            mat.setBoolean("UseInstancing", true);
            ColorRGBA color = getColor(caste);
            mat.setColor("Diffuse", color);
            mat.setColor("Ambient", color.mult(0.6f));
            mat.setColor("Specular", new ColorRGBA(0.45f, 0.45f, 0.45f, 1.0f));
            mat.setFloat("Shininess", 32f);
            matCache.put(caste, mat);
        }
    }

    public Material getMaterial(Individual.Caste caste) {
        return matCache.get(caste);
    }

    public Mesh createInsectMesh(Individual.Caste caste) {
        return createOrganismMesh(caste, null);
    }


    public ColorRGBA getColor(Individual.Caste caste) {
        switch (caste) {
            case QUEEN:
                return new ColorRGBA(0.35f, 0.12f, 0.08f, 1.0f); // Deep glossy mahogany queen
            case SOLDIER:
                return new ColorRGBA(0.18f, 0.14f, 0.12f, 1.0f); // Dark chitinous major
            case MALE:
                return new ColorRGBA(0.12f, 0.14f, 0.22f, 1.0f); // Indigo-black alate male
            default:
                return new ColorRGBA(0.48f, 0.26f, 0.14f, 1.0f); // Amber-brown worker
        }
    }

    public Geometry createImmatureGeometry(Individual.LifeStage stage) {
        Individual.LifeStage key = (stage == Individual.LifeStage.EGG || stage == Individual.LifeStage.LARVA)
                ? stage : Individual.LifeStage.PUPA;
        Mesh cachedMesh = immatureMeshCache.get(key);
        Material cachedMat = immatureMatCache.get(key);
        if (cachedMesh != null && cachedMat != null) {
            Geometry geom = new Geometry("Immature_" + key.name(), cachedMesh);
            geom.setMaterial(cachedMat);
            return geom;
        }

        if (key == Individual.LifeStage.EGG) {
            List<Vector3f> pos = new ArrayList<>();
            List<Vector3f> norm = new ArrayList<>();
            List<Integer> idx = new ArrayList<>();
            addEllipsoid(pos, norm, idx, 0, Vector3f.ZERO, 0.26f, 0.26f, 0.50f, 12, 12);
            Mesh mesh = new Mesh();
            mesh.setBuffer(Type.Position, 3, BufferUtils.createFloatBuffer(pos.toArray(new Vector3f[0])));
            mesh.setBuffer(Type.Normal, 3, BufferUtils.createFloatBuffer(norm.toArray(new Vector3f[0])));
            mesh.setBuffer(Type.Index, 1, BufferUtils.createIntBuffer(idx.stream().mapToInt(i -> i).toArray()));
            mesh.updateBound();
            Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
            mat.setBoolean("UseMaterialColors", true);
            mat.setBoolean("UseInstancing", true);
            mat.setColor("Diffuse", new ColorRGBA(0.96f, 0.96f, 0.90f, 0.88f));
            mat.setColor("Ambient", new ColorRGBA(0.85f, 0.85f, 0.78f, 0.90f));
            mat.setColor("Specular", new ColorRGBA(0.60f, 0.60f, 0.60f, 1.0f));
            mat.setFloat("Shininess", 48.0f);
            immatureMeshCache.put(key, mesh);
            immatureMatCache.put(key, mat);
            Geometry geom = new Geometry("Immature_EGG", mesh);
            geom.setMaterial(mat);
            return geom;
        } else if (key == Individual.LifeStage.LARVA) {
            List<Vector3f> pos = new ArrayList<>();
            List<Vector3f> norm = new ArrayList<>();
            List<Integer> idx = new ArrayList<>();
            int offset = 0;

            int segments = 5;
            for (int s = 0; s < segments; s++) {
                float t = s / (float) (segments - 1);
                float angle = t * FastMath.PI * 0.75f;
                float rx = FastMath.cos(angle) * 0.16f - 0.08f;
                float ry = FastMath.sin(angle) * 0.16f + 0.08f;
                float radius = 0.08f + FastMath.sin(t * FastMath.PI) * 0.06f;
                offset = addEllipsoid(pos, norm, idx, offset, new Vector3f(0, ry, rx), radius, radius, radius, 8, 8);
            }
            addEllipsoid(pos, norm, idx, offset, new Vector3f(0, 0.08f, 0.12f), 0.06f, 0.06f, 0.06f, 8, 8);

            Mesh mesh = new Mesh();
            mesh.setBuffer(Type.Position, 3, BufferUtils.createFloatBuffer(pos.toArray(new Vector3f[0])));
            mesh.setBuffer(Type.Normal, 3, BufferUtils.createFloatBuffer(norm.toArray(new Vector3f[0])));
            mesh.setBuffer(Type.Index, 1, BufferUtils.createIntBuffer(idx.stream().mapToInt(i -> i).toArray()));
            mesh.updateBound();

            Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
            mat.setBoolean("UseMaterialColors", true);
            mat.setBoolean("UseInstancing", true);
            mat.setColor("Diffuse", new ColorRGBA(0.92f, 0.90f, 0.78f, 0.92f));
            mat.setColor("Ambient", new ColorRGBA(0.80f, 0.78f, 0.65f, 0.92f));
            mat.setColor("Specular", new ColorRGBA(0.40f, 0.40f, 0.35f, 1.0f));
            mat.setFloat("Shininess", 24.0f);
            immatureMeshCache.put(key, mesh);
            immatureMatCache.put(key, mat);
            Geometry geom = new Geometry("Immature_LARVA", mesh);
            geom.setMaterial(mat);
            return geom;
        } else {
            List<Vector3f> pos = new ArrayList<>();
            List<Vector3f> norm = new ArrayList<>();
            List<Integer> idx = new ArrayList<>();
            addEllipsoid(pos, norm, idx, 0, Vector3f.ZERO, 0.25f, 0.24f, 0.50f, 12, 12);
            Mesh mesh = new Mesh();
            mesh.setBuffer(Type.Position, 3, BufferUtils.createFloatBuffer(pos.toArray(new Vector3f[0])));
            mesh.setBuffer(Type.Normal, 3, BufferUtils.createFloatBuffer(norm.toArray(new Vector3f[0])));
            mesh.setBuffer(Type.Index, 1, BufferUtils.createIntBuffer(idx.stream().mapToInt(i -> i).toArray()));
            mesh.updateBound();
            Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
            mat.setBoolean("UseMaterialColors", true);
            mat.setBoolean("UseInstancing", true);
            mat.setColor("Diffuse", new ColorRGBA(0.86f, 0.78f, 0.58f, 1.0f));
            mat.setColor("Ambient", new ColorRGBA(0.70f, 0.62f, 0.44f, 1.0f));
            mat.setColor("Specular", new ColorRGBA(0.35f, 0.35f, 0.30f, 1.0f));
            mat.setFloat("Shininess", 16.0f);
            immatureMeshCache.put(key, mesh);
            immatureMatCache.put(key, mat);
            Geometry geom = new Geometry("Immature_PUPA", mesh);
            geom.setMaterial(mat);
            return geom;
        }
    }

    public Geometry createInsectGeometry(Individual.Caste caste, Individual.LifeStage stage) {
        return createOrganismGeometry(caste, stage, null);
    }

    public Geometry createInsectGeometry(Individual.Caste caste) {
        return createInsectGeometry(caste, Individual.LifeStage.ADULT);
    }

    public Geometry createOrganismGeometry(Individual.Caste caste, Individual.LifeStage stage, org.swarmforge.core.species.Species species) {
        if (stage != Individual.LifeStage.ADULT) {
            return createImmatureGeometry(stage);
        }

        Mesh mesh = getOrCreateSpeciesMesh(caste, species);
        Geometry geom = new Geometry("Organism_" + (species != null ? species.getCommonName() : "Insect") + "_" + caste, mesh);
        Material mat = getOrCreateSpeciesMaterial(caste, species);
        geom.setMaterial(mat);
        return geom;
    }


    private final Map<String, Mesh> speciesMeshCache = new HashMap<>();
    private final Map<String, Material> speciesMatCache = new HashMap<>();

    private Mesh getOrCreateSpeciesMesh(Individual.Caste caste, org.swarmforge.core.species.Species species) {
        String key = (species != null ? species.getInsectOrder().name() : "ANT") + "_" + caste.name();
        if (speciesMeshCache.containsKey(key)) {
            return speciesMeshCache.get(key);
        }

        Mesh mesh = createOrganismMesh(caste, species);
        speciesMeshCache.put(key, mesh);
        return mesh;
    }

    private Material getOrCreateSpeciesMaterial(Individual.Caste caste, org.swarmforge.core.species.Species species) {
        String key = (species != null ? species.getInsectOrder().name() : "ANT") + "_" + caste.name();
        if (speciesMatCache.containsKey(key)) {
            return speciesMatCache.get(key);
        }

        Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setBoolean("UseInstancing", true);
        ColorRGBA color = getSpeciesColor(caste, species);
        mat.setColor("Diffuse", color);
        mat.setColor("Ambient", color.mult(0.6f));
        mat.setColor("Specular", new ColorRGBA(0.40f, 0.40f, 0.40f, 1.0f));
        mat.setFloat("Shininess", 28f);
        speciesMatCache.put(key, mat);
        return mat;
    }

    private ColorRGBA getSpeciesColor(Individual.Caste caste, org.swarmforge.core.species.Species species) {
        org.swarmforge.core.species.Species.InsectOrder order = species != null ? species.getInsectOrder() : org.swarmforge.core.species.Species.InsectOrder.ANT;
        if (order == org.swarmforge.core.species.Species.InsectOrder.BEE) {
            return (caste == Individual.Caste.QUEEN) ? new ColorRGBA(0.85f, 0.55f, 0.15f, 1.0f) : new ColorRGBA(0.92f, 0.72f, 0.12f, 1.0f);
        } else if (order == org.swarmforge.core.species.Species.InsectOrder.WASP) {
            return new ColorRGBA(0.95f, 0.85f, 0.10f, 1.0f);
        } else if (order == org.swarmforge.core.species.Species.InsectOrder.TERMITE) {
            return (caste == Individual.Caste.SOLDIER) ? new ColorRGBA(0.65f, 0.40f, 0.20f, 1.0f) : new ColorRGBA(0.92f, 0.90f, 0.80f, 1.0f);
        }
        return getColor(caste);
    }

    public Mesh createOrganismMesh(Individual.Caste caste, org.swarmforge.core.species.Species species) {
        List<Vector3f> pos = new ArrayList<>();
        List<Vector3f> norm = new ArrayList<>();
        List<Integer> idx = new ArrayList<>();
        int offset = 0;

        float scale = getScale(caste, species);
        org.swarmforge.core.species.Species.InsectOrder order = species != null ? species.getInsectOrder() : org.swarmforge.core.species.Species.InsectOrder.ANT;

        if (order == org.swarmforge.core.species.Species.InsectOrder.BEE) {
            // Bee Morphology: Plump hirsute thorax, ovate striped abdomen, wide wings
            offset = addEllipsoid(pos, norm, idx, offset, new Vector3f(0, 0.16f * scale, 0), 0.18f * scale, 0.16f * scale, 0.18f * scale, 10, 10);
            offset = addEllipsoid(pos, norm, idx, offset, new Vector3f(0, 0.16f * scale, 0.24f * scale), 0.13f * scale, 0.13f * scale, 0.13f * scale, 10, 10);
            offset = addEllipsoid(pos, norm, idx, offset, new Vector3f(0, 0.18f * scale, -0.32f * scale), 0.22f * scale, 0.20f * scale, 0.28f * scale, 10, 10);
            // Wings
            offset = addBox(pos, norm, idx, offset, new Vector3f(0.24f * scale, 0.28f * scale, -0.05f * scale), new Vector3f(0.24f * scale, 0.01f, 0.14f * scale));
            offset = addBox(pos, norm, idx, offset, new Vector3f(-0.24f * scale, 0.28f * scale, -0.05f * scale), new Vector3f(0.24f * scale, 0.01f, 0.14f * scale));
        } else if (order == org.swarmforge.core.species.Species.InsectOrder.WASP) {
            // Wasp Morphology: Slender waist (petiole), pointed abdomen with sting, elongated wings
            offset = addEllipsoid(pos, norm, idx, offset, new Vector3f(0, 0.14f * scale, 0), 0.13f * scale, 0.12f * scale, 0.16f * scale, 10, 10);
            offset = addEllipsoid(pos, norm, idx, offset, new Vector3f(0, 0.14f * scale, -0.14f * scale), 0.04f * scale, 0.04f * scale, 0.08f * scale, 8, 8);
            offset = addEllipsoid(pos, norm, idx, offset, new Vector3f(0, 0.16f * scale, 0.22f * scale), 0.11f * scale, 0.11f * scale, 0.11f * scale, 10, 10);
            offset = addEllipsoid(pos, norm, idx, offset, new Vector3f(0, 0.16f * scale, -0.36f * scale), 0.15f * scale, 0.14f * scale, 0.28f * scale, 10, 10);
            // Wings
            offset = addBox(pos, norm, idx, offset, new Vector3f(0.26f * scale, 0.25f * scale, -0.05f * scale), new Vector3f(0.28f * scale, 0.01f, 0.10f * scale));
            offset = addBox(pos, norm, idx, offset, new Vector3f(-0.26f * scale, 0.25f * scale, -0.05f * scale), new Vector3f(0.28f * scale, 0.01f, 0.10f * scale));
        } else {
            // Formicidae (Ant) - Complete High-Fidelity Anatomical Morphology
            float headRx = 0.11f, headRy = 0.10f, headRz = 0.12f;
            float thoraxRx = 0.10f, thoraxRy = 0.10f, thoraxRz = 0.16f;
            float petioleR = 0.045f;
            float gasterRx = 0.15f, gasterRy = 0.14f, gasterRz = 0.24f;
            boolean isQueen = (caste == Individual.Caste.QUEEN);
            boolean isSoldier = (caste == Individual.Caste.SOLDIER);
            boolean isMale = (caste == Individual.Caste.MALE);

            if (isQueen) {
                // Normalized to ~1.0 unit total length so InsectScaleCalculator bodyLengthMm controls real size without double-scaling
                headRx = 0.10f; headRy = 0.09f; headRz = 0.10f;
                thoraxRx = 0.12f; thoraxRy = 0.11f; thoraxRz = 0.16f;
                petioleR = 0.045f;
                gasterRx = 0.18f; gasterRy = 0.17f; gasterRz = 0.28f;
            } else if (isSoldier) {
                headRx = 0.18f; headRy = 0.16f; headRz = 0.18f; // Hypertrophied macrocephalic cranium
                thoraxRx = 0.12f; thoraxRy = 0.11f; thoraxRz = 0.17f;
                petioleR = 0.055f;
                gasterRx = 0.16f; gasterRy = 0.15f; gasterRz = 0.25f;
            } else if (isMale) {
                headRx = 0.09f; headRy = 0.09f; headRz = 0.10f;
                thoraxRx = 0.12f; thoraxRy = 0.12f; thoraxRz = 0.16f;
                petioleR = 0.040f;
                gasterRx = 0.11f; gasterRy = 0.10f; gasterRz = 0.25f; // Slender gaster
            }

            // 1. Head Capsule (Ovate cranium with smooth organic curvature)
            Vector3f headCenter = new Vector3f(0, 0.15f * scale, 0.22f * scale);
            offset = addEllipsoid(pos, norm, idx, offset, headCenter, headRx * scale, headRy * scale, headRz * scale, 12, 12);

            // 2. Compound Eyes (Lateral hemispherical convexities)
            float eyeOffset = headRx * 0.85f * scale;
            offset = addEllipsoid(pos, norm, idx, offset, new Vector3f(eyeOffset, headCenter.y + 0.03f * scale, headCenter.z + 0.02f * scale),
                    0.032f * scale, 0.038f * scale, 0.042f * scale, 8, 8);
            offset = addEllipsoid(pos, norm, idx, offset, new Vector3f(-eyeOffset, headCenter.y + 0.03f * scale, headCenter.z + 0.02f * scale),
                    0.032f * scale, 0.038f * scale, 0.042f * scale, 8, 8);

            // 3. Mandibles (Curved articulated pincer jaws)
            float mandScale = isSoldier ? 1.6f : 1.0f;
            offset = addCurvedMandible(pos, norm, idx, offset, new Vector3f(0.045f * scale, headCenter.y - 0.02f * scale, headCenter.z + headRz * scale), true, scale * mandScale);
            offset = addCurvedMandible(pos, norm, idx, offset, new Vector3f(-0.045f * scale, headCenter.y - 0.02f * scale, headCenter.z + headRz * scale), false, scale * mandScale);

            // 4. Elbowed Antennae (Scape + Funiculus Flagellum)
            offset = addElbowedAntenna(pos, norm, idx, offset, new Vector3f(0.035f * scale, headCenter.y + 0.04f * scale, headCenter.z + 0.07f * scale), true, scale);
            offset = addElbowedAntenna(pos, norm, idx, offset, new Vector3f(-0.035f * scale, headCenter.y + 0.04f * scale, headCenter.z + 0.07f * scale), false, scale);

            // 5. Alitrunk / Mesosoma (Thorax with smooth dorsal curvature)
            Vector3f thoraxCenter = new Vector3f(0, 0.13f * scale, 0);
            offset = addEllipsoid(pos, norm, idx, offset, thoraxCenter, thoraxRx * scale, thoraxRy * scale, thoraxRz * scale, 12, 12);

            // 6. Petiole (Nodiform waist scale connecting thorax and gaster)
            Vector3f petioleCenter = new Vector3f(0, 0.12f * scale, -(thoraxRz + petioleR * 0.8f) * scale);
            offset = addEllipsoid(pos, norm, idx, offset, petioleCenter, petioleR * scale, petioleR * 1.25f * scale, petioleR * scale, 8, 8);

            // 7. Gaster (Abdomen with natural ventral droop and gastral segmentation)
            Vector3f gasterCenter = new Vector3f(0, 0.14f * scale, petioleCenter.z - (gasterRz * 0.9f) * scale);
            offset = addEllipsoid(pos, norm, idx, offset, gasterCenter, gasterRx * scale, gasterRy * scale, gasterRz * scale, 14, 14);

            // 8. Male/Queen Wings
            if (isMale || (isQueen && scale > 1.4f)) {
                offset = addBox(pos, norm, idx, offset, new Vector3f(0.18f * scale, 0.22f * scale, -0.08f * scale), new Vector3f(0.20f * scale, 0.005f, 0.16f * scale));
                offset = addBox(pos, norm, idx, offset, new Vector3f(-0.18f * scale, 0.22f * scale, -0.08f * scale), new Vector3f(0.20f * scale, 0.005f, 0.16f * scale));
            }
        }

        // 6 Slender Articulated Legs (Prothoracic, Mesothoracic, Metathoracic)
        // Prothoracic Legs (Forelegs - Angled Forward)
        offset = addArticulatedLeg(pos, norm, idx, offset, new Vector3f(0.08f * scale, 0.11f * scale, 0.09f * scale), 0.45f, scale, true);
        offset = addArticulatedLeg(pos, norm, idx, offset, new Vector3f(-0.08f * scale, 0.11f * scale, 0.09f * scale), 0.45f, scale, false);

        // Mesothoracic Legs (Middle legs - Lateral)
        offset = addArticulatedLeg(pos, norm, idx, offset, new Vector3f(0.09f * scale, 0.10f * scale, 0.0f), 0.0f, scale, true);
        offset = addArticulatedLeg(pos, norm, idx, offset, new Vector3f(-0.09f * scale, 0.10f * scale, 0.0f), 0.0f, scale, false);

        // Metathoracic Legs (Hindlegs - Elongated & Angled Rearward)
        offset = addArticulatedLeg(pos, norm, idx, offset, new Vector3f(0.08f * scale, 0.09f * scale, -0.08f * scale), -0.55f, scale * 1.15f, true);
        offset = addArticulatedLeg(pos, norm, idx, offset, new Vector3f(-0.08f * scale, 0.09f * scale, -0.08f * scale), -0.55f, scale * 1.15f, false);

        Mesh mesh = new Mesh();
        mesh.setBuffer(Type.Position, 3, BufferUtils.createFloatBuffer(pos.toArray(new Vector3f[0])));
        mesh.setBuffer(Type.Normal, 3, BufferUtils.createFloatBuffer(norm.toArray(new Vector3f[0])));
        mesh.setBuffer(Type.Index, 1, BufferUtils.createIntBuffer(idx.stream().mapToInt(i -> i).toArray()));
        mesh.updateBound();
        return mesh;
    }

    private int addEllipsoid(List<Vector3f> pos, List<Vector3f> norm, List<Integer> idx, int offset,
                             Vector3f center, float rx, float ry, float rz, int lats, int lons) {
        int startOffset = offset;
        for (int i = 0; i <= lats; i++) {
            float theta = i * FastMath.PI / lats;
            float sinTheta = FastMath.sin(theta);
            float cosTheta = FastMath.cos(theta);

            for (int j = 0; j <= lons; j++) {
                float phi = j * FastMath.TWO_PI / lons;
                float sinPhi = FastMath.sin(phi);
                float cosPhi = FastMath.cos(phi);

                float nx = cosPhi * sinTheta;
                float ny = cosTheta;
                float nz = sinPhi * sinTheta;

                Vector3f normal = new Vector3f(nx, ny, nz).normalizeLocal();
                Vector3f p = new Vector3f(center.x + nx * rx, center.y + ny * ry, center.z + nz * rz);

                pos.add(p);
                norm.add(normal);
                offset++;
            }
        }

        for (int i = 0; i < lats; i++) {
            for (int j = 0; j < lons; j++) {
                int first = startOffset + (i * (lons + 1)) + j;
                int second = first + lons + 1;

                idx.add(first);
                idx.add(second);
                idx.add(first + 1);

                idx.add(second);
                idx.add(second + 1);
                idx.add(first + 1);
            }
        }

        return offset;
    }

    private final InsectScaleCalculator scaleCalculator = new InsectScaleCalculator();

    private int addArticulatedLeg(List<Vector3f> pos, List<Vector3f> norm, List<Integer> idx,
                                  int offset, Vector3f origin, float angleRad, float scale, boolean isRight) {
        return InsectGeometryBuilder.addArticulatedLeg(pos, norm, idx, offset, origin, angleRad, scale, isRight);
    }

    private int addElbowedAntenna(List<Vector3f> pos, List<Vector3f> norm, List<Integer> idx,
                                  int offset, Vector3f origin, boolean isRight, float scale) {
        return InsectGeometryBuilder.addElbowedAntenna(pos, norm, idx, offset, origin, isRight, scale);
    }

    private int addCurvedMandible(List<Vector3f> pos, List<Vector3f> norm, List<Integer> idx,
                                  int offset, Vector3f origin, boolean isRight, float scale) {
        return InsectGeometryBuilder.addCurvedMandible(pos, norm, idx, offset, origin, isRight, scale);
    }

    private int addSegmentCylinder(List<Vector3f> pos, List<Vector3f> norm, List<Integer> idx,
                                   int offset, Vector3f p1, Vector3f p2, float radius) {
        return InsectGeometryBuilder.addSegmentCylinder(pos, norm, idx, offset, p1, p2, radius);
    }

    public void setTerrainDimensions(float terrainSideMeters, int gridWidth) {
        scaleCalculator.setTerrainDimensions(terrainSideMeters, gridWidth);
    }

    public float getMmPerWorldUnit() {
        return scaleCalculator.getMmPerWorldUnit();
    }

    public static float getIndividualBodyLengthMm(Individual.Caste caste, org.swarmforge.core.species.Species species, org.swarmforge.core.domain.CasteTemplate template) {
        return InsectScaleCalculator.getIndividualBodyLengthMm(caste, species, template);
    }

    public float getScaleForIndividual(Individual.Caste caste, Individual.LifeStage stage, org.swarmforge.core.species.Species species, org.swarmforge.core.domain.CasteTemplate template) {
        return scaleCalculator.getScaleForIndividual(caste, stage, species, template);
    }

    private float getScale(Individual.Caste caste, org.swarmforge.core.species.Species species) { return 1.0f; }

    private int addBox(List<Vector3f> pos, List<Vector3f> norm, List<Integer> idx, int offset, Vector3f center, Vector3f ext) {
        return InsectGeometryBuilder.addBox(pos, norm, idx, offset, center, ext);
    }

    private final Map<Individual.Caste, com.jme3.scene.Node> instancedNodes = new EnumMap<>(Individual.Caste.class);
    public void registerInstancedNode(Individual.Caste caste, com.jme3.scene.Node node) { instancedNodes.put(caste, node); }
    public com.jme3.scene.Node getInstancedNode(Individual.Caste caste) { return instancedNodes.get(caste); }
}
