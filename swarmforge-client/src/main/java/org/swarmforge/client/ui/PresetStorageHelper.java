/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.ui;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.InputStream;
import java.util.Map;

/**
 * Pure stateless helper providing a shared Jackson {@link ObjectMapper} and unified
 * multi-location preset JSON loading (filesystem candidates + classpath fallback)
 * across all SwarmForge editor preset managers.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public final class PresetStorageHelper {

    private static final Logger LOG = LoggerFactory.getLogger(PresetStorageHelper.class);
    private static final ObjectMapper SHARED_MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .enable(SerializationFeature.INDENT_OUTPUT);

    private PresetStorageHelper() {
    }

    /**
     * Returns the shared thread-safe Jackson {@link ObjectMapper} instance.
     *
     * @return shared ObjectMapper
     */
    public static ObjectMapper sharedMapper() {
        return SHARED_MAPPER;
    }

    /**
     * Loads a built-in preset JSON file as a typed object from standard workspace/release
     * preset directories with automatic classpath resource fallback.
     *
     * @param subdir   preset category subdirectory (e.g. {@code "worlds"}, {@code "weather"}, {@code "species"})
     * @param filename JSON file name
     * @param type     target deserialization class
     * @param <T>      deserialized type
     * @return parsed preset object, or {@code null} if not found or unreadable
     */
    public static <T> T loadBuiltinJson(String subdir, String filename, Class<T> type) {
        File[] candidatePaths = new File[]{
                new File("data/presets/" + subdir, filename),
                new File("../data/presets/" + subdir, filename),
                new File("presets/" + subdir, filename),
                new File("../presets/" + subdir, filename),
                new File("swarmforge-core/src/main/resources/presets/" + subdir, filename),
                new File("../swarmforge-core/src/main/resources/presets/" + subdir, filename)
        };

        for (File path : candidatePaths) {
            if (path.exists()) {
                try {
                    return SHARED_MAPPER.readValue(path, type);
                } catch (Exception e) {
                    LOG.warn("Failed to parse preset file {}: {}", path.getPath(), e.getMessage());
                }
            }
        }

        try (InputStream is = PresetStorageHelper.class.getResourceAsStream("/presets/" + subdir + "/" + filename)) {
            if (is != null) {
                return SHARED_MAPPER.readValue(is, type);
            }
        } catch (Exception e) {
            LOG.warn("Failed to parse classpath preset {}/{}: {}", subdir, filename, e.getMessage());
        }
        return null;
    }

    /**
     * Loads a built-in preset JSON file as a generic map from standard workspace/release
     * preset directories with automatic classpath resource fallback.
     *
     * @param subdir   preset category subdirectory (e.g. {@code "worlds"}, {@code "weather"}, {@code "nests"})
     * @param filename JSON file name
     * @return parsed JSON map, or {@code null} if not found or unreadable
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> loadBuiltinJsonMap(String subdir, String filename) {
        return loadBuiltinJson(subdir, filename, Map.class);
    }
}
