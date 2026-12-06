# SwarmForge Architecture

## 1. System Overview

SwarmForge is a high-performance, GPU-accelerated, distributed multi-agent simulation platform designed for modeling complex eusocial insect colonies, dynamic ecosystems, and emergent swarm intelligence. Built on **Java 21 LTS**, it features a modular, hybrid Entity-Component-System (ECS) engine, GPU compute offloading via TornadoVM, real-time 3D visualization using jMonkeyEngine, and distributed cluster streaming via gRPC and FlatBuffers/Protobuf.

```
┌─────────────────────────────────────────────────────────────────────────────────────────────────────────┐
│                                         SwarmForge Ecosystem                                            │
├─────────────────────────────────────────────────────────────────────────────────────────────────────────┤
│                                                                                                         │
│   ┌───────────────────────────────┐     ┌───────────────────────────────┐     ┌─────────────────────┐   │
│   │   swarmforge-editor           │     │   swarmforge-web              │     │  Headless Node /    │   │
│   │   (JavaFX + jMonkeyEngine 3D) │     │   (Vite / React Dashboard)    │     │  CLI Client         │   │
│   └───────────────┬───────────────┘     └───────────────┬───────────────┘     └──────────┬──────────┘   │
│                   │                                     │                                │              │
│                   └─────────────────────────────────────┼────────────────────────────────┘              │
│                                                         │                                               │
│                                    gRPC (HTTP/2) / WebSockets / REST API                                │
│                                                         │                                               │
│   ┌─────────────────────────────────────────────────────▼───────────────────────────────────────────┐   │
│   │                                      swarmforge-server Cluster                                  │   │
│   │  ┌─────────────────────────┐    ┌──────────────────────────┐    ┌──────────────────────────┐    │   │
│   │  │ Simulation Service Host │    │ JWT Security / Auth      │    │ Metrics & Telemetry      │    │   │
│   │  │ & State Orchestrator    │    │ Interceptors             │    │ Exporter (Prometheus)    │    │   │
│   │  └────────────┬────────────┘    └──────────────────────────┘    └──────────────────────────┘    │   │
│   └───────────────┼─────────────────────────────────────────────────────────────────────────────────┘   │
│                   │                                                                                     │
│        ┌──────────┴───────────────────────────┬──────────────────────────────────┐                      │
│        │                                      │                                  │                      │
│   ┌────▼──────────────────────────────┐  ┌────▼───────────────────────────┐  ┌────▼─────────────────┐   │
│   │  swarmforge-compute               │  │  Persistence Storage          │  │  External APIs      │   │
│   │  (Distributed Worker Nodes        │  │  - PostgreSQL (World / Colony)│  │  - OpenWeatherMap   │   │
│   │   TornadoVM GPU Acceleration)     │  │  - Redis Cache                │  │  - OpenTopography   │   │
│   └───────────────────────────────────┘  └───────────────────────────────┘  └─────────────────────┘   │
└─────────────────────────────────────────────────────────────────────────────────────────────────────────┘
```

---

## 2. Module Architecture

SwarmForge is organized as a multi-module Maven project adhering to clear separation of concerns:

| Module | Core Responsibility | Key Technologies & Components |
| :--- | :--- | :--- |
| `swarmforge-core` | Simulation engine, domain models, ECS architecture, spatial indexes, ecology & AI behaviors. | Java 21, ECS Engine, Morton3D, 3D Octree, A* Pathfinder, FSM, Fuzzy Logic, RL |
| `swarmforge-server` | Distributed server, orchestration, security, multi-protocol communication, persistence. | gRPC, Protobuf/FlatBuffers, WebSockets, REST, PostgreSQL, Redis, Log4j2 |
| `swarmforge-editor` | Interactive visual studio, real-time 3D viewports, terrain/weather editors, telemetry controls. | JavaFX 21, jMonkeyEngine 3D (jME3), LWJGL3, Custom Mesh Generators, I18n |
| `swarmforge-client` | Desktop client viewer & lightweight simulation runtime launcher. | JavaFX, gRPC Client Stubs |
| `swarmforge-compute` | Headless worker node dedicated to offloading heavy tick workloads & GPU matrix execution. | TornadoVM, OpenCL/CUDA, gRPC Worker Services |
| `swarmforge-plugins` | Dynamic extension system for custom species, behaviors, and environmental disaster modules. | Java ServiceLoader / Plugin API |
| `swarmforge-benchmarks`| Microbenchmarking suite for tick latency, spatial lookups, and serialization throughput. | JMH (Java Microbenchmark Harness) |
| `swarmforge-web` | Web-based monitoring and remote control dashboard. | HTML5/JS/TS, WebSockets, gRPC-Web, Vite |

