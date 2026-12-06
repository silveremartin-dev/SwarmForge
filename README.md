# SwarmForge - Eusocial Insect Simulation & Research Platform

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Java Version](https://img.shields.io/badge/Java-21-blue.svg)](https://openjdk.org/projects/jdk/21/)
[![Build Status](https://img.shields.io/badge/build-passing-brightgreen.svg)]()
[![gRPC](https://img.shields.io/badge/API-gRPC%20%7C%20REST-blue)](https://grpc.io/)

**SwarmForge** is a state-of-the-art, high-performance, academic-grade simulation platform for modeling **social and eusocial insect societies** (ants, honeybees, wasps, termites, bumblebees). Designed for computational biology, myrmecology, artificial life research, and interactive 3D ecological visualization, SwarmForge combines real-time 3D graphics (jMonkeyEngine 3.6), OpenCL/TornadoVM GPU acceleration, virtual thread multi-core processing, physics-based nest thermodynamics, dynamic weather engines, and advanced decision architectures (BDI, FSM, Neural Networks, Fuzzy Logic, Endocrine Feedback Systems).

---

## 📸 Component Showcase & Visual Editors

### 1. 3D Terrarium & World Editor
The **World Editor Pane** provides procedural voxel terrain generation (Perlin/Simplex noise), soil moisture & depth strata simulation, underground water table dynamics, subterranean cut planes, and real-time biome customization.

![SwarmForge World Editor](docs/images/real_shots/real_shot_02__diteur_de_Monde.png)

### 2. Species & Caste Parameterization Studio
The **Species Editor Pane** allows fine-grained customization of morphological, physiological, and behavioral parameters across castes (Queens, Workers, Soldiers, Drones). **100% Data-Driven Architecture**: Lifespans (in days), walking/flight speeds, egg-laying rates, stage maturation durations, Q10 thermal kinetics, mandibular biting forces (MPa), and caste protein thresholds propagate directly to the simulation engine without hardcoded defaults.

![SwarmForge Species Editor](docs/images/real_shots/real_shot_03__diteur_dEsp_ces.png)

### 3. Accessory & Associated Species Catalog
The **Accessory Species Editor** spans 18 biological categories including flora, mutualists, prey, predators, pathogens, fungi, detritivores, and commensals to model rich ecological interactions (4 predator hunting styles: `AMBUSH`, `TRAP`, `CHASE`, `SWOOP`, plus trophobiosis and $R_0$ pathogen dynamics).

![SwarmForge Accessory Species Editor](docs/images/real_shots/real_shot_04_Esp_ces_Associ_es___Commensaux.png)

### 4. Nest Architecture & Thermodynamics Generator
The **Nest Generator Pane** provides procedural 3D underground nest synthesis coupled with a **Nest Thermodynamics Engine** modeling stack-effect buoyancy ventilation, metabolic $CO_2$ dispersion, and thermal regulation across biological nest typologies.

![SwarmForge Nest Generator](docs/images/real_shots/real_shot_06_G_n_rateur_de_Nid.png)

### 5. Realistic Weather & Atmospheric Physics Editor
The **Weather Editor Pane** drives a 12-month geographic climate engine with Perlin micro-fluctuations, continuous solar diurnal curves, barometric pressure tendency equations, soil thermal inertia phase lags, and meteorological state transitions.

![SwarmForge Weather Editor](docs/images/real_shots/real_shot_05_M_t_o___Climat.png)

### 6. Interactive 3D Simulation View
Real-time simulation viewport with live agent inspection, bioluminescent pheromone trail diffusion overlays, endocrine telemetry, and population dynamics tracking.

![SwarmForge 3D Simulation](docs/images/real_shots/real_shot_01_Simulation.png)

### 7. Client Settings & System Configuration
Comprehensive configuration pane for controlling renderer options, network gRPC connection endpoints, frame rates, theme selections, and persistence preferences.

![SwarmForge Settings](docs/images/real_shots/real_shot_07_Param_tres.png)

### 8. Technical Reference & Biological Glossary
Built-in interactive documentation, domain definitions, biological equations, and ethological behavior glossary for quick reference within the studio.

![SwarmForge Technical Reference](docs/images/real_shots/real_shot_08___Glossaire___R_f_rence_Technique.png)

---

## ✨ System Architecture & Key Features

| Feature Subsystem | Technical Capabilities & Implementation |
|-------------------|------------------------------------------|
| **Biological Engine** | **100% Data-Driven Architecture** (Zero hardcoded constants). Lifespans, walking/flight speeds, oviposition rates, development stage durations (days $\rightarrow$ 1440 ticks/day), Arrhenius $Q_{10} = 2.2$ thermal kinetics, mandibular biting forces (MPa), caste protein thresholds, and stoichiometric $C:N$ (22.5:1) fungal gongylidia synthesis dynamically driven by `DefaultSpecies` & `CasteTemplate` presets. |
| **Species & Ecology Library** | High-fidelity biological profiles for *Atta*, *Apis*, *Vespula*, *Vespa*, *Reticulitermes*, *Pogonomyrmex*, *Formica*, *Aphis*, *Pieris*, *Myrmeleon*, and *Porcellio*. Nuptial flight synchronization conditioned on aerological/meteorological windows (temperature, humidity, wind shear, barometric pressure). |
| **Predator-Prey AI & Pathology** | 4 distinct hunting styles (`AMBUSH`, `TRAP`, `CHASE`, `SWOOP`), specialized raid behaviors, boss predator events, trophobiosis mutualism, Bray-Curtis Cuticular Hydrocarbon (CHC) profile discrimination, and SIR epidemic dynamics ($R_0$, incubation, grooming defense). |
| **Core Compute & Zero-Legacy DOD Engine** | **Unified Data-Oriented Design (DOD) SoA Engine** (legacy Artemis-odb completely removed): `JavaEcsEngine` backed by SIMD-vectorized `CompactDodEntityBuffer` (Morton 3D Z-order spatial compaction with $O(1)$ stable `entityId <-> slot` indirection) and **Native Rust Project Panama FFM Engine** (`RustNativeEngine` + `native/swarmforge-core-rust`) with proven 1:1 deterministic parity (`DualEngineParityDeterminismTest`). Live-synced SoA colony census (`O(1)` `getPopulation()`, zero-allocation `EntityCursor`). |
| **Intra-Tick DAG / CSE Compiler** | `TickComputationGraphExecutor` + `TickFrameCache` compile shared biophysical variables (`Q10` metabolic scaling, Tetens saturation vapor pressure deficit `VPD`, pheromone volatility, thermal stress index) into a flat topologically sorted `float[]` register array with **Common Subexpression Elimination (CSE)**, **Dead-Code Elimination (DCE)**, Kahn scheduling, and cycle rejection — evaluated once per tick with zero heap allocations. |
| **GPU Acceleration** | OpenCL / TornadoVM for 3D pheromone decay, evaporation, and gradient diffusion matrix calculations. |
| **Cognitive Architectures & Brain Plugins** | Multi-rate decision cycles in FSM Architecture (staggered 3–5 tick evaluation for perception/navigation, 1-tick for locomotion/kinematics), BDI (Belief-Desire-Intention), Fuzzy Logic, **ONNX Deep Reinforcement Learning runtime** ($d_{obs}=24, d_{act}=14$), **Dynamic Java SPI ClassLoader plugins** (`.jar`/`.class`), and **Declarative Behavior Trees** (`.sfbrain`/`.json`) hot-imported via the UI Studio. See [Cognitive Architectures & Brain Plugins](docs/COGNITIVE_ARCHITECTURES_AND_BRAIN_PLUGINS.md). |
| **Endocrine System** | Hormonal feedback loops (Juvenile Hormone, Ecdysone, Octopamine) influencing age polyethism, aggression, and task allocation. |
| **Nest Thermodynamics & Unified Voxel Grid** | Canonical `Nest` aggregate root unifying semantic topology (`Chamber`s, `Tunnel`s, Morton 3D indexing) directly with its 3D physical `NestVoxelGrid`. Models 1D Fourier thermal diffusion, Darcy-Weisbach friction head losses, stack-effect buoyancy ventilation, overburden stability, passive thermal regulation, and metabolic $CO_2$ feedback grids. |
| **Persistence Tier** | Dual-mode persistence: **PostgreSQL** relational database with automatic fallback to **H2 In-Memory** database (local standalone mode) and local **JSON Presets** (`~/.swarmforge/presets/`). |
| **State Checkpointing** | Binary GZIP compressed snapshots (`SimulationCheckpoint`) recording physical grid states and God Mode intervention journals for 100% deterministic reproducibility with path-traversal prevention (`Path.normalize()`). |
| **Weather & Climate** | Dynamic solar angle, precipitation, humidity, ambient temperature, seasonal transitions, magnetic field vectors, and Markov chain weather state transitions. |
| **Security & Protocol** | gRPC over TLS with 16 MB bounded message frames and Gzip compression, Protobuf/FlatBuffers zero-copy streaming, sliding-window WebSocket rate limiting (100 msg/s/client) with connection tracking, JWT authentication (`JwtServerInterceptor`), REST API with CORS. |

---

## 📊 High-Performance Architecture & Simulation Benchmarks

SwarmForge v2.0 utilizes **Data-Oriented Design (DOD)** memory compaction (`CompactDodEntityBuffer`), Panama FFM native Rust SIMD engine, and Morton3D spatial hashing to achieve massive scale throughput:

- **RAM Footprint Stability (Zero OOM Crashes)**:
  - **DOD & SoA Memory Buffer**: ~32 bytes/agent $\rightarrow$ **32 MB RAM for 1,000,000 agents**.
  - **Heap Allocation Overhead**: Zero GC pressure during steady-state simulation ticks via pre-allocated primitive SoA arrays, off-heap Panama FFM buffers, and `TickFrameCache`.
- **Zero-Legacy Unified Pipeline**:
  - Legacy Artemis-odb has been permanently removed in favor of the unified Java 21 DOD SoA / Native Rust FFM dual-engine SPI (`SimulationEngine`), backed by `TickComputationGraphExecutor` (DAG/CSE) and live `EntityCursor` views.

---

## 🏗️ Project Architecture & Subsystem Modules

```
SwarmForge/
├── swarmforge-core/       # Domain models, ECS simulation engine, GPU kernels, BDI AI, Nest Thermodynamics, Weather
├── swarmforge-server/     # gRPC microservices, JWT security, REST server, Persistence (PostgreSQL / H2, Redis)
├── swarmforge-editor/     # JavaFX 21 + jMonkeyEngine 3.6 Studio UI (World, Species, Weather, Nest, Accessory Editors)
├── swarmforge-client/     # Lightweight Java client SDK & visualizer
├── swarmforge-compute/    # Distributed compute node cluster agent (TornadoVM / GPU matrix tasks)
├── swarmforge-web/        # React 18 + Three.js web dashboard & gRPC-Web viewer
├── swarmforge-plugins/    # Plugin architecture and extension APIs for custom species/behaviors
└── swarmforge-benchmarks/ # JMH performance & throughput benchmark suite
```

---

## 🌐 Multi-Node Megaterrarium, Server Browser & Multiplayer

SwarmForge v2.0 includes a comprehensive distributed architecture for multi-client and multi-node simulations:
- **Megaterrarium Sharding & Border Migration**: Divide massive worlds into a $N \times M$ grid of sub-volumes across compute nodes. Seamless entity transition via `BorderMigrationSystem` and real-time boundary halo pheromone exchange via `BoundaryHaloSync`.
- **Automated FIFO Checkpoint Retention**: `CheckpointRetentionManager` manages rotating auto-checkpoints (keeping the 10 latest snapshots, capped at 500 MB) with permanent pinning for manual checkpoints.
- **Server Browser & Matchmaking Lobby**: `ServerBrowserPane` in `swarmforge-editor` provides server discovery, latency monitoring, room creation, and species deck selection.
- **Inter-Colony Diplomacy & Tribute Transfers**: `DiplomacyManager` supports alliances, declarations of war, and resource tribute convoys.
- **Dedicated Multiplayer Scenarios**: Scenarios such as `MP_01_BATTLE_ARENA_1V1`, `MP_02_COOP_TRIBUTE_TRADE`, and `MP_03_MEGATERRARIUM_4NODE_ALLIANCE` provide pre-configured competitive and cooperative game modes.

---

## 📊 High-Performance Simulation & Benchmarks (Up to 1,000,000 Entities)

SwarmForge achieves high simulation throughput via its zero-allocation **Data-Oriented Design (DOD)** memory compaction (`CompactDodEntityBuffer`, Java 21 Vector API SIMD + multi-core ForkJoin), Morton 3D spatial hashing, and off-heap **Native Rust Project Panama FFM** engine (`RustNativeEngine`).

The table below presents **real measured results** from `DualEngineBenchmark` on a 4-core Windows x64 workstation (Java 25, `1.0.0-beta.3`, multithreaded `std::thread::scope` Rust native `swarmforge_core_rust.dll` linked across all 9 C ABI symbols):

| Scale (Individuals) | Java DOD SoA (ms/tick) | Java DOD TPS | Java Agent-Updates / sec | Rust Native FFM (ms/tick) | Rust TPS | Rust Agent-Updates / sec | Relative Speedup (Rust) | Rust JVM Heap Delta |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **5,000** | 2.72 ms | 367.2 TPS | 1,835,987 /s | **0.04 ms** | **24,582.1 TPS** | **122,910,521 /s** | **+66.95x** | **0 MB** |
| **10,000** | 1.33 ms | 751.5 TPS | 7,514,615 /s | **0.05 ms** | **18,440.0 TPS** | **184,399,778 /s** | **+24.54x** | **0 MB** |
| **20,000** | 4.78 ms | 209.1 TPS | 4,181,703 /s | **0.71 ms** | **1,413.0 TPS** | **28,259,763 /s** | **+6.76x** | **0 MB** |
| **50,000** | 8.99 ms | 111.2 TPS | 5,560,894 /s | **1.99 ms** | **503.5 TPS** | **25,173,191 /s** | **+4.53x** | **0 MB** |
| **100,000** | 1.80 ms | 555.6 TPS | 55,561,729 /s | **1.02 ms** | **975.8 TPS** | **97,580,015 /s** | **+1.76x** | **0 MB** |
| **200,000** | **2.09 ms** | **477.4 TPS** | **95,476,027 /s** | 3.55 ms | 281.8 TPS | 56,365,019 /s | 0.59x | **0 MB** |
| **500,000** | 4.88 ms | 204.9 TPS | 102,435,926 /s | **1.43 ms** | **701.6 TPS** | **350,791,033 /s** | **+3.42x** | **0 MB** |
| **1,000,000** | 7.61 ms | 131.4 TPS | 131,411,225 /s | **2.73 ms** | **365.7 TPS** | **365,684,195 /s** | **+2.78x** | **0 MB** |

> *Note: Both engines run multi-threaded SoA SIMD across all 4 CPU cores. At 1,000,000 entities, `RustNativeEngine` reaches **365.7 TPS (365.7M updates/s, 2.73 ms/tick, 0 MB JVM heap)** — **2.78x faster** than `JavaEcsEngine` (**131.4 TPS, 7.61 ms/tick, ~177 MB JVM heap**).*

👉 *Full detailed multi-species breakdowns, 3D scenario benchmarks, and Headless vs GUI metrics are available in [docs/BENCHMARK_RESULTS.md](docs/BENCHMARK_RESULTS.md).*
👉 *Cloud deployment and batch execution guide on GCP available in [docs/GCP_DEPLOYMENT_GUIDE.md](docs/GCP_DEPLOYMENT_GUIDE.md).*

### 🔬 Running Performance & Benchmark Tools (`swarmforge-benchmarks`)

SwarmForge ships a dedicated `swarmforge-benchmarks` module with both **JMH micro-benchmarks** and **end-to-end macro throughput suites**:

| Benchmark Tool | Class / Script | Purpose |
| :--- | :--- | :--- |
| **JMH Micro-Benchmarks** | `scripts/test/run-benchmarks.bat` / `.sh` (`SimulationBenchmark`) | Measures tick latency, spatial queries, and core engine throughput via OpenJDK JMH |
| **Dual-Engine Java vs Rust** | `org.swarmforge.benchmarks.DualEngineBenchmark` | Compares Java 21 DOD SoA (`JavaEcsEngine`) vs Native Rust FFM (`RustNativeEngine`) from 5k to 2M entities (`--scales=... --ticks=N --engine=auto\|java\|rust`) |
| **Full Suite & Report** | `org.swarmforge.benchmarks.BenchmarkSuiteRunner` | Multi-species scaling, 3D scenarios, Headless vs GUI comparison, and Markdown report generation |
| **Unified DOD Throughput** | `org.swarmforge.benchmarks.UnifiedEcsBenchmark` | Raw 60 Hz DOD SoA throughput & heap delta across 5k–2M entities |
| **Cluster & Species Tools** | `MegaterrariumClusterBenchmark`, `SpeciesComparisonBenchmark`, `HeadlessVsGuiBenchmarkRunner` | Distributed sharding, per-species profiling, and 3D renderer overhead |

```bash
# Run the JMH benchmark suite (builds & executes swarmforge-benchmarks)
scripts\test\run-benchmarks.bat        # Windows
./scripts/test/run-benchmarks.sh       # Linux / macOS

# Run the Java vs Rust Dual-Engine comparison directly
mvn -pl swarmforge-benchmarks exec:java -Dexec.mainClass="org.swarmforge.benchmarks.DualEngineBenchmark" -Dexec.args="--scales=5000,20000,100000 --ticks=20"

# Run the Rust ↔ Java 1:1 Parity & DAG/CSE verification suites
mvn test -pl swarmforge-core -Dtest="DualEngineParityDeterminismTest,TickComputationGraphExecutorTest,ArchitectureConstitutionTest"
```

---

## 🚀 Instant Download & Quick Start

### ⚡ 1. Autonomous Standalone Release (Zero Prerequisites / No Java Needed)

For end-users, researchers, and quick exploration, download the fully bundled standalone application:

1. Download **[SwarmForge-v1.0.0-beta.1-Windows-x64-Standalone.zip](https://github.com/swarmforge/swarmforge/releases)** from the latest release.
2. Extract the archive to any folder.
3. Launch `SwarmForge.exe` (or run `Install-Shortcuts.bat` to create Desktop and Start Menu shortcuts).

> 💡 **Standalone package includes**: An embedded lightweight Java runtime (~200 MB, stripped JDK via `jpackage`), all pre-configured native libraries (LWJGL 3, jMonkeyEngine 3.6, OpenCL), sample terrarium nests, and full documentation.

### 🖥️ 2. Server / Docker / Kubernetes Release (Cross-Platform, Java Required)

For server deployments, cloud VMs (GCP, AWS, Azure), Docker, or Kubernetes clusters:

1. Download **[SwarmForge-v1.0.0-beta.1-Server-CrossPlatform.zip](https://github.com/swarmforge/swarmforge/releases)** from the latest release.
2. Extract and run:
   - **Linux / macOS**: `chmod +x run-server.sh && ./run-server.sh`
   - **Windows**: `run-server.bat`
   - **Docker**: `docker compose up -d`

> 💡 **Server package includes**: Server JAR, all dependency JARs (`/lib`), `Dockerfile`, `docker-compose.yml`, Linux and Windows launchers.
>
> ⚠️ **Requires Java 21+** installed on the target machine (no embedded JRE). Download: [https://adoptium.net/](https://adoptium.net/)

#### Why is the Standalone larger than the Server package?

| Package | Size | JRE embedded | Platform |
|---|---|---|---|
| Windows-x64-Standalone | ~650 MB | ✅ Yes (via `jpackage`, ~200 MB) | Windows x64 only |
| Server-CrossPlatform | ~480 MB | ❌ No (BYOJRE) | Linux / macOS / Windows |

The Windows Standalone is heavier **solely** because `jpackage` embeds a full stripped JRE so that end-users need no Java installation at all. The JARs inside both archives are otherwise identical.

---

### 🛠️ 2. Developer Setup & Source Compilation

#### Prerequisites
- **Java 21 LTS** or higher
- **Maven 3.9+**
- **Node.js 18+** *(optional, for web client)*
- **OpenCL / CUDA compatible GPU** *(optional, for TornadoVM hardware acceleration)*

#### Compilation & Build
```bash
# Build the entire multi-module platform
mvn clean install -DskipTests

# Or using the dedicated build scripts:
./scripts/build/build-all.sh            # Linux / macOS
scripts\build\build-all.bat             # Windows

# Package Client artifacts:
scripts\build\package_client.bat

# Compile Native Rust Acceleration (optional):
scripts\build\build-rust-native.bat

# Generate Javadoc documentation:
scripts\build\generate-javadoc.bat

# Package Standalone Release archive:
scripts\build\package-release.bat
```

### Running Components

| Component | Windows (`.bat`) | Linux / macOS (`.sh`) | Options / Notes |
| :--- | :--- | :--- | :--- |
| **Simulation Server** | `scripts\run\run-server.bat` | `./scripts/run/run-server.sh` | GUI by default. `--nogui`, `--scenario <1-16>`, `--postgres` |
| **Standalone 3D Client** | `scripts\run\run-client.bat` | `./scripts/run/run-client.sh` | `--debug`, `--nogui` |
| **3D Client + Server** | `scripts\run\run-client-and-server.bat` | `./scripts/run/run-client-and-server.sh` | Starts the server then the 3D viewer |
| **Web Client (UI only)** | `scripts\run\run-web.bat` | `./scripts/run/run-web.sh` | Served on `http://localhost:5173` |
| **Web Client + Server** | `scripts\run\run-web-and-server.bat` | `./scripts/run/run-web-and-server.sh` | Java server + Vite/Three.js web client |
| **Standalone Studio Editor** | `scripts\run\run-editor.bat` | `./scripts/run/run-editor.sh` | Standalone JavaFX 21 / jME3 Studio |
| **All-in-One Test Bench** | `scripts\test\test-all-in-one.bat` | `./scripts/test/test-all-in-one.sh` | Multi-client, scenario selector & compute node |
| **Unit & Integration Tests** | `scripts\test\run-all-tests.bat` | `./scripts/test/run-all-tests.sh` | Full Maven test suite (`mvn test`) |
| **JMH Benchmarks** | `scripts\test\run-benchmarks.bat` | `./scripts/test/run-benchmarks.sh` | Throughput & latency benchmark suite |
| **Architecture & Quality Audits** | `scripts\test\audit-architecture-compliance.ps1` | `./scripts/test/audit-architecture-compliance.sh` | Enforces ≤ 500 lines/class, zero-defect & determinism rules |

---

## 🛡️ Security & Environment Configuration

SwarmForge supports secure production deployments via environment variables:

| Variable | Description | Default Value |
|----------|-------------|---------------|
| `SWARMFORGE_JWT_SECRET` | HMAC-SHA256 Secret key for token signing | Auto-generated in-memory |
| `SWARMFORGE_ADMIN_PASSWORD` | Password for `admin` gRPC account | `admin123` |
| `SWARMFORGE_USER_PASSWORD` | Password for standard `user` account | `user123` |

---

## 📜 License & Authors

- **License:** MIT License
- **Lead Developer:** Silvère Martin-Michiellot
- **AI Co-Developer:** Gemini AI Assistant (Google DeepMind)
