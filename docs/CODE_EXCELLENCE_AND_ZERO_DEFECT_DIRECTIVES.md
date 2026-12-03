# SwarmForge — Architectural Excellence Directives, Canonical Design Patterns & Zero Defect Policy

> **Software Engineering & Architectural Baseline — SwarmForge (Java 21 LTS)**
> Standard inspired by **NASA JPL "Power of 10"** rules, **Data-Oriented Design (DOD / ECS)**, **Effective Java (3rd ed., Joshua Bloch)**, and **Domain-Driven Design (DDD)**.
> All rules within this document are **mechanically verifiable** via the three automated audit suites:
> - `scripts/test/audit-architecture-compliance.ps1` (`.sh`)
> - `scripts/test/audit-full-quality-and-naming.ps1` (`.sh`)
> - `scripts/i18n/audit-i18n-and-hardcoded-strings.ps1` (`.sh`)

---

## 🎯 1. Architectural Objective & Philosophy

A distributed simulation engine modeling eusocial insect societies at high frequency (100,000+ agents, 3D pheromone fields, subterranean thermodynamics, neuro-ethology) cannot tolerate any structural ambiguity.

The objective of this specification is to eliminate **any style drift ("one part coded one way, another part coded another way")** by enforcing:
1. **A strict taxonomy of 8 Canonical Architectural Archetypes**: Every class in the project belongs to one and only one archetype, identifiable by its name (suffix) and governed by a canonical Java 21 implementation contract (constructors, `public`/`final` modifiers, state management, concurrency).
2. **Immediate and predictable readability**: Any developer or reviewer inspecting an `*Engine`, `*System`, `*Manager`, `*Builder`, `*Factory`, `*Registry`, `*Executor`, or `*Helper` file knows exactly how it is structured, whether it holds mutable state, how it is instantiated, and what its lifecycle is.
3. **100% measurable compliance**: No purely declarative rules; every directive is checked by `scripts/audit-architecture-compliance.ps1`.

---

## 🏛️ 2. SwarmForge's 8 Canonical Archetypes

Every Java class in the project (excluding tests and `package-info.java`) must strictly adhere to one of the following **8 archetypes**:

```
Total project Java files: 676 files (559 main classes, 93 test classes, 24 package/module-info)
├── 1. Simulation Computation & Strategy (*Engine, *System, *Kernel, *Architecture, *Behavior, *Strategy)
├── 2. Orchestration, Lifecycle & Mediation (*Coordinator, *Manager, *Runner, *Controller, *Scheduler)
├── 3. Construction, Assembly & Generation (*Factory, *Builder, *Generator, *Populator)
├── 4. Registries, Persistence, Pools & Spatial Indices (*Registry, *Repository, *Pool, *Cache, *Grid, *Buffer)
├── 5. Discrete Execution, Dispatch & I/O Serialization (*Executor, *Dispatcher, *Handler, *Serializer, *Provider)
├── 6. Pure Utilities, Validation & Formatting (*Helper, *Util, *Validator, *Calculator, *Formatting)
├── 7. JavaFX Presentation & jMonkeyEngine 3D Rendering (*Pane, *Panel, *Renderer, *Visualizer, *Overlay, *Dialog, *Card)
└── 8. Domain Models, ECS Components & Events (Entities, Records, *Component, *Trait, *Event, *Snapshot, Enums)
```

---

### Archetype 1: `*Engine`, `*System`, `*Kernel` & `*Strategy` (Simulation Compute & Strategy Patterns)

#### Role & Responsibility (SRP)
Executes a biophysical law, diffusion kernel, ECS system, or cognitive policy over a discrete time step (`tick(dt)` / `processSystem()`).
- **Absolute prohibition** against confusing a simulation engine with a static utility class.
- **Zero unnecessary heap allocations** in the hot loop (`tick`, `process`, `diffuse`).
- **Zero disk or network I/O** and **zero UI (JavaFX) dependencies**.