---

## 3. Core Engine Architecture (`swarmforge-core`)

### 3.1 Unified DOD SoA Engine & Hybrid Domain Model (Zero Legacy Policy)
The core engine balances object-oriented domain richness with data-oriented performance:
- **Zero Legacy Policy**: Legacy Artemis-odb has been permanently removed. The canonical domain entity `Individual` binds directly to contiguous primitive SoA arrays in `CompactDodEntityBuffer` (`bindDodSlot` / `unbindDodSlot`) and exposes zero-allocation `EntityCursor` views.
- **Live SoA Colony & Unified Nest**: `Colony` maintains a live-synced `CompactDodEntityBuffer` at birth, caste change, death, and migration (`O(1)` `getPopulation()`, zero-allocation SoA `hasQueen()` and `countByCaste()`), and `Nest` serves as the single aggregate root unifying semantic topology (`Chamber`s, `Tunnel`s, Morton 3D indexing) directly with its 3D physical `NestVoxelGrid`.
- **Intra-Tick DAG / CSE Computation Graph**: `TickComputationGraphExecutor` + `TickFrameCache` compile shared biophysical variables (`Q10` metabolic scaling, Tetens saturation vapor pressure deficit `VPD`, pheromone volatility, thermal stress index) into a flat topologically sorted `float[]` register array with Common Subexpression Elimination (CSE), Dead-Code Elimination (DCE), Kahn scheduling, and cycle rejection — evaluated once per tick with zero heap allocations.
- **Object Pooling**: Managed via `ObjectPool<T>` and `NodePool` to eliminate GC pauses during high-frequency entity spawning and pathfinding.

### 3.2 Spatial Indexing & Navigation
- **Morton 3D (Z-Order Curve Coding)**: Maps 3D coordinates `(x, y, z)` into 64-bit integer Morton codes for $O(1)$ spatial hashing and cache-coherent cell grouping.
- **3D Octree & Open-Addressing Spatial Partition**: Hierarchical spatial tree and flat hash tables for fast $O(1)$ to $O(\log N)$ range queries, raycasting, perception checks, and collision detection across 100,000+ entities.
- **A* Pathfinder**: Multi-layered 3D grid pathfinding with zero-allocation `NodePool` (ThreadLocal recycling) to eliminate GC overhead during massive concurrent path requests.
- **Simulation Event Bus**: High-throughput asynchronous event pipeline (`EventBus`) with non-blocking disk streaming and decoupled UI/telemetry broadcasting.

### 3.3 Behavioral & AI Systems
- **Finite State Machines (FSM) & Cognitive Framework**: Declarative state transitions (`FSMArchitecture`) governing individual agent behavior cycles (Foraging, Nesting, Defending, Nursing) with multi-rate decision cycles (staggered 3–5 ticks for cognitive/perception tasks, 1 tick for locomotion).
- **Dynamic Brain Plugin Subsystem (`BrainPluginRegistry`)**: Pluggable multi-paradigm cognitive runtime supporting:
  - Pre-trained deep reinforcement learning models via ONNX runtime (`.onnx`, $d_{obs}=24, d_{act}=14$).
  - Dynamic hot-loaded Java bytecode plugins (`.jar`/`.class`) via sandboxed `JavaBrainClassLoader`.
  - Declarative JSON/Behavior Tree architectures (`.sfbrain`/`.json`) via `JsonBrainArchitecture`.
  - Seamless import and registration directly through the Visual Studio UI.
