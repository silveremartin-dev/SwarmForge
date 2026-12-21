/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.server;

import io.grpc.netty.GrpcSslContexts;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.util.SelfSignedCertificate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.EntityRef;
import org.swarmforge.core.simulation.Simulation;
import org.swarmforge.server.net.SwarmForgeWebSocketServer;
import org.swarmforge.server.persistence.DatabaseManager;
import org.swarmforge.server.persistence.RedisCache;
import org.swarmforge.server.simulation.SimulationManager;

import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * Handles TLS certificate provisioning, WebSocket daemon initialization,
 * and background persistence workers for {@link SwarmForgeServer}.
 */
public final class ServerLifecycleHelper {

    private static final Logger LOG = LoggerFactory.getLogger(ServerLifecycleHelper.class);

    private ServerLifecycleHelper() {}

    static SslContext createSslContextIfEnabled() {
        if (!"true".equalsIgnoreCase(System.getenv("ENABLE_TLS"))) {
            LOG.info("gRPC Server running in plaintext mode (set ENABLE_TLS=true to activate TLS)");
            return null;
        }
        try {
            SelfSignedCertificate ssc = new SelfSignedCertificate();
            SslContext ctx = GrpcSslContexts.forServer(ssc.certificate(), ssc.privateKey())
                    .sslProvider(io.netty.handler.ssl.SslProvider.OPENSSL)
                    .build();
            LOG.info("TLS Enabled using self-signed certificate (OpenSSL)");
            return ctx;
        } catch (Throwable e) {
            LOG.warn("Failed to initialize OpenSSL TLS, trying JDK SSL: {}", e.getMessage());
            try {
                SelfSignedCertificate ssc = new SelfSignedCertificate();
                SslContext ctx = GrpcSslContexts.forServer(ssc.certificate(), ssc.privateKey()).build();
                LOG.info("TLS Enabled using JDK SSL");
                return ctx;
            } catch (Throwable e2) {
                LOG.warn("Could not initialize TLS, running plaintext: {}", e2.getMessage());
                return null;
            }
        }
    }

    static SwarmForgeWebSocketServer startWebSocketServer(SimulationManager simulationManager) {
        try {
            int wsPort = 8081;
            for (int p = wsPort; p < wsPort + 10; p++) {
                if (!isPortOpen("localhost", p)) {
                    try {
                        SwarmForgeWebSocketServer ws = new SwarmForgeWebSocketServer(p, simulationManager);
                        ws.start();
                        LOG.info("WebSocket Server started on port {}", p);
                        return ws;
                    } catch (Exception ex) {
                        LOG.warn("Could not bind WebSocket on port {}, trying next: {}", p, ex.getMessage());
                    }
                }
            }
            LOG.warn("Could not find an available port for WebSocket Server (8081-8090 are busy).");
        } catch (Exception e) {
            LOG.warn("Failed to start WebSocket Server: {}", e.getMessage());
        }
        return null;
    }

    static java.util.List<Thread> startBackgroundWorkers(
            RedisCache cache,
            DatabaseManager database,
            SimulationManager simulationManager,
            ServerWorldManager worldManager,
            org.swarmforge.server.compute.ComputeClusterManager clusterManager) {
        // Redis live position streamer
        Thread redisThread = Thread.ofVirtual().name("redis-updater").start(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                if (cache.isConnected()) {
                    for (var entry : simulationManager.getAllSimulations().entrySet()) {
                        String simId = entry.getKey();
                        Simulation sim = entry.getValue();
                        if (sim.getState() == Simulation.State.RUNNING) {
                            try {
                                cache.setTick(simId, sim.getTickCount());
                                java.util.Map<String, String> batch = new java.util.HashMap<>();
                                for (Colony colony : sim.getColonies()) {
                                    var dod = colony.getDodBuffer();
                                    var meta = colony.getMetadataBuffer();
                                    int n = Math.min(dod.getCount(), dod.posX.length);
                                    for (int s = 0; s < n; s++) {
                                        if (dod.alive[s] == 0) continue;
                                        batch.put(meta.getUuid(s).toString(),
                                                dod.posX[s] + "," + dod.posY[s] + "," + dod.posZ[s]);
                                    }
                                }
                                cache.setIndividualPositionsBatch(simId, batch);
                            } catch (Exception e) {
                                LOG.warn("Error updating Redis for {}: {}", simId, e.getMessage());
                            }
                        }
                    }
                }
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        });

        // Periodic Database Checkpointer
        Thread dbThread = Thread.ofVirtual().name("db-checkpointer").start(() -> {
            long lastSavedTick = 0;
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    Thread.sleep(10000);
                    if (database.isConnected()) {
                        Simulation sim = simulationManager.getSimulation("main").orElse(null);
                        if (sim != null && sim.getState() == Simulation.State.RUNNING && !sim.getColonies().isEmpty()) {
                            long currentTick = sim.getTickCount();
                            if (currentTick > 0 && currentTick != lastSavedTick) {
                                lastSavedTick = currentTick;
                                worldManager.saveWorld("Autosave (Tick " + currentTick + ")");
                            }
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception ex) {
                    LOG.warn("Auto-checkpoint failed: {}", ex.getMessage());
                }
            }
        });
        Thread clusterHealthThread = Thread.ofVirtual().name("cluster-health-monitor").start(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    Thread.sleep(30000);
                    if (clusterManager != null) {
                        clusterManager.checkHealth();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception ex) {
                    LOG.warn("Cluster health check failed: {}", ex.getMessage());
                }
            }
        });
        return java.util.List.of(redisThread, dbThread, clusterHealthThread);
    }

    static boolean isPortOpen(String host, int port) {
        return ServerInfrastructureBootstrap.isPortOpen(host, port);
    }
}
