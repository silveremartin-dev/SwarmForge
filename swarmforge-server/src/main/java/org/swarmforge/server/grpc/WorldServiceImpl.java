/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.server.grpc;

import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.swarmforge.core.domain.FoodSource;
import org.swarmforge.core.domain.ResourceType;
import org.swarmforge.core.domain.Terrarium;
import org.swarmforge.core.domain.TerrariumCell;
import org.swarmforge.core.simulation.Simulation;
import org.swarmforge.core.simulation.disasters.HeatwaveDisaster;
import org.swarmforge.core.simulation.disasters.StormDisaster;
import org.swarmforge.protocol.grpc.*;
import org.swarmforge.server.SwarmForgeServer;

/**
 * gRPC implementation of {@link WorldServiceGrpc.WorldServiceImplBase} handling remote
 * terrain editing, God Mode entity spawning, and environmental event triggers.
 */
public class WorldServiceImpl extends WorldServiceGrpc.WorldServiceImplBase {

    private static final Logger LOG = LoggerFactory.getLogger(WorldServiceImpl.class);
    private final SwarmForgeServer server;

    public WorldServiceImpl(SwarmForgeServer server) {
        this.server = server;
    }

    @Override
    public void modifyTerrain(ModifyTerrainRequest request, StreamObserver<ModifyTerrainResponse> responseObserver) {
        Simulation sim = server.getSimulation();
        if (sim == null || sim.getTerrarium() == null) {
            responseObserver.onNext(ModifyTerrainResponse.newBuilder().setSuccess(false).build());
            responseObserver.onCompleted();
            return;
        }
        Terrarium terrarium = sim.getTerrarium();
        Vec3i pos = request.getPosition();
        if (!terrarium.inBounds(pos.getX(), pos.getY(), pos.getZ())) {
            responseObserver.onNext(ModifyTerrainResponse.newBuilder().setSuccess(false).build());
            responseObserver.onCompleted();
            return;
        }
        TerrariumCell.Material mat = switch (request.getMaterial()) {
            case 0 -> TerrariumCell.Material.AIR;
            case 2 -> TerrariumCell.Material.SAND;
            case 3 -> TerrariumCell.Material.WATER;
            default -> TerrariumCell.Material.EARTH;
        };
        terrarium.setCell(new TerrariumCell(pos.getX(), pos.getY(), pos.getZ(), mat,
                new float[TerrariumCell.PHEROMONE_TYPES], 20.0f, 50.0f));
        responseObserver.onNext(ModifyTerrainResponse.newBuilder().setSuccess(true).build());
        responseObserver.onCompleted();
    }

    @Override
    public void spawnEntity(SpawnEntityRequest request, StreamObserver<SpawnEntityResponse> responseObserver) {
        Simulation sim = server.getSimulation();
        if (sim == null) {
            responseObserver.onNext(SpawnEntityResponse.newBuilder().setSuccess(false).setMessage("No active simulation").build());
            responseObserver.onCompleted();
            return;
        }
        Vec3 pos = request.getPosition();
        float amount = Math.max(1.0f, request.getAmount());
        if (request.getType() == EntityType.ENTITY_FOOD) {
            sim.addFoodSource(new FoodSource(pos.getX(), pos.getY(), pos.getZ(), amount, ResourceType.SUGAR));
            LOG.info("WorldService spawned food ({}) at ({}, {}, {})", amount, pos.getX(), pos.getY(), pos.getZ());
            responseObserver.onNext(SpawnEntityResponse.newBuilder().setSuccess(true).setMessage("Food spawned").build());
        } else {
            responseObserver.onNext(SpawnEntityResponse.newBuilder().setSuccess(false).setMessage("Unsupported entity type").build());
        }
        responseObserver.onCompleted();
    }

    @Override
    public void triggerEvent(TriggerEventRequest request, StreamObserver<TriggerEventResponse> responseObserver) {
        Simulation sim = server.getSimulation();
        if (sim == null) {
            responseObserver.onNext(TriggerEventResponse.newBuilder().setSuccess(false).setMessage("No active simulation").build());
            responseObserver.onCompleted();
            return;
        }
        float intensity = Math.max(0.1f, Math.min(1.0f, request.getIntensity()));
        if (request.getType() == EventType.EVENT_HEATWAVE) {
            sim.triggerDisaster(new HeatwaveDisaster(intensity, 300));
        } else {
            sim.triggerDisaster(new StormDisaster(intensity, 300));
        }
        responseObserver.onNext(TriggerEventResponse.newBuilder().setSuccess(true).setMessage("Event triggered").build());
        responseObserver.onCompleted();
    }
}