- **Cuticular Hydrocarbon (CHC) Discrimination**: Bray-Curtis dissimilarity metric applied to 32-compound cuticular hydrocarbon chemical signatures for precise nestmate/conspecific/interloper recognition.
- **Arrhenius Thermal Kinetics & Ethology**: Full ECS integration of 220+ ethological capabilities modulated by voxel microclimate temperatures via the Arrhenius $Q_{10} = 2.2$ law and cold torpor triggers.
- **Ecology, Stoichiometry & Symbiosis**: Symbiotic fungus garden (*Atta*, *Macrotermes*) cultivation governed by stoichiometric $C:N$ (22.5:1) dynamics yielding gongylidia/staphylae protein bodies, aphid farming, disease propagation (`DiseaseManager`), predator-prey hunting styles, and inter-colony diplomacy.
- **Nuptial Flight Aerology**: Synchronized alate departure conditioned on real-time meteorological windows (temperature $22\text{--}30^\circ\text{C}$, relative humidity $>70\%$, wind speed $<4.5\,\text{m/s}$, rising barometric pressure trend).

### 3.4 World & Subterranean Thermodynamics
- **Dynamic Terrain & Biomes**: Procedural heightmaps (`BiomeTerrainGenerator`), water tables, soil moisture, and vegetation growth (`VegetationSystem`).
- **Subterranean Microclimate Physics**: 1D Fourier thermal diffusion equation ($\frac{\partial T}{\partial t} = \alpha \frac{\partial^2 T}{\partial z^2}$) modeling soil thermal inertia, Darcy-Weisbach friction head loss ($\Delta h = f \frac{L}{D_h} \frac{v^2}{2g}$) in ventilation tunnels, and buoyancy-driven stack-effect air exchange.
- **Excavation & Mohr-Coulomb Stability**: Dynamic nest architecture generation (`Nest`, `Chamber`, `Tunnel`, `ConstructionManager`) coupled to real-time Mohr-Coulomb shear collapse physics.

---

## 4. Server & Distributed Compute (`swarmforge-server` & `swarmforge-compute`)

### 4.1 Networking & API Layer
- **gRPC & Protobuf / FlatBuffers**: High-efficiency, bidirectional streaming API (`SimulationServiceImpl`, `AuthServiceImpl`, `LeaderboardServiceImpl`, `MatchmakingServiceImpl`) running on Java 21 Virtual Threads. Hardened with 16 MB max frame limits and Gzip stream compression.
- **WebSockets & REST**: Web-compatible real-time event streaming (`SwarmForgeWebSocketServer`) hardened with sliding-window rate limiting (100 msg/sec/client) and connection quotas, paired with REST endpoints (`RestApiServer`).
- **Prometheus Telemetry**: Real-time server performance metrics export (`MetricsServer`, `MetricsExporter`).

### 4.2 Security & Authentication
- **Unified JWT Middleware & BCrypt**: `JwtServerInterceptor`, `JwtUtil`, and `RestApiServer` enforce Bearer JWT authentication, BCrypt password verification, and strict credential checking across both gRPC and REST endpoints.
- **Path-Traversal Protection**: `SimulationSerializer` sanitizes state file paths via `Path.normalize()` and null-byte rejection.

### 4.3 GPU Acceleration (TornadoVM)
- Pheromone grid diffusion and evaporation equations are offloaded to GPU hardware using **TornadoVM** task graphs:
  ```java
  TaskGraph taskGraph = new TaskGraph("pheromones")
      .task("diffuse", PheromoneKernel::diffuse, inputGrid, outputGrid);
  ```
- Transparent fallback to parallel CPU streams when hardware acceleration is unavailable.

### 4.4 Persistence Tier & Automated Checkpoint Retention
- **PostgreSQL**: Relational storage for persistent worlds, colony profiles, user credentials, and historical telemetry.
- **H2 In-Memory Database**: Automatic fallback for offline standalone mode without external server dependencies.
- **Redis Cache**: High-speed in-memory store for session states, active leaderboard rankings, and volatile simulation updates.
- **FIFO Rotating Checkpoints (`CheckpointRetentionManager`)**: Automatically creates periodic simulation snapshots and enforces a FIFO eviction policy (keeping the latest $N=10$ snapshots, capped at 500 MB per simulation) while permanently preserving manual user checkpoints.

---

## 5. Multi-Node Distributed Architecture & Megaterrarium Sharding

