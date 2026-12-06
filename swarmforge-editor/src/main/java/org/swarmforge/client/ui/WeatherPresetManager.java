/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.ui;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.InputStream;
import java.util.*;

/**
 * Manages Weather and Climate presets loaded purely from JSON files in {@code presets/weather/} and classpath.
 * Persists user presets to {@code weather_presets.json} in the working directory.
 * No hardcoded weather data is stored in Java code.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class WeatherPresetManager {

    private static final Logger LOG = LoggerFactory.getLogger(WeatherPresetManager.class);
    public static final File PRESETS_FILE = new File("weather_presets.json");

    private static final String[] BUILTIN_WEATHER_FILES = {
            "temperate.json",
            "tropical.json",
            "arid.json",
            "mediterranean.json",
            "arctic.json",
            "oceanic.json",
            "alpine.json",
            "taiga.json",
            "savanna.json",
            "steppe.json",
            "wetland.json"
    };

    private final Map<String, Map<String, Object>> presets = new LinkedHashMap<>();
    private final ObjectMapper mapper = new ObjectMapper();

    public WeatherPresetManager() {
        loadAll();
    }

    private void loadAll() {
        presets.clear();

        // 1. Load built-ins from JSON files / resources
        for (String file : BUILTIN_WEATHER_FILES) {
            Map<String, Object> cfg = loadBuiltinWeather(file);
            if (cfg != null) {
                String name = cfg.containsKey("name") ? String.valueOf(cfg.get("name")) :
                        (cfg.containsKey("presetName") ? String.valueOf(cfg.get("presetName")) :
                        (cfg.containsKey("cityName") ? String.valueOf(cfg.get("cityName")) : file.replace(".json", "")));
                cfg.put("name", name);
                cfg.put("presetName", name);
                cfg.put("builtIn", true);
                presets.put(name, cfg);
            }
        }

        // 2. Load user presets from filesystem
        if (PRESETS_FILE.exists()) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Map<String, Object>> saved = mapper.readValue(PRESETS_FILE, Map.class);
                for (Map.Entry<String, Map<String, Object>> entry : saved.entrySet()) {
                    Map<String, Object> cfg = entry.getValue();
                    if (cfg != null) {
                        cfg.put("builtIn", false);
                        presets.put(entry.getKey(), cfg);
                    }
                }
            } catch (Exception ex) {
                LOG.warn("Could not read weather presets from {}: {}", PRESETS_FILE, ex.getMessage());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadBuiltinWeather(String filename) {
        Map<String, Object> cfg = null;
        File[] candidatePaths = new File[]{
                new File("data/presets/weather", filename),
                new File("../data/presets/weather", filename),
                new File("presets/weather", filename),
                new File("../presets/weather", filename),
                new File("swarmforge-core/src/main/resources/presets/weather", filename),
                new File("../swarmforge-core/src/main/resources/presets/weather", filename)
        };

        for (File path : candidatePaths) {
            if (path.exists()) {
                try {
                    cfg = mapper.readValue(path, Map.class);
                    break;
                } catch (Exception e) {
                    LOG.debug("Could not parse weather preset from candidate file {}: {}", path.getPath(), e.getMessage());
                }
            }
        }

        if (cfg == null) {
            try (InputStream in = getClass().getResourceAsStream("/presets/weather/" + filename)) {
                if (in != null) {
                    cfg = mapper.readValue(in, Map.class);
                }
            } catch (Exception e) {
                LOG.debug("Could not parse weather preset from classpath /presets/weather/{}: {}", filename, e.getMessage());
            }
        }
        return cfg;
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
        copy.put("name", name);

        // Protect built-in presets
        if (isBuiltIn(name)) {
            name = "[Fork] " + name;
            copy.put("builtIn", false);
        }

        copy.put("builtIn", false);
        copy.put("revisionTimestamp", System.currentTimeMillis());
        PresetPersistenceHelper.savePreset(presets, name, copy, mapper, PRESETS_FILE, "weather", LOG);
    }

    public boolean delete(String name) {
        return PresetPersistenceHelper.deletePreset(presets, name, isBuiltIn(name), mapper, PRESETS_FILE, "weather", LOG);
    }
}