#### Subfamilies & Mandatory Java 21 Contracts
| Suffix | GoF / DOD Pattern | Mandatory Java Contract | Canonical Example |
| :--- | :--- | :--- | :--- |
| `*Engine` (Runtime) | **Strategy / Bridge** | `public final class` implementing `SimulationEngine` (`AutoCloseable`), lifecycle `step(dt)`, `reset()`, `close()`. | `JavaEcsEngine`, `RustNativeEngine` |
| `*System` (ECS) | **ECS Data Processor** | `public class` extending `IteratingSystem`, `BaseSystem`, or `DeterministicParallelIteratingSystem` (or implementing a common `SimulationSubsystem` contract). | `EthologyEcsSystem`, `SpatialPartitioningSystem`, `SubterraneanHydrologySystem` |
| `*Kernel` (GPU / SIMD) | **Data-Parallel Kernel** | `public final class` extending TornadoVM `Kernel` or exposing pure vector methods with no mutable instance state. | `PheromoneKernel`, `MandibularBiomechanicsKernel`, `VectorSimdKernel` |
| `*Architecture`, `*Behavior`, `*Strategy` | **Strategy / State** | Explicitly implements sealed or polymorphic interface (`ReasoningArchitecture`, `Behavior`, `HuntingStrategy`). | `FSMArchitecture`, `BDIArchitecture`, `ForagingBehavior`, `AmbushStrategy` |

#### Prohibited Anti-patterns for Archetype 1
- ❌ Naming a class `*Engine` when it only contains stateless `static` methods (e.g. `HeatmapEngine`, `SoilMechanicsEngine`, `OptimalColonyPlacementEngine`, `SparsePheromoneDiffusionEngine`). If it is pure static computation, it is a `*Calculator` or `*Kernel`; if it is a simulation subsystem, it must implement the lifecycle contract.
- ❌ Naming a class `*System` when it does not inherit from an ECS system (`BaseSystem` / `IteratingSystem`) without implementing a shared subsystem interface (the legacy drift between the 17 ECS `IteratingSystem` and standalone classes like `WeatherSystem`, `VegetationSystem`, `DiapauseSystem`, etc.).
- ❌ Making an `*Engine` extend `IteratingSystem` (`SwarmNeuralDecisionEngine`) or `BaseSystem` (`HierarchicalSubstrateDecayEngine`): if it extends `BaseSystem`/`IteratingSystem`, its name must end with `*System`.

---

### Archetype 2: `*Coordinator`, `*Manager`, `*Runner` & `*Controller` (Orchestration & Lifecycle)

#### Role & Responsibility (SRP)
Orchestrates lifecycle flow (`init`, `start`, `step`, `pause`, `reset`, `shutdown`), coordinates multiple subsystems, or manages high-level state, **without directly performing low-level serialization or fine-grained numerical math**.

#### Decomposition & Naming Rules
| Suffix | Exact Role | Instantiation Rule |
| :--- | :--- | :--- |
| `*Coordinator` / `*Updater` | **Mediator**: Synchronizes pipeline stages (e.g., updating entities/environment during a tick). | Instantiated via constructor dependency injection (`public final class`). |
| `*Manager` (Domain/Server) | **Lifecycle / State Facade**: Manages a stateful subdomain (`DiplomacyManager`, `DiseaseManager`, `PredatorManager`, `CheckpointRetentionManager`). | Instance attached to `Simulation`, `Colony`, or `SwarmForgeServer` (no hidden static globals). |
| `*Manager` (UI Cross-cutting Service) | **Client Service Singleton** (`I18nManager`, `ThemeManager`, `SoundEffectManager`, `SimulationAudioManager`). | If Singleton: `public final class`, `private` constructor, `private static final T INSTANCE = new T()`, accessor `public static T getInstance()`. |
| `*Runner` | **Execution Harness**: Drives execution of a batch campaign, benchmark, or real-time loop. | `public final class` with an explicit execution lifecycle. |
| `*Controller` | **MVC / Viewport Controller**: Handles user inputs and camera/scene manipulation (`JmeCameraNavigationController`). | `public final class` taking its view or scene through constructor injection. |

#### Prohibited Anti-patterns for Archetype 2
- ❌ **Purely static fake `*Manager` classes**: `ColonyPopulationManager` and `WebSocketScenarioManager` have no instance state and only expose `static` methods with a `private` constructor. A `*Manager` must **never** be a bag of static functions (use `*Helper`, an instantiated `*Coordinator`, or an `*Executor`).
- ❌ **Accidental package-private classes**: All `*Controller` and `*Updater` classes extracted during refactoring must declare explicit visibility (`public final class` if part of the package contract or invoked across sub-packages).

---

### Archetype 3: `*Factory`, `*Builder` & `*Generator` (Creation, Assembly & Procedural Generation)

#### Role & Responsibility (SRP)
Encapsulates complex object creation, UI/3D component tree assembly, or deterministic procedural generation (terrains, nests, vegetation).

#### Strict Distinction between `*Factory`, `*Builder`, and `*Generator`
1. **`*Factory` (GoF Factory)**:
   - Creates and returns a polymorphic instance or ready-to-use entity graph (`SimulationEngineFactory`, `EcsColonyFactory`, `AtmosphereEntityFactory`).
   - Must be either a pure static factory (`public final class` + `private` constructor + `create*(...)` methods) or an immutable injectable factory (`public final class` with `private final` dependencies).
