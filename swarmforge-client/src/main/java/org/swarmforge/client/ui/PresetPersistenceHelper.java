/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.ui;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure stateless helper centralizing SHA-256 preset checksum stamping, monotonic versioning,
 * non-built-in deletion, and JSON persistence for editor preset managers.
 */
public final class PresetPersistenceHelper {

    private PresetPersistenceHelper() {}

    /**
     * Stamps a 12-hex SHA-256 checksum and incremented version onto a preset copy,
     * registers it in the presets map, and persists all custom presets to disk.
     */
    public static void savePreset(
            Map<String, Map<String, Object>> presets,
            String name,
            Map<String, Object> copy,
            ObjectMapper mapper,
            File presetsFile,
            String presetKind,
            Logger log
    ) {
        try {
            String json = mapper.writeValueAsString(copy);
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(json.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b));
            copy.put("checksum", hex.substring(0, 12));
        } catch (Exception e) {
            log.debug("Could not compute SHA-256 checksum for {} preset {}: {}", presetKind, name, e.getMessage());
        }

        if (presets.containsKey(name)) {
            Map<String, Object> existing = presets.get(name);
            int ver = existing.containsKey("version") && existing.get("version") instanceof Number
                    ? ((Number) existing.get("version")).intValue() + 1 : 2;
            copy.put("version", ver);
        } else {
            copy.putIfAbsent("version", 1);
        }

        presets.put(name, copy);
        persistCustomPresets(presets, mapper, presetsFile, presetKind, log);
    }

    /**
     * Deletes a custom preset by name (preserving built-in presets) and persists changes to disk.
     */
    public static boolean deletePreset(
            Map<String, Map<String, Object>> presets,
            String name,
            boolean isBuiltIn,
            ObjectMapper mapper,
            File presetsFile,
            String presetKind,
            Logger log
    ) {
        if (presets.containsKey(name)) {
            if (isBuiltIn) {
                return false;
            }
            presets.remove(name);
            persistCustomPresets(presets, mapper, presetsFile, presetKind, log);
            return true;
        }
        return false;
    }

    /**
     * Persists only user-defined (non-built-in) presets to the target JSON file.
     */
    public static void persistCustomPresets(
            Map<String, Map<String, Object>> presets,
            ObjectMapper mapper,
            File presetsFile,
            String presetKind,
            Logger log
    ) {
        try {
            Map<String, Map<String, Object>> customOnly = new LinkedHashMap<>();
            for (Map.Entry<String, Map<String, Object>> entry : presets.entrySet()) {
                if (!Boolean.TRUE.equals(entry.getValue().get("builtIn"))) {
                    customOnly.put(entry.getKey(), entry.getValue());
                }
            }
            mapper.writerWithDefaultPrettyPrinter().writeValue(presetsFile, customOnly);
        } catch (Exception ex) {
            log.warn("Could not write {} presets to {}: {}", presetKind, presetsFile, ex.getMessage());
        }
    }
}