### 5.1 Spatial Decomposition & Coordinate Continuity
To simulate massive megaterrariums exceeding single-machine memory or CPU capacity, the world is sharded into regular 2D/3D grid tiles $(I_x, I_y)$:
- **Master Random Seed & World-Space Coordinate Sampling**: Each compute node evaluates procedural Simplex/Perlin terrain elevation and geology using absolute world coordinates $X_{\text{global}} = I_x \times W + x, Y_{\text{global}} = I_y \times H + y$. This guarantees seamless cliff-free borders, continuous river networks, and coherent geological strata across tile edges.
- **Cross-Border Entity Migration (`BorderMigrationSystem`)**: When an individual reaches a tile perimeter ($X \ge W - 0.5$ or $Y \ge H - 0.5$), it is seamlessly removed from the source node's spatial index and handed off via high-speed gRPC streaming to the target adjacent node. 100% of biological attributes (identity, genetics, CHC profile, health, carried resources, home nest coordinates) are preserved.
- **Pheromone Boundary Halo Exchange (`BoundaryHaloSync`)**: Compute nodes exchange 2-voxel deep boundary matrices in real-time, allowing chemical trails and recruitment gradients to traverse node boundaries without interruption.
- **Fault-Tolerant Network Partitioning**: If a middle node disconnects, adjoining border cells dynamically transition to impassable barrier voxels (*dead border fallback*) to preserve entity safety, while the disconnected node's state is preserved in the database until reconnection.

### 5.2 Multiplayer Protocols, Lobbies & Diplomacy
- **Multi-Client Server Browser (`ServerBrowserPane`)**: JavaFX multiplayer hub featuring live server discovery, ping monitoring, room creation, species deck selection, and ready-check handshakes.
- **Diplomatic Protocol (`DiplomacyManager`)**: Governs inter-colony relationships (`NEUTRAL`, `ALLY`, `ENEMY`, `TRADING`), alliance proposals, declarations of war, and resource tribute convoys.
- **Dedicated Multiplayer Scenarios**: Scenarios flagged with `isMultiplayerOnly = true` (e.g., `MP_01_BATTLE_ARENA_1V1`, `MP_02_COOP_TRIBUTE_TRADE`, `MP_03_MEGATERRARIUM_4NODE_ALLIANCE`) enforce multi-node execution rules.

---

## 6. Visual Studio & Rendering (`swarmforge-editor`)

- **Dual UI Architecture**: Combines JavaFX desktop controls (`SimulationControlPanel`, `StatisticsDashboard`, `PopulationGraphPane`, `WeatherEditorPane`, `NestGeneratorPane`, `ServerBrowserPane`) with an embedded 3D viewport.
- **jMonkeyEngine 3D Rendering**: Hardware-accelerated 3D viewport featuring level-of-detail management (`LODManager`), procedural terrain rendering (`TerrainMeshGenerator`), pheromone heatmap overlays (`PheromoneVisualizer`), ant mesh instancing (`AntVisualizer`), and subterranean tunnel rendering (`TunnelVisualizer`).
- **Internationalization (I18n)**: Fully localized string management via `I18nManager`.

---

## 7. Simulation Tick Lifecycle

Each simulation tick operates through a deterministic pipeline:

```mermaid
graph TD
    A[Tick Trigger] --> B[Climate & Weather Update]
    B --> C[Environment & Water Table Cycle]
    C --> D[Pheromone Diffusion & Decay Kernel]
    D --> E[Biological & Ecological Systems Update]
    E --> F[ECS Systems Execution - Arrhenius Q10]
    F --> G[FSM & Behavior Strategy Execution]
    G --> H[Spatial Partition & Octree Rebuild]
    H --> I[Cross-Border Migration & Boundary Halo Sync]
    I --> J[Event & Telemetry Streaming gRPC/WebSocket]
    J --> K[Async Checkpoint Persistence If Scheduled]
```

---

## 8. Performance Objectives & Scaling Benchmarks

| Parameter | Target | Achieved / Design Capacity |
| :--- | :--- | :--- |
| **Simulated Entities** | 1,000,000+ Active Agents | Verified up to 1,000,000 entities with SpatialHashMap + Virtual Threads |
| **World Dimensions** | 1,000m × 1,000m × 100m | Supported with sparse Morton3D spatial maps and Megaterrarium sharding |
| **Tick Execution Rate**| 60 TPS (Ticks Per Second) | Sustained up to 500 agents on CPU 4-cores (1,131–2,333 TPS @ 100 ants, 70–96 TPS @ 500 ants) |
| **Supercolony Scale**  | 1,000,000 Agents | 0.95 TPS (~1s/tick) on CPU, scalable to >60 TPS with GPU compute nodes |
| **Streaming Latency**  | < 50 ms | Achieved via gRPC HTTP/2 bidirectional streams on Virtual Threads |

