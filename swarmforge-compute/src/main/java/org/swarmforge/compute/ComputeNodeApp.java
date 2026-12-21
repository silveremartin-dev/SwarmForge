/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.compute;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.StatusRuntimeException;
import io.grpc.netty.shaded.io.grpc.netty.GrpcSslContexts;
import io.grpc.netty.shaded.io.grpc.netty.NettyChannelBuilder;
import io.grpc.netty.shaded.io.netty.handler.ssl.util.InsecureTrustManagerFactory;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.swarmforge.protocol.grpc.ComputeServiceGrpc;
import org.swarmforge.protocol.grpc.SimulationServiceGrpc;
import org.swarmforge.protocol.grpc.*;

import java.io.IOException;
import java.net.InetAddress;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * SwarmForge Compute Node - Distributed Worker
 * Headless node that registers with a server and processes simulation tasks.
 * Supports GPU acceleration (via PheromoneKernel if enabled).
 */
public class ComputeNodeApp {

    private static final Logger LOG = LoggerFactory.getLogger(ComputeNodeApp.class);

    private final String nodeId;
    private final String serverHost;
    private final int serverPort;
    private final int myPort;
    private final int workerThreads;
    private final boolean gpuEnabled;

    private Server server;
    private ManagedChannel channel;
    private SimulationServiceGrpc.SimulationServiceBlockingStub stub;

    private ScheduledExecutorService heartbeatExecutor;
    private volatile boolean registered = false;
    private final AtomicInteger consecutiveConnectFailures = new AtomicInteger(0);

    public ComputeNodeApp(String serverHost, int serverPort, int myPort, int workerThreads, boolean gpuEnabled) {
        this.nodeId = "node-" + UUID.randomUUID().toString().substring(0, 8);
        this.serverHost = serverHost;
        this.serverPort = serverPort;
        this.myPort = myPort;
        this.workerThreads = workerThreads;
        this.gpuEnabled = gpuEnabled;
    }