2. **`*Builder` (GoF Fluent Builder vs. View Assembler)**:
   - **GoF Domain Builder**: Accumulates parameters via fluent methods and concludes with `.build()` returning an immutable object.
   - **UI Component Assembler / 3D Mesh Assembler**: If it is a stateless static class that builds a JavaFX pane or mesh (`VoxelTerrainMeshBuilder`, `SpeciesCasteTableBuilder`, `WorldEditorViewLayoutBuilder`), it must respect a **single pattern**: `public final class`, `private` constructor (or explicit `private final` injection without mutating package-private parent fields directly).
   - **Absolute prohibition** for a `*Builder` to mutate package-private fields of a parent class via side-effects (`pane.headerBox = ...`, `pane.presetsCombo = ...`). It must **build and return** the component or a typed `record` aggregating the constructed nodes!
3. **`*Generator` (Deterministic Procedural Generator)**:
   - Generates a spatial structure (voxel terrain, nest tunnels, 3D mesh) from a `seed` and configuration parameters (`BiomeTerrainGenerator`, `NestGenerator`, `SpecializedNestVoxelGenerator`).
   - Zero dependence on `Math.random()` or an unseeded `new Random()`: the seed (`long seed` or `Random rng`) is always supplied explicitly.

---

### Archetype 4: `*Registry`, `*Repository`, `*Pool` & `*Cache` (Catalog, Persistence & Memory)

#### Role & Responsibility (SRP)
Centralizes registration, indexed lookup, transactional persistence, and leak-free memory recycling.

#### Canonical Contracts by Suffix
| Suffix | Implementation Contract | Thread-Safety & Lifecycle |
| :--- | :--- | :--- |
| `*Registry` | In-memory catalog (`SpeciesRegistry`, `BrainPluginRegistry`, `SpeciesCompatibilityRegistry`, `ColonyRegistry`). | `public final class`, internal structure `ConcurrentHashMap`, standardized methods `register(...)`, `get(id)` returning `Optional<T>`, `getAll()` returning an unmodifiable view (`Collections.unmodifiableCollection`). |
| `*Repository` | SQL database access / persistent storage (`WorldRepository`, `ColonyRepository`, `CheckpointRepository`). | `public final class`, `DatabaseManager` dependency injection, prepared statements (`PreparedStatement` in `try-with-resources`), zero business logic. |
| `*Pool` | Zero-GC object recycling (`ObjectPool<T>`, `NodePool`, `ChaseLevWorkStealingPool`). | `public final class`, methods `obtain()` / `free(T)` with mandatory reset of the object before returning to the pool. |
| `*Grid` / `*Octree` / `*Partition` / `*Buffer` | Spatial and DoD data structures (`SparsePheromoneGrid`, `Octree`, `SpatialPartition`, `OffHeapDodEntityBuffer`). | Zero temporary object allocations during spatial queries (`queryRadius`, `encode`, `decode`). |

#### Prohibited Anti-patterns for Archetype 4
- ❌ Mixing Singleton `*Registry` classes (`SpeciesRegistry.getInstance()`, `BrainPluginRegistry.getInstance()`) with purely static `*Registry` classes having implicit public constructors (`ColonyRegistry`, `SpeciesCompatibilityRegistry`). All `*Registry` implementations must be `public final class` with private constructors (or explicit singleton semantics where designated).

---

### Archetype 5: `*Executor`, `*Dispatcher`, `*Handler`, `*Serializer` & `*Provider` (Commands & I/O)

#### Role & Responsibility (SRP)
Executes a decoupled atomic action, routes an event/task to its destination, or performs external input/output (disk, network, weather/topography APIs).

#### Canonical Contracts by Suffix
1. **`*Executor` & `*Dispatcher` (Command Execution / Tasks)**:
   - Executes a bounded discrete action (`IndividualActionExecutor`, `SimulationTickExecutor`, `EthologyInteractionDispatcher`, `GpuComputeDispatcher`).
   - Must be `public final class` with a `private` constructor (if stateless) or `final` dependency injection, keeping no residual state across calls.
