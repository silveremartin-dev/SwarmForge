/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.server.persistence;

import org.junit.jupiter.api.Test;
import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.species.DefaultSpecies;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies versioned JSON DTO round-trip serialization for server checkpoints and colonies.
 */
public class ServerCheckpointSerializerTest {

    @Test
    public void testColonyJsonDtoRoundTripPreservesStateAndIndividuals() throws Exception {
        ServerCheckpointSerializer serializer = new ServerCheckpointSerializer();
        Colony original = new Colony(new DefaultSpecies(), 12f, 18f, 5f);
        original.setFoodStored(250.5f);
        original.setWaterStored(90.0f);
        original.createQueens(1);
        original.createWorkers(5);

        byte[] payload = serializer.serializeColonies(List.of(original));
        assertTrue(payload.length > 0);
        String json = new String(payload, java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(json.contains("\"schemaVersion\":1"), "Payload must be versioned JSON DTO");

        Collection<Colony> restored = serializer.deserializeColonies(payload);
        assertEquals(1, restored.size());
        Colony c = restored.iterator().next();
        assertEquals(250.5f, c.getFoodStored(), 0.01f);
        assertEquals(90.0f, c.getWaterStored(), 0.01f);
        assertEquals(6, c.getPopulation());
    }
}