    public void start() throws IOException, InterruptedException {
        printBanner();

        LOG.info("Starting compute node: " + nodeId);
        LOG.info("Listening on port: " + myPort);
        LOG.info("Main Server: " + serverHost + ":" + serverPort);
        LOG.info("Worker threads: " + workerThreads);
        LOG.info("GPU acceleration: " + (gpuEnabled ? "ENABLED" : "DISABLED"));

        // 1. Start gRPC Server
        server = ServerBuilder.forPort(myPort)
                .addService(new ComputeServiceImpl())
                .build()
                .start();

        // 2. Connect to Main Server
        connectToServer();

        // 3. Register
        registerWithServer();

        // 4. Heartbeat & Auto-Registration Loop
        startHeartbeat();
        Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown));

        LOG.info("Compute node ready. Waiting for tasks...");
        server.awaitTermination();
    }

    synchronized void connectToServer() {
        if (channel != null && !channel.isShutdown()) {
            channel.shutdownNow();
        }
        if ("true".equalsIgnoreCase(System.getenv("ENABLE_TLS"))) {
            try {
                channel = NettyChannelBuilder.forAddress(serverHost, serverPort)
                        .sslContext(GrpcSslContexts.forClient()
                                .trustManager(InsecureTrustManagerFactory.INSTANCE)
                                .build())
                        .maxInboundMessageSize(16 * 1024 * 1024)
                        .build();
            } catch (Exception e) {
                LOG.warn("Failed to configure TLS client channel, falling back to plaintext: {}", e.getMessage());
                channel = ManagedChannelBuilder.forAddress(serverHost, serverPort)
                        .usePlaintext()
                        .maxInboundMessageSize(16 * 1024 * 1024)
                        .build();
            }
        } else {
            channel = ManagedChannelBuilder.forAddress(serverHost, serverPort)
                    .usePlaintext()
                    .maxInboundMessageSize(16 * 1024 * 1024)
                    .build();
        }
        stub = SimulationServiceGrpc.newBlockingStub(channel).withCompression("gzip");
    }

    void registerWithServer() {
        if (channel == null || channel.isShutdown() || channel.isTerminated()) {
            connectToServer();
        } else {
            channel.resetConnectBackoff();
        }
        int failures = consecutiveConnectFailures.get();
        if (failures == 0) {
            LOG.info("Registering with server at {}:{}...", serverHost, serverPort);
        }
        try {
            String hostIp = "127.0.0.1";
            try {
                hostIp = InetAddress.getLocalHost().getHostAddress();
            } catch (Exception ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("ComputeNodeApp").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
            String myHost = System.getenv().getOrDefault("COMPUTE_HOST", System.getenv().getOrDefault("MY_HOST", hostIp));
            String myAddress = myHost + ":" + myPort;
            RegisterNodeResponse response = stub.withDeadlineAfter(8, TimeUnit.SECONDS).registerNode(
                    RegisterNodeRequest.newBuilder()
                            .setNodeId(nodeId)
                            .setAddress(myAddress)
                            .setPort(myPort)
                            .setHasGpu(gpuEnabled)
                            .build());

            if (response.getSuccess()) {
                registered = true;
                consecutiveConnectFailures.set(0);
                LOG.info("Registered successfully with server as {} ({})", nodeId, myAddress);
                startHeartbeat();
            } else {
                LOG.warn("Registration rejected by server, will retry...");
            }
        } catch (StatusRuntimeException e) {
            int attempt = consecutiveConnectFailures.incrementAndGet();
            if (attempt == 1 || attempt % 6 == 0) {
                LOG.warn("Waiting for server at {}:{} ({})", serverHost, serverPort, e.getStatus().getCode());
            }
        } catch (Exception e) {
            int attempt = consecutiveConnectFailures.incrementAndGet();
            if (attempt == 1 || attempt % 6 == 0) {
                LOG.warn("Waiting for server at {}:{} ({})", serverHost, serverPort, e.getMessage());
            }
        }
    }

    private synchronized void startHeartbeat() {
        if (heartbeatExecutor != null && !heartbeatExecutor.isShutdown()) {
            return;
        }
        heartbeatExecutor = Executors.newSingleThreadScheduledExecutor();
        heartbeatExecutor.scheduleAtFixedRate(this::sendHeartbeat, 5, 5, TimeUnit.SECONDS);
    }

    public boolean isRegistered() {
        return registered;
    }

    private void shutdown() {
        LOG.info("Shutting down compute node...");
        if (heartbeatExecutor != null) {
            heartbeatExecutor.shutdown();
        }
        if (channel != null) {
            channel.shutdown();
        }
        if (server != null) {
            server.shutdown();
        }
    }

    private void printBanner() {
        System.out.println("""
                +------------------------------------------------------+
                |       SWARMFORGE COMPUTE NODE                        |
                +------------------------------------------------------+
                |  Node ID: %-34s |
                |  Port:    %-34d |
                +------------------------------------------------------+
                """.formatted(nodeId, myPort));
    }

    private void sendHeartbeat() {
        if (!registered) {
            registerWithServer();
            return;
        }
        if (stub == null) return;
        try {
            double systemCpuLoad = com.sun.management.OperatingSystemMXBean.class.isInstance(
                    java.lang.management.ManagementFactory.getOperatingSystemMXBean())
                    ? ((com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean()).getCpuLoad()
                    : 0.2;
            float cpuLoad = (float) Math.max(0.0, systemCpuLoad);
            stub.withDeadlineAfter(3, TimeUnit.SECONDS).sendHeartbeat(HeartbeatRequest.newBuilder()
                    .setNodeId(nodeId)
                    .setCpuLoad(cpuLoad)
                    .setGpuLoad(gpuEnabled ? 0.1f : 0.0f)
                    .setTasksCompleted(1)
                    .build());
        } catch (Exception e) {
            LOG.warn("Server connection lost ({}), waiting to re-register...", e.getMessage());
            registered = false;
            consecutiveConnectFailures.set(1);
        }
    }

    // === Service Implementation ===

    private final ThreadLocal<org.swarmforge.core.engine.CompactDodEntityBuffer> tickScratchBuffer =
            ThreadLocal.withInitial(() -> new org.swarmforge.core.engine.CompactDodEntityBuffer(256));

    class ComputeServiceImpl extends ComputeServiceGrpc.ComputeServiceImplBase {
        @Override
        public void processTick(ProcessTickRequest request,
                StreamObserver<ProcessTickResponse> responseObserver) {
            int n = request.getIndividualsCount();
            ProcessTickResponse.Builder response = ProcessTickResponse.newBuilder();
            if (n > 0) {
                org.swarmforge.core.engine.CompactDodEntityBuffer buf = tickScratchBuffer.get();
                buf.clear();
                buf.ensureCapacity(n);
                for (int i = 0; i < n; i++) {
                    var indState = request.getIndividuals(i);
                    var pos = indState.getPosition();
                    buf.spawnUnchecked(null, null, null, pos.getX(), pos.getY(), pos.getZ());
                    buf.heading[i] = indState.getHeading();
                    buf.health[i] = indState.getHealth();
                    buf.energy[i] = indState.getEnergy();
                    if (!indState.getAlive()) {
                        buf.despawnSlot(i);
                    }
                }
                buf.stepParallel(org.swarmforge.core.util.SimulationTimeConverter.STEP_60HZ_SECONDS,
                        1024f, 1024f, 256f, workerThreads);
                for (int i = 0; i < n; i++) {
                    var indState = request.getIndividuals(i);
                    response.addUpdates(IndividualDelta.newBuilder()
                            .setId(indState.getId())
                            .setPosition(Vec3.newBuilder().setX(buf.posX[i]).setY(buf.posY[i]).setZ(buf.posZ[i]))
                            .setHeading(buf.heading[i])
                            .setHealth(buf.health[i])
                            .setEnergy(buf.energy[i])
                            .setAlive(buf.alive[i] != 0)
                            .build());
                }
            }
            responseObserver.onNext(response.build());
            responseObserver.onCompleted();
        }

        @Override
        public void processPheromones(PheromoneTaskRequest request,
                StreamObserver<PheromoneTaskResponse> responseObserver) {
            try {
                int total3dElements = (request.getWidth() > 0 && request.getHeight() > 0 && request.getDepth() > 0)
                        ? (request.getWidth() * request.getHeight() * request.getDepth() * 8)
                        : Math.max(1, request.getPheromonesCount());
                int size = Math.max(total3dElements, request.getPheromonesCount());
                LOG.info("Processing pheromones RPC task (" + size + " elements)...");
                float[] data = new float[size];
                int pCount = request.getPheromonesCount();
                for (int i = 0; i < pCount; i++) {
                    data[i] = request.getPheromones(i);
                }
                float[] result = new float[size];

                if (org.swarmforge.core.simulation.gpu.GpuComputeDispatcher.isGpuEnabled() != gpuEnabled) {
                    org.swarmforge.core.simulation.gpu.GpuComputeDispatcher.setGpuEnabled(gpuEnabled);
                }
                org.swarmforge.core.simulation.gpu.GpuComputeDispatcher.dispatchPheromoneCompute(
                        request.getWidth(), request.getHeight(), request.getDepth(),
                        8, data, result, 0.1f, 0.01f);

                PheromoneTaskResponse.Builder builder = PheromoneTaskResponse.newBuilder()
                        .setSuccess(true);
                for (float f : result) {
                    builder.addNewPheromones(f);
                }

                responseObserver.onNext(builder.build());
                responseObserver.onCompleted();
            } catch (Throwable t) {
                LOG.error("Error in processPheromones: {}", t.getMessage(), t);
                responseObserver.onError(io.grpc.Status.INTERNAL.withDescription(t.toString()).withCause(t).asRuntimeException());
            }
        }

        @Override
        public void processPathfinding(PathfindingRequest request,
                StreamObserver<PathfindingResponse> responseObserver) {
            int sx = request.getStart().getX(), sy = request.getStart().getY(), sz = request.getStart().getZ();
            int gx = request.getGoal().getX(), gy = request.getGoal().getY(), gz = request.getGoal().getZ();
            int w = request.getTerrainWidth() > 0 ? request.getTerrainWidth() : Math.max(sx, gx) + 1;
            int h = request.getTerrainHeight() > 0 ? request.getTerrainHeight() : Math.max(sy, gy) + 1;
            int d = request.getTerrainDepth() > 0 ? request.getTerrainDepth() : Math.max(sz, gz) + 1;
            byte[] walkable = request.getTerrainWalkable().toByteArray();

            PathfindingResponse.Builder resp = PathfindingResponse.newBuilder();
            java.util.List<int[]> path = run3dAStar(sx, sy, sz, gx, gy, gz, w, h, d, walkable);
            resp.setSuccess(!path.isEmpty());
            for (int[] p : path) {
                resp.addPath(Vec3i.newBuilder().setX(p[0]).setY(p[1]).setZ(p[2]));
            }
            responseObserver.onNext(resp.build());
            responseObserver.onCompleted();
        }

        private java.util.List<int[]> run3dAStar(int sx, int sy, int sz, int gx, int gy, int gz,
                                                 int w, int h, int d, byte[] walkable) {
            int maxNodes = 8192;
            java.util.PriorityQueue<long[]> open = new java.util.PriorityQueue<>(java.util.Comparator.comparingLong(a -> a[1]));
            java.util.Map<Long, Float> gScore = new java.util.HashMap<>();
            java.util.Map<Long, Long> cameFrom = new java.util.HashMap<>();
            java.util.Set<Long> closed = new java.util.HashSet<>();
            long startKey = org.swarmforge.core.spatial.Morton3D.encode(Math.max(0, sx), Math.max(0, sy), Math.max(0, sz));
            long goalKey = org.swarmforge.core.spatial.Morton3D.encode(Math.max(0, gx), Math.max(0, gy), Math.max(0, gz));
            gScore.put(startKey, 0f);
            open.add(new long[]{startKey, (long) (Math.hypot(gx - sx, Math.hypot(gy - sy, gz - sz)) * 1000f)});
            int[][] dirs = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
            int expanded = 0;
            while (!open.isEmpty() && expanded++ < maxNodes) {
                long cur = open.poll()[0];
                if (cur == goalKey) {
                    java.util.List<int[]> res = new java.util.ArrayList<>();
                    Long node = cur;
                    while (node != null) {
                        res.add(new int[]{org.swarmforge.core.spatial.Morton3D.decodeX(node),
                                org.swarmforge.core.spatial.Morton3D.decodeY(node),
                                org.swarmforge.core.spatial.Morton3D.decodeZ(node)});
                        node = cameFrom.get(node);
                    }
                    java.util.Collections.reverse(res);
                    return res;
                }
                if (!closed.add(cur)) continue;
                int cx = org.swarmforge.core.spatial.Morton3D.decodeX(cur);
                int cy = org.swarmforge.core.spatial.Morton3D.decodeY(cur);
                int cz = org.swarmforge.core.spatial.Morton3D.decodeZ(cur);
                float curG = gScore.getOrDefault(cur, Float.POSITIVE_INFINITY);
                for (int[] dir : dirs) {
                    int nx = cx + dir[0], ny = cy + dir[1], nz = cz + dir[2];
                    if (nx < 0 || nx >= w || ny < 0 || ny >= h || nz < 0 || nz >= d) continue;
                    if (walkable.length > 0) {
                        int idx = (nz * h + ny) * w + nx;
                        if (idx < walkable.length && walkable[idx] == 0) continue;
                    }
                    long nk = org.swarmforge.core.spatial.Morton3D.encode(nx, ny, nz);
                    if (closed.contains(nk)) continue;
                    float ng = curG + 1.0f;
                    if (ng < gScore.getOrDefault(nk, Float.POSITIVE_INFINITY)) {
                        cameFrom.put(nk, cur);
                        gScore.put(nk, ng);
                        float f = ng + (float) Math.hypot(gx - nx, Math.hypot(gy - ny, gz - nz));
                        open.add(new long[]{nk, (long) (f * 1000f)});
                    }
                }
            }
            return java.util.List.of();
        }
    }

    public static void main(String[] args) {
        String host = System.getenv().getOrDefault("SERVER_HOST", "localhost");
        int serverPort = 50051;
        try {
            String sp = System.getenv("SERVER_PORT");
            if (sp != null && !sp.isBlank()) serverPort = Integer.parseInt(sp);
        } catch (Exception ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("ComputeNodeApp").debug("Suppressed diagnostic: {}", ignored.getMessage()); }

        int myPort = 50052;
        try {
            String mp = System.getenv("COMPUTE_PORT");
            if (mp == null || mp.isBlank()) mp = System.getenv("MY_PORT");
            if (mp != null && !mp.isBlank()) myPort = Integer.parseInt(mp);
        } catch (Exception ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("ComputeNodeApp").debug("Suppressed diagnostic: {}", ignored.getMessage()); }

        // 1. Initialize EnginePreferences from args / system env
        org.swarmforge.core.engine.EnginePreferences.applyCommandLineArgs(args);

        int threads = org.swarmforge.core.engine.EnginePreferences.getThreadCount();
        boolean gpu = org.swarmforge.core.engine.EnginePreferences.getSelectedAccelerationMode() == org.swarmforge.core.engine.ComputeAccelerationMode.GPU_ACCELERATED
                || "true".equalsIgnoreCase(System.getenv("GPU_ENABLED"));

        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if (arg.startsWith("--host=")) {
                    host = arg.substring("--host=".length());
                } else if (arg.startsWith("--port=")) {
                    try { serverPort = Integer.parseInt(arg.substring("--port=".length())); } catch (Exception ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("ComputeNodeApp").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
                } else if (arg.startsWith("--my-port=")) {
                    try { myPort = Integer.parseInt(arg.substring("--my-port=".length())); } catch (Exception ignored) { /* handled */ org.slf4j.LoggerFactory.getLogger("ComputeNodeApp").debug("Suppressed diagnostic: {}", ignored.getMessage()); }
                } else {
                    switch (arg) {
                        case "--host" -> { if (i + 1 < args.length) host = args[++i]; }
                        case "--port" -> { if (i + 1 < args.length) serverPort = Integer.parseInt(args[++i]); }
                        case "--my-port" -> { if (i + 1 < args.length) myPort = Integer.parseInt(args[++i]); }
                        case "--threads", "--engine", "--accel" -> { if (i + 1 < args.length) i++; }
                        case "--gpu", "--cpu", "--rust", "--java", "--single-core", "--multi-core", "--monocoeur", "--multicoeur" -> {}
                        case "--help", "-h" -> {
                            printHelp();
                            return;
                        }
                    }
                }
            }
        }

        // Re-read updated thread count and GPU flag after arguments iteration
        threads = org.swarmforge.core.engine.EnginePreferences.getThreadCount();
        if (org.swarmforge.core.engine.EnginePreferences.getSelectedAccelerationMode() == org.swarmforge.core.engine.ComputeAccelerationMode.GPU_ACCELERATED) {
            gpu = true;
        }

        try {
            ComputeNodeApp node = new ComputeNodeApp(host, serverPort, myPort, threads, gpu);
            node.start();
        } catch (Exception e) {
            LOG.error("ComputeNodeApp fatal startup failure: {}", e.getMessage(), e);
        }
    }

    private static void printHelp() {
        System.out.println("""
                +------------------------------------------------------+
                |        SWARMFORGE COMPUTE NODE - HELP                |
                +------------------------------------------------------+
                |  Usage: java -jar swarmforge-compute.jar [OPTIONS]   |
                +------------------------------------------------------+
                |  Cluster Network Options:                            |
                |    --host <addr>      Server hostname (default: localhost)
                |    --port <num>       Server gRPC port (default: 50051)
                |    --my-port <num>    Listening port for worker (default: 50052)
                |                                                      |
                |  Compute Engine & Acceleration Options:              |
                |    --engine <auto|java|rust> Engine backend selector |
                |    --rust / --java           Shortcut engine flags   |
                |    --accel <auto|gpu|cpu>    Hardware compute accel  |
                |    --gpu / --cpu             Shortcut accel flags    |
                |    --threads <N>             Worker thread count     |
                |    --single-core / --monocoeur Force 1 worker thread |
                |    --multi-core / --multicoeur Max available cores   |
                |    --help, -h                Show this help message  |
                +------------------------------------------------------+
                """);
    }
}