2. **`*Serializer` & `*Loader` (Serialization & Disk I/O)**:
   - Serializes domain models to/from binary streams, FlatBuffers, ONNX, or JSON (`FlatBuffersCheckpointSerializer`, `OnnxModelSerializer`, `NestConfigSerializer`, `EthologySpeciesLoader`).
   - **Mandatory Security**: Systematic anti-Path Traversal validation (`Path.normalize()`, rejection of null bytes `\0`), payload size ceiling (`MAX_PAYLOAD_BYTES`), and strict `ObjectInputFilter` on any `ObjectInputStream`.
   - **Naming Uniqueness**: Absolute prohibition against two classes bearing the same name `SimulationSerializer` across different modules (`org.swarmforge.core.simulation.SimulationSerializer` vs `org.swarmforge.server.persistence.SimulationSerializer`).
3. **`*Provider` (External Data Adapter)**:
   - Implements a provider interface (`WeatherProvider`, `ElevationProvider`) with explicit network timeouts and fault tolerance.
   - Prohibition against duplicate provider classes across two sub-packages (`org.swarmforge.core.world.OpenWeatherMapProvider` vs `org.swarmforge.core.world.providers.OpenWeatherMapProvider`).

---

### Archetype 6: `*Helper`, `*Util`, `*Validator` & `*Formatter` (Pure Functions & Stateless Utilities)

#### Role & Responsibility (SRP)
Provides pure, deterministic, idempotent, and 100% stateless functions (geometric calculations, SI unit formatting, constraint validation, UI assembly helpers).

#### The 4 Iron Laws of Archetype 6
Every class ending in `*Helper`, `*Util`, `*Utils`, `*Validator`, `*Calculator`, or `*Formatting` MUST strictly enforce:
1. **`public final class` Declaration**: Prevents inheritance and documents the absence of subtyping.
2. **Explicit Private Constructor (`private ClassName() {}`)**: Prevents accidental instantiation.
3. **100% `static` Methods and 0 Instance Fields**: If a class needs to store `private final SwarmForgeClient client;` or `private final WorldEditorPane pane;` as an instance field (such as `ClientScenarioExecutionHelper`, `ClientViewportInputHelper`, `WorldEditorInteractionAndInspectorHelper`, `SimulationScenarioIoHelper`), **it is NOT a `*Helper`** — it is a **`*Coordinator`** or a **`*Controller`**!
4. **Zero Mutable `static` Variables**: Only truly immutable `private static final` or `public static final` constants (`Logger`, `Pattern`, primitives, `List.of(...)`) are permitted.

---

### Archetype 7: `*Pane`, `*Panel`, `*Renderer`, `*Visualizer`, `*Dialog` & `*Card` (UI & 3D Presentation)

#### Role & Responsibility (SRP)
Displays simulation state, scientific domain editors (Species, Nests, Weather, World), and the jMonkeyEngine 3D viewport, scrupulously respecting the scientific ergonomics directives from `AGENTS.md`.

#### UI & 3D Rendering Architectural Rules
1. **Model-View Separation**: A `*Pane`, `*Renderer`, or `*Visualizer` never alters internal simulation state outside dedicated commands/events and contains no primary biophysical equations.
2. **Visibility and Encapsulation**:
   - Extracted sub-panels and renderers (`*Renderer`, `*SubPanel`, `*Card`) must be `public` (or `public final`) and communicate through clean accessors or view models (`record`), never by exposing dozens of mutable package-private fields in `WorldEditorPane` or `SwarmForgeClient`.
3. **I18n, Tooltip, SI Unit, and CSS Theme Compliance**:
   - Zero hardcoded text: dynamic binding via `I18nManager.getInstance().createStringBinding(...)`.
   - Zero raw `ticks` displayed to the user: systematic conversion to real-world metric units (`s`, `min`, `h`, `days`, `years`, `°C`, `mm`, `g`, `%`, etc.).
   - Zero hardcoded background or text colors in Java (`setStyle("-fx-background-color: #18181b")` strictly prohibited): exclusive reliance on CSS classes in `dark-theme.css` and `light-theme.css`.
   - Explicit confirmation (`Alert.AlertType.CONFIRMATION`) on any deletion action.

---

### Archetype 8: Domain Models, `*Component`, `*Trait`, `*Event` & `record` (Data & Entities)

#### Role & Responsibility (SRP)
Represents biological domain state (`Individual`, `Colony`, `Species`, `Nest`, `Terrarium`), ECS data components (`*Component`), snapshots (`*Snapshot`), and events (`*Event`).

#### Mandatory Java 21 Standards
1. **Systematic Use of Java 21 `record`** for all Data Transfer Objects (DTOs), immutable events, spatial keys, preset configurations, and evaluation results (`SpeciesConfigSnapshot`, `SimulationEngineInfo`, `TerrariumCell`, `Genome`).
2. **Domain Model Uniqueness (Zero Legacy Policy)**:
   - Absolute prohibition against retaining two classes sharing the exact same name for the same concept (e.g. `org.swarmforge.core.domain.Genome` vs `org.swarmforge.core.genetics.Genome`).
