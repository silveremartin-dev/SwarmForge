/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.ui;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.InputStream;
import java.util.*;

/**
 * Manages preset configurations for the World Editor Pane loaded purely from JSON files in {@code presets/worlds/} and classpath.
 * Handles persistence to/from {@code world_presets.json}.
 * No hardcoded world data is stored in Java code.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class WorldPresetManager {

    private static final Logger LOG = LoggerFactory.getLogger(WorldPresetManager.class);
    private static final File PRESETS_FILE = new File("world_presets.json");

    private static final String[] BUILTIN_WORLD_FILES = {
            "temperate-deciduous-fontainebleau-fr.json",
            "arid-desert-erg-chebbi-ma.json",
            "tropical-rainforest-manaus-br.json",
            "rocky-mountain-mont-blanc-fr.json",
            "permafrost-tundra-svalbard-no.json",
            "acacia-savanna-serengeti-tz.json",
            "mediterranean-shrubland-corsica-fr.json",
            "boreal-taiga-rovaniemi-fi.json",
            "swamp-mangrove-everglades-us.json",
            "semi-arid-steppe-astana-kz.json"
    };

    private final Map<String, Map<String, Object>> presets = new LinkedHashMap<>();
    private final ObjectMapper mapper = new ObjectMapper();

    public WorldPresetManager() {
        loadAll();
    }

    private void loadAll() {
        presets.clear();

        // 1. Load built-ins from JSON files / resources
        for (String file : BUILTIN_WORLD_FILES) {
            Map<String, Object> cfg = loadBuiltinWorld(file);
            if (cfg != null) {
                String name = cfg.containsKey("presetName") ? String.valueOf(cfg.get("presetName")) :
                        (cfg.containsKey("cityName") ? String.valueOf(cfg.get("cityName")) : file.replace(".json", ""));
                cfg.put("presetName", name);
                cfg.put("builtIn", true);
                presets.put(name, cfg);
            }
        }

        // 2. Load user presets from filesystem
        loadFromFileSystem();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadBuiltinWorld(String filename) {
        Map<String, Object> cfg = null;
        File[] candidatePaths = new File[]{
                new File("data/presets/worlds", filename),
                new File("../data/presets/worlds", filename),
                new File("presets/worlds", filename),
                new File("../presets/worlds", filename),
                new File("swarmforge-core/src/main/resources/presets/worlds", filename),
                new File("../swarmforge-core/src/main/resources/presets/worlds", filename)
        };

        for (File path : candidatePaths) {
            if (path.exists()) {
                try {
                    cfg = mapper.readValue(path, Map.class);
                    break;
                } catch (Exception e) {
                    LOG.debug("Could not parse world preset from candidate file {}: {}", path.getPath(), e.getMessage());
                }
            }
        }

        if (cfg == null) {
            try (InputStream in = getClass().getResourceAsStream("/presets/worlds/" + filename)) {
                if (in != null) {
                    cfg = mapper.readValue(in, Map.class);
                }
            } catch (Exception e) {
                LOG.debug("Could not parse world preset from classpath /presets/worlds/{}: {}", filename, e.getMessage());
            }
        }
        return cfg;
    }

    private void loadFromFileSystem() {
        if (PRESETS_FILE.exists()) {
            try {
                Map<String, Map<String, Object>> saved = mapper.readValue(PRESETS_FILE, new TypeReference<LinkedHashMap<String, Map<String, Object>>>() {});
                for (Map.Entry<String, Map<String, Object>> entry : saved.entrySet()) {
                    Map<String, Object> cfg = entry.getValue();
                    if (cfg != null) {
                        cfg.put("builtIn", false);
                        presets.put(entry.getKey(), cfg);
                    }
                }
            } catch (Exception ex) {
                LOG.warn("Could not read world presets from {}: {}", PRESETS_FILE, ex.getMessage());
            }
        }
    }

    public Map<String, Map<String, Object>> getAll() {
        return Collections.unmodifiableMap(presets);
    }

    public Set<String> names() {
        return new TreeSet<>(presets.keySet());
    }

    public Map<String, Object> get(String name) {
        return presets.get(name);
    }

    public Map<String, Object> getPreset(String name) {
        return get(name);
    }

    public boolean contains(String name) {
        return presets.containsKey(name);
    }

    public boolean isBuiltIn(String name) {
        Map<String, Object> cfg = presets.get(name);
        return cfg != null && Boolean.TRUE.equals(cfg.get("builtIn"));
    }

    public void save(String name, Map<String, Object> config) {
        if (name == null || name.isBlank() || config == null) return;
        Map<String, Object> copy = new LinkedHashMap<>(config);
        copy.put("presetName", name);

        // Protect built-in presets
        if (isBuiltIn(name)) {
            name = "[Fork] " + name;
            copy.put("builtIn", false);
        }

        copy.put("builtIn", false);
        copy.put("revisionTimestamp", System.currentTimeMillis());
        PresetPersistenceHelper.savePreset(presets, name, copy, mapper, PRESETS_FILE, "world", LOG);
    }

    public boolean delete(String name) {
        return PresetPersistenceHelper.deletePreset(presets, name, isBuiltIn(name), mapper, PRESETS_FILE, "world", LOG);
    }
}