> 📖 For comprehensive benchmark metrics from 100 to 1,000,000 agents, consult [BENCHMARKS.md](BENCHMARKS.md) and [BENCHMARK_RESULTS.md](BENCHMARK_RESULTS.md).

---

## 9. Infrastructure & Containerization

- **Docker & Compose**: Production containerized multi-service configuration (`Dockerfile`, `docker-compose.yml`, `envoy.yaml`) packaging SwarmForge Server, Envoy Proxy, PostgreSQL, Redis, Compute Node, and Web UI.
- **Kubernetes**: Helm deployment charts available in `charts/` for scalable cluster orchestration.

---

## 10. Execution Modes & Deployment Topologies

SwarmForge supports 5 distinct operational topologies depending on the deployment scale, hardware setup, and network model:

```
┌────────────────────────────────────────────────────────────────────────────────────────┐
│                        SWARMFORGE TOPOLOGY MATRIX                                      │
├────────────────────────────────────────────────────────────────────────────────────────┤
│ 1. Standalone Monolith (Java Desktop)   : [Core Engine + 3D Desktop UI]                │
│ 2. Federation / Megaterrarium Matching : [Client A Terrarium] ◄─(Halo Sync)─► [Client B]│
│ 3. Distributed Compute Cluster          : [Master Server] ───► [N Compute Worker Nodes]│
│ 4. Authoritative Central Server         : [Master Simulation] ───► [N Web/3D Viewers]  │
│ 5. Web Client Standalone / Offline      : [Vite/React Dashboard + Local Kinematics]   │
└────────────────────────────────────────────────────────────────────────────────────────┘
```

### Mode 1: Standalone Monolithic Desktop (Heavy Client)
- **Topology**: Single-machine, zero network overhead.
- **Components**: `swarmforge-editor` / `swarmforge-client` executing `swarmforge-core` in-process.
- **Persistence**: Embedded H2 database and local file checkpoints.
- **Use Case**: Research labs, offline sandbox experimentation, species/world editing, and maximum tick throughput on local multi-core CPUs.

### Mode 2: Federated Multi-Terrarium & Boundary Stitching (Megaterrarium Matchmaking)
- **Topology**: Multiple player/colony terrariums coordinated by a central referee server.
- **Components**: `BoundaryHaloSync`, `BorderMigrationSystem`, `MatchmakingServiceImpl`, `LeaderboardServiceImpl`.
- **Mechanism**:
  - Each participant runs their own Terrarium tile (or spawns their own colony in an adjacent grid segment).
  - The server acts as a **referee and boundary synchronizer** ("couture de frontières"), performing real-time exchange of pheromone boundary slices (North, South, East, West) via Morton3D coordinates.
  - Individuals reaching world edges migrate seamlessly across adjacent client instances without losing health, genetic lineage, or carried resources.
- **Use Case**: Competitive colony battles (1v1 matchmaking), cooperative multi-nest alliances, and federated regional simulations.

### Mode 3: Distributed Compute Cluster (Master-Worker Grid / GPU Offloading)
- **Topology**: 1 Master Orchestrator (`SwarmForgeServer`) + $M$ Headless Compute Worker Nodes (`swarmforge-compute` / TornadoVM GPU) + $K$ Visualizer Clients.
- **Components**: `ComputeClusterManager`, `ComputeServiceGrpc`, `SparsePheromoneGrid`.
- **Mechanism**:
  - For massive worlds (100,000 to 1,000,000+ entities), heavy tasks (3D pheromone matrix diffusion, mass A* pathfinding, RL model evaluations) are offloaded to dedicated GPU worker nodes via high-speed gRPC streams.
  - The master consolidates the simulation state and broadcasts updates to connected viewing clients.
- **Use Case**: Supercolony modeling, academic supercomputer clusters, high-resolution 3D environmental grids.