3. **Pure ECS Components (`*Component`)**:
   - An Artemis/DOD `*Component` exclusively contains data fields (primitives or bitpacks like `EndocrineBitpackComponent`, `CompactPathogenBitmaskComponent`) and direct accessors/mutators, with zero orchestration logic.

---

## 🛡️ 3. The 10 Zero Defect Rules (Inspired by NASA JPL "Power of 10")

| # | Excellence Rule | Threshold / Invariant | Automated Check |
| :--- | :--- | :--- | :--- |
| **R1** | **Strict Class Size Ceiling** | **$\le 500$ lines** per `.java` file (strict `\n` line count). No monolithic "God" classes. | `audit-architecture-compliance.ps1` (Section 1) |
| **R2** | **Zero Silent Exception Masking** | **0 empty `catch (...) {}` blocks** (even with a simple `// ignore` comment). Any caught exception must be logged (`log.debug`/`log.warn`), restore interruption (`Thread.currentThread().interrupt()`), or be rethrown. | `audit-architecture-compliance.ps1` (Section 2) |
| **R3** | **Zero Class Name Collisions** | **0 duplicate `ClassName`** across project packages (`Genome`, `SimulationSerializer`, `OpenWeatherMapProvider` must have unique, unambiguous names). | `audit-architecture-compliance.ps1` (Section 3) |
| **R4** | **Purity of `*Helper` & `*Util`** | Every `*Helper` / `*Util` / `*Validator` is `public final class`, has a `private` constructor, 0 instance fields, and 100% static methods. | `audit-architecture-compliance.ps1` (Section 4) |
| **R5** | **Singleton Homogeneity** | Every Singleton exposing `getInstance()` is `public final class`, has a `private` constructor and a `private static final T INSTANCE` field. | `audit-architecture-compliance.ps1` (Section 5) |
| **R6** | **Consistency of `*Engine` & `*System`** | No purely static `*Engine` or `*Manager`; no `*Engine` extending `BaseSystem`/`IteratingSystem` without ending with `*System`. | `audit-architecture-compliance.ps1` (Section 6) |
| **R7** | **Explicit Visibility & Encapsulation** | No accidental top-level package-private classes resulting from quick extractions, nor UI fields mutated directly from outside their class. | `audit-architecture-compliance.ps1` (Section 7) |
| **R8** | **Zero Allocation in Hot Loop** | No unnecessary allocations in per-agent loops at 60 Hz; use `Morton3D`, `SpatialPartition`, `ObjectPool`, and pre-allocated buffers. | JMH Benchmarks & DOD Review |
| **R9** | **Reproducible Determinism** | All procedural or stochastic simulation generation uses a `Random` instance seeded by the scenario seed (`seed`), never uncontrolled `Math.random()`. | Determinism Tests |
| **R10**| **Light/Dark Theme Parity & I18n** | Zero hardcoded background/text hex colors in `setStyle(...)`; 100% of UI strings externalized in `messages_*.properties`. | `audit-architecture-compliance.ps1` (Section 8) |

---

## 🔍 4. Automated Three-Script Audit Tooling

Compliance of the entire repository with this specification can be verified at any time using the three cross-platform audit suites at the project root:

```powershell
# 1. Architecture & Zero-Defect Compliance Audit (R1-R7)
powershell -ExecutionPolicy Bypass -File scripts/test/audit-architecture-compliance.ps1 -StrictExitCode

# 2. Full Code Quality, Naming, Javadoc, Determinism & UTF-8 Encoding Audit (Q1-Q6)
powershell -ExecutionPolicy Bypass -File scripts/test/audit-full-quality-and-naming.ps1 -StrictExitCode

# 3. Universal 5-Language Localization, Hardcoded Strings & UI Tooltip Audit (I1-I5)
powershell -ExecutionPolicy Bypass -File scripts/i18n/audit-i18n-and-hardcoded-strings.ps1
```

On Linux / macOS:
```bash
./scripts/test/audit-architecture-compliance.sh --strict
./scripts/test/audit-full-quality-and-naming.sh --strict
./scripts/i18n/audit-i18n-and-hardcoded-strings.sh
```

These scripts mechanically inspect all `.java`, `.properties`, and Web `.js` files across the project and generate a quantitative report detailing compliance with rules **R1 to R10**, quality gates **Q1 to Q6**, localization gates **I1 to I5**, and the **8 Canonical Archetypes**.
