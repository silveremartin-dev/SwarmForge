package org.swarmforge.server.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.protobuf.util.JsonFormat;
import org.java_websocket.WebSocket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.swarmforge.core.domain.Caste;
import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.Job;
import org.swarmforge.core.simulation.Simulation;
import org.swarmforge.protocol.grpc.IndividualDelta;
import org.swarmforge.protocol.grpc.SimulationUpdate;
import org.swarmforge.protocol.grpc.Vec3;
import org.swarmforge.server.simulation.SimulationManager;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Handles high-throughput periodic serialization and streaming of simulation frames
 * (individuals, nests, food, environment, predators, terrain) over WebSockets using Virtual Threads.
 */
public final class WebSocketTelemetryBroadcaster {

    private static final Logger LOG = LoggerFactory.getLogger(WebSocketTelemetryBroadcaster.class);
    private static final Map<java.util.UUID, float[]> lastSentPositions = new java.util.concurrent.ConcurrentHashMap<>();
    private static final float DELTA_THRESHOLD_SQ = 0.0025f; // 0.05m threshold for spatial delta compression

    private WebSocketTelemetryBroadcaster() {
        // Utility class
    }

    public static Thread startBroadcaster(SwarmForgeWebSocketServer server, SimulationManager simulationManager,
                                        Map<WebSocket, String> clientSubscriptions) {
        return Thread.ofVirtual().name("ws-broadcaster").start(() -> {
            JsonFormat.Printer printer = JsonFormat.printer().includingDefaultValueFields();

            while (!Thread.currentThread().isInterrupted()) {
                try {
                    broadcastUpdates(server.getConnections(), simulationManager, clientSubscriptions, printer);
                    Thread.sleep(50); // 20 FPS
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    LOG.error("Broadcast error", e);
                }
            }
        });
    }

    public static void broadcastUpdates(Collection<WebSocket> connections, SimulationManager simulationManager,
                                        Map<WebSocket, String> clientSubscriptions, JsonFormat.Printer printer) {
        if (connections.isEmpty()) {
            return;
        }

        // Cache serialized JSON per simulation ID to avoid redundant formatting
        Map<String, String> cachedJsonPerSim = new HashMap<>();

        for (WebSocket conn : connections) {
            String simId = clientSubscriptions.getOrDefault(conn, "main");

            String json = cachedJsonPerSim.computeIfAbsent(simId, id -> {
                Simulation sim = simulationManager.getSimulation(id).orElse(null);
                if (sim != null && sim.getState() == Simulation.State.RUNNING) {
                    return serializeSimulationFrame(sim, printer, id);
                }
                return null;
            });

            if (json != null && conn.isOpen()) {
                try {
                    conn.send(json);
                } catch (Exception e) { /* handled */ org.slf4j.LoggerFactory.getLogger("WebSocketTelemetryBroadcaster").debug("Suppressed diagnostic: {}", e.getMessage()); }
            }
        }
    }