### Mode 4: Authoritative Central Server & Multi-Spectator (Web / Desktop Viewers)
- **Topology**: 1 Authoritative Central Server (`SwarmForgeServer`) + $N$ Connected Viewers (`swarmforge-web` / desktop spectators).
- **Components**: `SwarmForgeWebSocketServer` (Port 8081 streaming 20 FPS JSON/Proto), `RestApiServer` (Port 51051), `SimulationServiceImpl` (gRPC Port 50051).
- **Mechanism**:
  - The simulation runs exclusively on the Java server.
  - Real-time updates (individuals, nests, weather, day/night cycles, telemetry) are multicast to all connected web dashboards and visualizers.
  - Clients send interactive control commands (Play, Pause, Speed, God Mode interventions).
- **Use Case**: Live university lectures, public dashboards, collaborative monitoring, browser-based remote control.

### Mode 5: Web Client Standalone / Offline Fallback (Light Client Sandbox)
- **Topology**: Browser-only client served via local HTTP server (`py scripts/mock_server.py` or Vite preview).
- **Components**: `swarmforge-web` with integrated lightweight kinematic fallback engine and WebGPU compute shaders.
- **Use Case**: UI/UX prototyping, frontend design testing, and immediate visualization verification without spinning up the backend infrastructure.

---

## 11. Dual-Engine SPI & Hardware-Accelerated Compute Architecture

### 11.1 Simulation Engine SPI (`org.swarmforge.core.engine`)
SwarmForge features a hot-swappable dual simulation engine architecture governed by the `SimulationEngine` Service Provider Interface (SPI):

```
                       ┌───────────────────────────────┐
                       │    SimulationEngine (SPI)     │
                       └───────────────▲───────────────┘
                                       │
                ┌──────────────────────┴──────────────────────┐
                │                                             │
   ┌────────────┴─────────────┐                 ┌─────────────┴────────────┐
   │      JavaEcsEngine       │                 │     RustNativeEngine     │
   │  (Java 21 DOD SoA SIMD)  │                 │   (Project Panama FFM)   │
   ├──────────────────────────┤                 ├──────────────────────────┤
   │ • 100% Platform Portable │                 │ • SIMD / SoA Vectorized  │
   │ • Morton3D + O(1) ID Map │                 │ • Off-Heap Zero GC Pauses│
   │ • Zero Steady-State Alloc│                 │ • 9 Direct C ABI Symbols │
   └──────────────────────────┘                 └──────────────────────────┘
```

- **`SimulationEngineFactory`**: Dynamic engine selection via `-Dswarmforge.engine=auto|java|rust` or `SWARMFORGE_ENGINE=auto|java|rust`. Defaults to `auto` (transparently links the native Rust FFM binary if present, otherwise executes Pure Java 21 DOD SoA SIMD via `CompactDodEntityBuffer`).
- **Bit-for-Bit Deterministic Parity**: Validated by the 9-test `DualEngineParityDeterminismTest` suite, proving 1:1 convergence across kinematics, 6-wall boundary reflection (including across Morton 3D spatial compaction), basal metabolism ($E_{t+1} = E_t - 0.01 \Delta t$), starvation mortality timing, despawning, multi-radius 3D Euclidean spatial queries, lifecycle reset/re-init, and 2,000-entity stress runs.

### 11.2 GPU & WebGPU Compute Kernels
1. **Subterranean Hydrology Kernel (`SubterraneanHydrologyKernel.java`)**: Aparapi / OpenCL / TornadoVM 3D finite-difference PDE solver for coupled soil moisture percolation and Fourier thermal inertia ($\frac{\partial T}{\partial t} = \alpha \nabla^2 T$, $\frac{\partial \theta}{\partial t} = K \nabla^2 \theta$).
2. **Mandibular Biomechanics Kernel (`MandibularBiomechanicsKernel.java`)**: Vectorized allometric bite force ($F_{\text{bite}} = k \cdot M^{0.67} \cdot \eta$) and cuticular stress concentration solver.
3. **WebGPU WGSL Diffusion Shader (`swarmforge-web/src/shaders/pheromoneDiffusion.js`)**: Direct browser GPU execution of continuous chemical diffusion and evaporation at 60 FPS without CPU overhead.



