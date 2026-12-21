/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.network;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.swarmforge.protocol.grpc.*;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * gRPC client for connecting to SwarmForge server.
 */
public class SimulationClient {

    private static final Logger LOG = Logger.getLogger(SimulationClient.class.getName());

    private volatile ManagedChannel channel;
    private volatile SimulationServiceGrpc.SimulationServiceStub asyncStub;
    private volatile SimulationServiceGrpc.SimulationServiceBlockingStub blockingStub;
    private volatile WorldServiceGrpc.WorldServiceBlockingStub worldStub;

    private volatile boolean connected = false;
    private final java.util.concurrent.atomic.AtomicLong connectionGen = new java.util.concurrent.atomic.AtomicLong(0);
    private volatile StreamObserver<ClientCommand> requestObserver;
    private volatile long latestTick;
    private final java.util.concurrent.ConcurrentHashMap<String, IndividualDelta> individualMap = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile List<IndividualDelta> latestIndividuals = List.of();

    /**
     * Connect to the server.
     */
    public synchronized void connect(String host, int port) {
        if (channel != null && !channel.isShutdown()) {
            disconnect();
        }
        connectionGen.incrementAndGet();
        individualMap.clear();
        latestIndividuals = List.of();
        latestTick = 0;
        LOG.info("Connecting to " + host + ":" + port);
        channel = ManagedChannelBuilder.forAddress(host, port)
                .usePlaintext()
                .maxInboundMessageSize(16 * 1024 * 1024)
                .keepAliveTime(30, TimeUnit.SECONDS)
                .build();
        asyncStub = SimulationServiceGrpc.newStub(channel).withCompression("gzip");
        blockingStub = SimulationServiceGrpc.newBlockingStub(channel).withCompression("gzip");
        worldStub = WorldServiceGrpc.newBlockingStub(channel).withCompression("gzip");
        connected = true;
        LOG.info("Connected to server");
    }