    private static String serializeSimulationFrame(Simulation sim, JsonFormat.Printer printer, String simId) {
        try {
            SimulationUpdate.Builder update = SimulationUpdate.newBuilder()
                    .setTick(sim.getTickCount());

            boolean isKeyframe = (sim.getTickCount() % 100 == 0);
            if (lastSentPositions.size() > 20000) {
                lastSentPositions.clear();
            }

            int count = 0;
            java.util.Set<UUID> aliveIds = new java.util.HashSet<>();
            Caste[] castes = Caste.values();
            Job[] jobs = Job.values();
            for (Colony colony : sim.getColonies()) {
                var dod = colony.getDodBuffer();
                var meta = colony.getMetadataBuffer();
                int n = Math.min(dod.getCount(), dod.posX.length);
                for (int s = 0; s < n; s++) {
                    if (dod.alive[s] == 0) continue;
                    UUID uid = meta.getUuid(s);
                    aliveIds.add(uid);
                    if (count >= 1000) continue;
                    count++;
                    float x = dod.posX[s];
                    float y = dod.posY[s];
                    float z = dod.posZ[s];
                    float[] last = lastSentPositions.get(uid);

                    if (!isKeyframe && last != null) {
                        float dx = x - last[0];
                        float dy = y - last[1];
                        float dz = z - last[2];
                        if ((dx * dx + dy * dy + dz * dz) < DELTA_THRESHOLD_SQ) {
                            continue; // Spatial delta compression: skip non-moving entities
                        }
                    }
                    if (last != null) {
                        last[0] = x; last[1] = y; last[2] = z;
                    } else {
                        lastSentPositions.put(uid, new float[] { x, y, z });
                    }

                    int cOrd = dod.caste[s] & 0xFF;
                    int jOrd = dod.job[s] & 0xFF;
                    String casteName = cOrd < castes.length ? castes[cOrd].name() : "WORKER";
                    String jobName = jOrd < jobs.length ? jobs[jOrd].name() : casteName;

                    update.addIndividuals(IndividualDelta.newBuilder()
                            .setId(uid.toString())
                            .setPosition(Vec3.newBuilder().setX(x).setY(y).setZ(z).build())
                            .setHeading(dod.heading[s])
                            .setAlive(true)
                            .setHealth(dod.health[s])
                            .setEnergy(dod.energy[s])
                            .setJob(jobName)
                            .setCurrentAction(casteName)
                            .build());
                }

                // Add Nest Structure
                org.swarmforge.core.structure.Nest nest = colony.getNest();
                org.swarmforge.protocol.grpc.NestStructure.Builder nestBuilder = org.swarmforge.protocol.grpc.NestStructure
                        .newBuilder()
                        .setId(colony.getId().toString());

                for (org.swarmforge.core.structure.Chamber chamber : nest.getChambers()) {
                    nestBuilder.addChambers(org.swarmforge.protocol.grpc.ChamberInfo.newBuilder()
                            .setId(chamber.getId())
                            .setType(chamber.getType().name())
                            .setPosition(Vec3.newBuilder().setX(chamber.getX()).setY(chamber.getY())
                                    .setZ(chamber.getZ()).build())
                            .setCapacity(chamber.getCapacity())
                            .setCurrentLoading(chamber.getCurrentLoad())
                            .build());
                }

                for (org.swarmforge.core.structure.Tunnel tunnel : nest.getTunnels()) {
                    nestBuilder.addTunnels(org.swarmforge.protocol.grpc.TunnelInfo.newBuilder()
                            .setStartChamberId(tunnel.getStart().getId())
                            .setEndChamberId(tunnel.getEnd().getId())
                            .setLength(tunnel.getLength())
                            .build());
                }

                update.addNests(nestBuilder);
            }

            // Emit removedIds for entities that died since last frame
            java.util.Iterator<UUID> it = lastSentPositions.keySet().iterator();
            while (it.hasNext()) {
                UUID id = it.next();
                if (!aliveIds.contains(id)) {
                    update.addRemovedIds(id.toString());
                    it.remove();
                }
            }

            // Add Food Sources
            for (org.swarmforge.core.domain.FoodSource food : sim.getFoodSources()) {
                if (!food.isDepleted()) {
                    update.addFood(org.swarmforge.protocol.grpc.FoodSourceInfo.newBuilder()
                            .setPosition(Vec3.newBuilder().setX(food.getX()).setY(food.getY()).setZ(food.getZ()).build())
                            .setQuantity(food.getQuantity())
                            .setType(food.getType() != null ? food.getType().name() : "SUGAR")
                            .build());
                }
            }

            // Environment
            org.swarmforge.core.world.DayNightCycle cycle = sim.getDayNightCycle();
            org.swarmforge.core.world.WeatherSystem weather = sim.getWeather();
            org.swarmforge.core.world.SeasonManager seasons = sim.getSeasonManager();

            update.setEnvironment(org.swarmforge.protocol.grpc.Environment.newBuilder()
                    .setLightLevel(cycle.getLightLevel())
                    .setTimeOfDay(cycle.getTimeOfDay().name())
                    .setSunAngle(cycle.getSunAngle())
                    .setTemperature(weather.getTemperature())
                    .setHumidity(weather.getHumidity())
                    .setRainIntensity(weather.getRainfall())
                    .setWindSpeed(weather.getWindSpeed())
                    .setSeason(seasons.getCurrentSeason().name())
                    .build());

            String protoJson = printer.print(update.build()).trim();

            // Build predators & terrain JSON fragments and splice directly before closing '}'
            // Eliminates full JsonParser.parseString() + Gson AST re-serialization round-trip at 20 Hz
            JsonArray predArray = new JsonArray();
            if (sim.getPredatorManager() != null) {
                for (org.swarmforge.core.domain.Predator pred : sim.getPredatorManager().getPredators()) {
                    if (pred.isAlive()) {
                        JsonObject pObj = new JsonObject();
                        pObj.addProperty("id", pred.getId().toString());
                        pObj.addProperty("type", pred.getType() != null ? pred.getType().name() : "SPIDER");
                        pObj.addProperty("x", pred.getX());
                        pObj.addProperty("y", pred.getY());
                        pObj.addProperty("z", pred.getZ());
                        pObj.addProperty("state", pred.getState() != null ? pred.getState().name() : "HUNTING");
                        pObj.addProperty("health", pred.getHealth());
                        predArray.add(pObj);
                    }
                }
            }
            String predJson = predArray.toString();
            String terrainJson = "{\"width\":" + sim.getTerrarium().getWidth()
                    + ",\"height\":" + sim.getTerrarium().getHeight()
                    + ",\"depth\":" + sim.getTerrarium().getDepth() + "}";

            if (protoJson.endsWith("}")) {
                String prefix = protoJson.substring(0, protoJson.length() - 1);
                String sep = prefix.trim().endsWith("{") ? "" : ",";
                return new StringBuilder(protoJson.length() + predJson.length() + terrainJson.length() + 32)
                        .append(prefix)
                        .append(sep)
                        .append("\"predators\":").append(predJson)
                        .append(",\"terrain\":").append(terrainJson)
                        .append('}')
                        .toString();
            }
            return protoJson;
        } catch (Exception e) {
            LOG.warn("Error serializing simulation update for " + simId + ": " + e.getMessage());
            return null;
        }
    }
}
