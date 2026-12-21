/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.server.persistence;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.swarmforge.core.domain.AiState;
import org.swarmforge.core.domain.CarriedItem;
import org.swarmforge.core.domain.Caste;
import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.EntityRef;
import org.swarmforge.core.domain.Job;
import org.swarmforge.core.domain.LifeStage;
import org.swarmforge.core.domain.Terrarium;
import org.swarmforge.core.domain.TerrariumCell;
import org.swarmforge.core.species.DefaultSpecies;
import org.swarmforge.core.species.Species;
import org.swarmforge.core.species.SpeciesRegistry;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Versioned JSON DTO serializer/deserializer for server simulation checkpoints and colonies.
 * Replaces Java binary {@code ObjectOutputStream} serialization with portable, schema-versioned Jackson DTOs.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public final class ServerCheckpointSerializer {

    public static final int CURRENT_SCHEMA_VERSION = 1;
    private static final int MAX_PAYLOAD_BYTES = 64 * 1024 * 1024; // 64 MB security limit

    private final ObjectMapper mapper;

    /**
     * Versioned JSON DTO representing a persisted colony and its living individuals.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ColonyCheckpointDto(
            int schemaVersion,
            String id,
            String speciesName,
            float nestX,
            float nestY,
            float nestZ,
            float foodStored,
            float waterStored,
            int ageInTicks,
            List<IndividualCheckpointDto> individuals) {
    }

    /**
     * Versioned JSON DTO representing a single living individual inside a persisted colony.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record IndividualCheckpointDto(
            String id,
            long individualNumber,
            float x,
            float y,
            float z,
            float heading,
            float health,
            float energy,
            float hunger,
            Caste caste,
            LifeStage lifeStage,
            AiState state,
            CarriedItem carriedItem) {
    }

    public ServerCheckpointSerializer() {
        this.mapper = new ObjectMapper();
        this.mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    public byte[] serializeCells(Terrarium terrarium) throws IOException {
        if (terrarium == null) return new byte[0];
        List<TerrariumCell> nonAir = terrarium.getAllCells().stream()
                .filter(c -> c.material() != TerrariumCell.Material.AIR)
                .toList();
        return mapper.writeValueAsBytes(nonAir);
    }

    public byte[] serializeColony(Colony colony) throws IOException {
        if (colony == null) return new byte[0];
        return mapper.writeValueAsBytes(toDto(colony));
    }

    public byte[] serializeColonies(Collection<Colony> colonies) throws IOException {
        if (colonies == null || colonies.isEmpty()) return new byte[0];
        List<ColonyCheckpointDto> dtos = new ArrayList<>(colonies.size());
        for (Colony c : colonies) {
            if (c != null) dtos.add(toDto(c));
        }
        return mapper.writeValueAsBytes(dtos);
    }

    private static void checkPayloadSize(byte[] data) {
        if (data != null && data.length > MAX_PAYLOAD_BYTES) {
            throw new IllegalArgumentException("Payload size exceeds maximum allowed limit of " + MAX_PAYLOAD_BYTES + " bytes.");
        }
    }

    public Collection<TerrariumCell> deserializeCells(byte[] data) throws IOException {
        if (data == null || data.length == 0) {
            return new ArrayList<>();
        }
        checkPayloadSize(data);
        return mapper.readValue(data, new TypeReference<List<TerrariumCell>>() {});
    }

    public Colony deserializeColony(byte[] data) throws IOException {
        if (data == null || data.length == 0) return null;
        checkPayloadSize(data);
        ColonyCheckpointDto dto = mapper.readValue(data, ColonyCheckpointDto.class);
        return fromDto(dto);
    }

    public Collection<Colony> deserializeColonies(byte[] data) throws IOException {
        if (data == null || data.length == 0) {
            return new ArrayList<>();
        }
        checkPayloadSize(data);
        List<ColonyCheckpointDto> dtos = mapper.readValue(data, new TypeReference<List<ColonyCheckpointDto>>() {});
        List<Colony> colonies = new ArrayList<>(dtos.size());
        for (ColonyCheckpointDto dto : dtos) {
            Colony c = fromDto(dto);
            if (c != null) colonies.add(c);
        }
        return colonies;
    }

    public static ColonyCheckpointDto toDto(Colony colony) {
        List<IndividualCheckpointDto> inds = new ArrayList<>();
        for (EntityRef ind : colony.getLivingIndividuals()) {
            inds.add(new IndividualCheckpointDto(
                    ind.getId() != null ? ind.getId().toString() : UUID.randomUUID().toString(),
                    ind.getIndividualNumber(),
                    ind.getX(), ind.getY(), ind.getZ(),
                    ind.getHeading(),
                    ind.getHealth(),
                    ind.getEnergy(),
                    ind.getHunger(),
                    ind.getCaste(),
                    ind.getLifeStage(),
                    ind.getState(),
                    ind.getCarriedItem()));
        }
        String spName = colony.getSpeciesName();
        if (spName == null && colony.getSpecies() != null) {
            spName = colony.getSpecies().getScientificName();
        }
        return new ColonyCheckpointDto(
                CURRENT_SCHEMA_VERSION,
                colony.getId() != null ? colony.getId().toString() : UUID.randomUUID().toString(),
                spName,
                colony.getNestX(), colony.getNestY(), colony.getNestZ(),
                colony.getFoodStored(),
                colony.getWaterStored(),
                colony.getAgeInTicks(),
                inds);
    }

    public static Colony fromDto(ColonyCheckpointDto dto) {
        if (dto == null) return null;
        Species sp = dto.speciesName() != null ? SpeciesRegistry.getInstance().getSpecies(dto.speciesName()) : null;
        if (sp == null) sp = new DefaultSpecies();
        Colony colony = new Colony(sp, dto.nestX(), dto.nestY(), dto.nestZ());
        colony.setFoodStored(dto.foodStored());
        colony.setWaterStored(dto.waterStored());
        if (dto.individuals() != null) {
            for (IndividualCheckpointDto is : dto.individuals()) {
                Caste caste = is.caste() != null ? is.caste() : Caste.WORKER;
                UUID uid = parseUuid(is.id());
                EntityRef ref = colony.spawnEntity(uid, is.individualNumber(), caste, Job.FORAGER, is.x(), is.y(), is.z());
                ref.setHeading(is.heading());
                ref.setHealth(is.health());
                ref.setEnergy(is.energy());
                ref.setHunger(is.hunger());
                if (is.lifeStage() != null) ref.setLifeStage(is.lifeStage());
                if (is.state() != null) ref.setState(is.state());
                if (is.carriedItem() != null) ref.setCarriedItem(is.carriedItem());
            }
        }
        return colony;
    }

    private static UUID parseUuid(String raw) {
        if (raw == null || raw.isBlank()) return UUID.randomUUID();
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return UUID.randomUUID();
        }
    }
}