    /**
     * Disconnect from the server.
     */
    public synchronized void disconnect() {
        LOG.info("Disconnecting...");
        connectionGen.incrementAndGet();
        connected = false;
        latestTick = 0;
        individualMap.clear();
        latestIndividuals = List.of();
        StreamObserver<ClientCommand> obs = requestObserver;
        requestObserver = null;
        if (obs != null) {
            try {
                obs.onCompleted();
            } catch (Throwable ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("SimulationClient").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
        }
        ManagedChannel ch = channel;
        channel = null;
        asyncStub = null;
        blockingStub = null;
        worldStub = null;
        if (ch != null && !ch.isShutdown()) {
            try {
                ch.shutdownNow().awaitTermination(1, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Throwable ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("SimulationClient").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
        }
    }

    /**
     * Get current simulation state.
     */
    public SimulationState getState() {
        if (!connected)
            return null;
        try {
            return blockingStub.getState(GetStateRequest.newBuilder()
                    .setIncludeIndividuals(true)
                    .build());
        } catch (Exception e) {
            LOG.warning("GetState failed: " + e.getMessage());
            return null;
        }
    }

    /**
     * Control the simulation.
     */
    public boolean control(ControlAction action) {
        if (!connected)
            return false;
        try {
            ControlResponse response = blockingStub.control(ControlRequest.newBuilder()
                    .setAction(action)
                    .build());
            return response.getSuccess();
        } catch (Exception e) {
            LOG.warning("Control failed: " + e.getMessage());
            return false;
        }
    }

    /**
     * Start streaming updates from the server.
     */
    public synchronized void startStreaming() {
        if (!connected || asyncStub == null)
            return;
        final long myGen = connectionGen.get();

        StreamObserver<SimulationUpdate> responseObserver = new StreamObserver<>() {
            @Override
            public void onNext(SimulationUpdate update) {
                if (myGen != connectionGen.get()) return;
                latestTick = update.getTick();
                for (String removedId : update.getRemovedIdsList()) {
                    individualMap.remove(removedId);
                }
                for (IndividualDelta ind : update.getIndividualsList()) {
                    if (!ind.getAlive()) {
                        individualMap.remove(ind.getId());
                    } else {
                        individualMap.put(ind.getId(), ind);
                    }
                }
                latestIndividuals = List.copyOf(individualMap.values());
            }

            @Override
            public void onError(Throwable t) {
                if (myGen != connectionGen.get()) return;
                boolean wasConnected = connected;
                connected = false;
                if (wasConnected) {
                    Status status = Status.fromThrowable(t);
                    if (status.getCode() == Status.Code.UNAVAILABLE || status.getCode() == Status.Code.CANCELLED) {
                        LOG.info("Simulation stream disconnected (" + status.getCode() + ")");
                    } else {
                        LOG.warning("Stream error (" + status.getCode() + "): " + t.getMessage());
                    }
                }
            }

            @Override
            public void onCompleted() {
                if (myGen != connectionGen.get()) return;
                LOG.info("Stream completed");
                connected = false;
            }
        };

        requestObserver = asyncStub.streamUpdates(responseObserver);

        // Subscribe to updates
        requestObserver.onNext(ClientCommand.newBuilder()
                .setSubscribe(SubscribeRequest.newBuilder()
                        .setViewRadius(100f)
                        .build())
                .build());
    }

    /**
     * Get latest individual positions (thread-safe).
     */
    public List<IndividualDelta> getLatestIndividuals() {
        return latestIndividuals;
    }

    public long getLatestTick() {
        return latestTick;
    }

    public boolean isConnected() {
        return connected;
    }

    /**
     * Save world state.
     */
    public String saveWorld(String name) throws Exception {
        if (!connected)
            throw new IllegalStateException("Not connected");
        SaveWorldResponse response = blockingStub.saveWorld(SaveWorldRequest.newBuilder().setName(name).build());
        if (!response.getSuccess()) {
            throw new Exception(response.getMessage());
        }
        return response.getMessage();
    }

    /**
     * Load world state.
     */
    public String loadWorld(String worldId) throws Exception {
        if (!connected)
            throw new IllegalStateException("Not connected");
        LoadWorldResponse response = blockingStub.loadWorld(LoadWorldRequest.newBuilder().setWorldId(worldId).build());
        if (!response.getSuccess()) {
            throw new Exception(response.getMessage());
        }
        return response.getMessage();
    }

    /**
     * Get colony stats.
     */
    public List<ColonyStats> getColonyStats(String colonyId) {
        if (!connected)
            return List.of();
        try {
            GetColonyStatsResponse response = blockingStub.getColonyStats(GetColonyStatsRequest.newBuilder()
                    .setColonyId(colonyId == null ? "" : colonyId)
                    .build());
            return response.getStatsList();
        } catch (Exception e) {
            LOG.warning("GetColonyStats failed: " + e.getMessage());
            return List.of();
        }
    }

    /**
     * Spawn food (God Mode).
     */
    public void spawnFood(float x, float y, float z, float amount) {
        if (!connected)
            return;
        try {
            SpawnEntityResponse response = worldStub.spawnEntity(SpawnEntityRequest.newBuilder()
                    .setType(EntityType.ENTITY_FOOD)
                    .setPosition(Vec3.newBuilder().setX(x).setY(y).setZ(z).build())
                    .setAmount(amount)
                    .build());
            if (!response.getSuccess()) {
                LOG.warning("Spawn failed: " + response.getMessage());
            }
        } catch (Exception e) {
            LOG.warning("Spawn error: " + e.getMessage());
        }
    }

    /**
     * Trigger disaster (God Mode).
     */
    public void triggerDisaster(String type, float intensity) {
        if (!connected)
            return;
        try {
            EventType eventType = EventType.EVENT_RAIN;
            if ("HEATWAVE".equalsIgnoreCase(type)) {
                eventType = EventType.EVENT_HEATWAVE;
            }
            TriggerEventResponse response = worldStub.triggerEvent(TriggerEventRequest.newBuilder()
                    .setType(eventType)
                    .setIntensity(intensity)
                    .build());
            if (!response.getSuccess()) {
                LOG.warning("Event failed: " + response.getMessage());
            }
        } catch (Exception e) {
            LOG.warning("Event error: " + e.getMessage());
        }
    }

    /**
     * Modify terrain block.
     * 
     * @param materialId 0=AIR, 1=SOIL, 2=SAND, 3=WATER
     */
    public void modifyTerrain(int x, int y, int z, int materialId) {
        if (!connected)
            return;
        try {
            worldStub.modifyTerrain(ModifyTerrainRequest.newBuilder()
                    .setPosition(Vec3i.newBuilder().setX(x).setY(y).setZ(z).build())
                    .setMaterial(materialId)
                    .build());
        } catch (Exception e) {
            LOG.warning("Terrain modification failed: " + e.getMessage());
        }
    }
}
