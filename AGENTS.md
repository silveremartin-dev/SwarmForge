# AGENTS.md - SwarmForge Agent Guidelines, Epistemic Rigor & Zero-Defect Directives

## 🎯 1. Project Objective & Core Philosophy

**SwarmForge** is a state-of-the-art, high-performance, academic-grade simulation platform for modeling **social and eusocial insect societies** (ants, honeybees, wasps, termites, bumblebees, etc.).

### Key Directives & Standards:
1. **Academic Rigor & Scientific Fidelity**:
   - The primary goal of SwarmForge is to produce simulation results that align closely with **empirical research, sociobiology, and biological reality** (myrmecology, melittology, entomology, behavioral ecology, and biochemistry).
   - Although the platform includes visual gamification features, interactive 3D editors, and visual studio components for accessibility, **scientific validity and academic rigor take absolute priority**.
   - All mathematical, physical, and biological models—such as chemical pheromone diffusion matrices, endocrine feedback loops, spatial navigation, caste differentiation, trophallaxis, nest architecture, and epidemiological dynamics—must be grounded in real-world biological mechanisms.

2. **Professional & Enterprise Quality**:
   - Every artifact produced (source code, architecture documentation, API schemas, microservices, GPU kernels, unit tests, and Javadoc) must meet the **highest professional software engineering and scientific standards**.
   - Avoid crude placeholders, trivialized toy algorithms, or overly simplified heuristics when implementing core domain logic.

---

## 🏗️ 2. Architectural Overview & Technical Stack

SwarmForge is designed as a modular, high-throughput, distributed simulation system using modern technologies:

| Subsystem | Module | Key Technologies & Responsibilities |
| :--- | :--- | :--- |
| **Core Engine** | `swarmforge-core` | Java 21 LTS, Hybrid ECS Architecture, Morton3D spatial hashing ($O(1)$ lookups), 3D Octree ($O(\log N)$ range queries), BDI / FSM / Fuzzy / RL cognitive architectures, Endocrine system, Pheromone diffusion kernels. |
| **Distributed Server** | `swarmforge-server` | gRPC over TLS, Protobuf / FlatBuffers zero-copy streaming, JWT authentication, PostgreSQL persistence, Redis cache, Prometheus telemetry export. |
| **Visual Studio Editor** | `swarmforge-editor` | JavaFX 21 + jMonkeyEngine 3.6 (3D viewport), LWJGL3, procedural voxel terrain/nest generators, species editor studio, real-time telemetry panels. |
| **3D Standalone Client** | `swarmforge-client` | Dedicated desktop 3D viewer and multiplayer observer client. |
| **Compute Worker** | `swarmforge-compute` | Headless worker nodes offloading heavy simulation tick execution & GPU matrix math (TornadoVM / OpenCL). |
| **Extension API** | `swarmforge-plugins` | Dynamic plugin loading mechanism for custom species, behaviors, and environmental disaster modules. |
| **Benchmarking** | `swarmforge-benchmarks`| JMH suite measuring tick latency, spatial query performance, and serialization throughput. |
| **Web Dashboard** | `swarmforge-web` | React 18, Three.js 3D web viewer, WebSockets / gRPC-Web control panel. |

---

## ⚡ 3. The Computational ROI Filter & Hot-Loop Performance

Before adding any new parameter, behavior, or simulation subsystem, evaluate its **Computational ROI**:

$$\text{Computational ROI} = \frac{\text{Emergent Impact on Sociobiology, Ethology & Colony Dynamics}}{\text{CPU & Memory Complexity per Tick}}$$

- **High ROI (MUST HAVE)**: $O(1)$ or $O(\log N)$ spatial and biochemical formulations (via `Morton3D`, `Octree`, `SpatialPartition`, bitpacked ECS components, and SIMD kernels) driving foraging efficiency, caste polyethism, trophallaxis, or nest morphogenesis.
- **Low ROI (REJECT)**: Unbounded $O(N^2)$ all-pairs agent scans or heavy per-tick heap allocations producing unobservable outputs.
- **Zero Allocation in Hot Loops**: Ensure zero GC pause spikes during 60 Hz simulation ticks by utilizing pre-allocated buffers, primitive arrays, and `ObjectPool<T>`.

---

## 🔒 4. Determinism, Seeded PRNG & Randomness Directives

- **Strict Reproducible Determinism**: Identical initial scenario conditions and master seeds (`scenario.getSeed()`, `simulation.getRandom()`) MUST produce reproducible simulation trajectories.
- **Prohibition of Unseeded Random in Simulation Core & Compute**:
  - The use of unseeded `new Random()` or `Math.random()` is **STRICTLY PROHIBITED** across all simulation engines, ECS systems, domain traits, kernels, and procedural terrain/nest generators in `swarmforge-core` and `swarmforge-compute`.
  - All stochastic operations (foraging Lévy flights, mortality rolls, cave-in checks, epidemiological transmission, procedural voxel generation) MUST use an explicit seeded `Random` instance anchored to the simulation/scenario seed.
  - In UI screens (`swarmforge-editor`, `swarmforge-client`), `new Random()` or `Math.random()` is permitted ONLY for explicit user button actions (e.g., rolling a new seed into a text field) or purely cosmetic visual effects.

---

## 🔬 5. Biological Domain & Simulation Modeling

When extending or modifying the simulation engine, strictly adhere to the following biological domains:

1. **Taxonomic & Social Scope**:
   - **Formicidae (Ants)**: Leafcutter fungus farming, army ant bivouacs, Weaver ant nest building, honeydew aphid farming, inter-colony warfare.
   - **Apidae (Honeybees & Bumblebees)**: Waggle dance spatial communications, hexagonal comb building, thermoregulation, brood nursing, queen mandibular pheromones.
   - **Vespidae (Wasps)**: Paper nest construction, predatory foraging, larval salivary reward feedback.
   - **Isoptera (Termites)**: Fungus comb vaults, mound airflow thermoregulation, protozoan gut symbiosis, caste plasticity.

2. **Caste Polymorphism & Social Organization**:
   - **Social Structures**: Monogyne, Polygyne, Oligogyne, and Gamergate hierarchy transitions.
   - **Castes**: Queens, Workers (Minor, Media, Major/Soldier), Drones, Eggs, Larvae, Pupae.
   - **Endocrine System Feedback**: Hormonal control loops (Juvenile Hormone, Ecdysone, Octopamine) regulating age polyethism, aggression levels, and task allocation.

3. **Environment & Spatial Dynamics**:
   - 3D spatial grids with elevation, subterranean strata, soil moisture, water tables, and dynamic weather (temperature, humidity, precipitation, solar vector).
   - Chemical communication via multi-channel 3D pheromone fields with diffusion, decay, and evaporation equations.

---

## 📄 6. Technical Documentation Standard & In-Code Javadoc Mandate

- **Strict English Language Requirement**: ALL `README.md` files, technical documentation (`docs/*.md`), architectural specifications, Javadoc comments, and source code comments (`// ...`) MUST be written strictly in **English**.
- **Mandatory 100% Class-Level & Public API Javadoc**:
  - Every Java class, interface, record, and enum MUST have a comprehensive class-level Javadoc comment (`/** ... */`) explaining its architectural role, biological/physical context, and mathematical formulations.
  - Public methods and domain models must document parameters, return values, and SI/metric units.

---

## 🎨 7. UI/UX, Internationalization (5 Languages) & Parameter Rigor Directives

Whenever creating or modifying any UI components across editors, clients, panels, or web dashboards, you MUST automatically enforce the following standards:

1. **Systematized Mouse-Over Tooltips & Glossary Alignment**:
   - **EVERY SINGLE** UI parameter, label, slider, combo box, and input field must have a comprehensive mouse-over tooltip.
   - Tooltips must contain a complete label title, a clear biological or physical description (aligned with the Glossary tab), and its precise operational effect in the simulation.
2. **Explicit Real Metric Temporal Units (No Raw Ticks in UI)**:
   - **DO NOT display raw `ticks` in any UI parameter or label.**
   - All durations, lifespans, incubation periods, and rates in the UI must be expressed in standard human-readable metric time units (`ms`, `s`, `min`, `h`, `days`, `years`).
   - **Single Location Rule**: There is **ONLY ONE** designated location in the entire suite—the Simulation Settings tab—where the user configures the simulation tick step duration (e.g. `1 tick = 0.1 s`). Everywhere else, the UI presents metric temporal units and performs conversion internally to simulation ticks.
3. **Explicit & Systematized Metric Units Everywhere**:
   - Every numerical or physical parameter in the UI must explicitly display its SI / metric unit of measurement (`°C`, `mm`, `m`, `cm`, `g`, `g/m²`, `ind/m²`, `km/h`, `ppm`, `µT`, `ms`, `s`, `min`, `h`, `days`, `years`, `%`, `MPa`, etc.).
4. **No Truncated Labels (`...`)**:
   - Ensure label layout columns have sufficient minimum/preferred width (`ColumnConstraints` set to 240–260px or `USE_PREF_SIZE`) and text wrapping enabled so labels are NEVER cut off or truncated with `...`.
5. **Parameter-to-Simulation Integrity**:
   - Every parameter exposed in the UI must correspond to an active, functional variable used in the `swarmforge-core` simulation engine or domain models. No ghost or orphaned UI parameters.
6. **Complete 5-Language Internationalization (i18n: EN, FR, DE, ES, ZH)**:
   - All user-facing text strings across all modules (`swarmforge-editor`, `swarmforge-client`, `swarmforge-core`, and `swarmforge-web/src/i18n/locales/`) must be externalized across all 5 supported languages (`EN`, `FR`, `DE`, `ES`, `ZH`) plus the default fallback bundle (`messages.properties`), and dynamically bound to locale changes via I18n bindings.
   - `swarmforge-editor` and `swarmforge-client` resource bundles must remain 100% synchronized.
7. **Explicit Confirmation on Delete Actions**:
   - Every single UI button executing a deletion or destructive action (caste, species, preset, nest, simulation, resource, etc.) MUST display an explicit JavaFX confirmation dialog (`Alert.AlertType.CONFIRMATION`) requiring user validation before processing the removal.
8. **Integrated Searchable Help & Documentation**:
   - Complex editor panes must consolidate reference material, glossaries, and pedagogical documentation directly into a dedicated, searchable UI tab rather than relying on external popup dialogs.
9. **Minimal CSS Overrides & Seamless Light/Dark Theme Parity**:
   - Do NOT use hardcoded inline background colors or text colors (e.g. `-fx-background-color: #18181b`, `#1e2230`, `-fx-text-fill: #38bdf8`, `#00d4ff`) inside Java UI code (`setStyle`).
   - UI components, card panes (`card-pane`), card titles (`card-title`), chart holders (`chart-holder`), tooltips (`.tooltip`), and notification overlays (`NotificationOverlay` / `.toast-banner` / `.toast-label`) MUST rely on standard CSS classes in `dark-theme.css` and `light-theme.css`.
   - Light Theme MUST render standard light backgrounds (`#f8fafc` / `#ffffff`) with dark text (`#0f172a`) without dark blue boxes or unreadable overlays; Dark Theme MUST render standard dark anthracite with light text.

---

## 🏛️ 8. Canonical Architectural Archetypes & 10 Zero-Defect Rules

All Java source files across the repository must strictly comply with **`docs/CODE_EXCELLENCE_AND_ZERO_DEFECT_DIRECTIVES.md`**, which enforces:
1. **8 Canonical Archetypes**:
   - `*Engine`, `*System`, `*Kernel`, `*Architecture`, `*Behavior`, `*Strategy` (Simulation Compute & Strategy)
   - `*Coordinator`, `*Manager`, `*Runner`, `*Controller`, `*Updater` (Orchestration & Lifecycle)
   - `*Factory`, `*Builder`, `*Generator` (Construction & Seeded Procedural Generation)
   - `*Registry`, `*Repository`, `*Pool`, `*Grid`, `*Octree`, `*Partition`, `*Buffer` (Catalogs, Persistence & DoD Memory)
   - `*Executor`, `*Dispatcher`, `*Handler`, `*Serializer`, `*Loader`, `*Provider` (Discrete Commands & Secure I/O)
   - `*Helper`, `*Util`, `*Validator`, `*Calculator`, `*Formatter`, `*Formatting` (Pure Stateless Functions: `public final class`, `private` constructor, `0` instance fields)
   - `*Pane`, `*Panel`, `*Renderer`, `*Visualizer`, `*Overlay`, `*Dialog`, `*Card` (JavaFX UI & jMonkeyEngine 3D Presentation)
   - Domain Models, `record`, `*Component`, `*Trait`, `*Event`, `*Snapshot`, `enum` (Entities & ECS Data)
2. **Strict Class Size Ceiling ($\le 500$ Lines)**:
   - No `.java` file across the repository (production or test) may exceed **500 lines**. Complex classes must be decomposed into cohesive sub-components.
3. **Zero Silent Exception Swallowing**:
   - Empty `catch (...) {}` blocks are strictly forbidden. Every caught exception must be logged, restore thread interruption status, or be rethrown.
4. **Zero Duplicate Class Names Across Packages**:
   - Every top-level class name across all modules must be globally unique across the repository.

---

## 🗑️ 9. Code Cleanliness Directive: Ban on `@Deprecated`, Backward-Compatible Shims, Aliases & Dead Code

1. **Strict Ban on `@Deprecated`, Backward-Compatible Overloads, Forwarding Shims, Aliases & Dead Code**:
   - It is **strictly forbidden** to retain obsolete, superseded, duplicated, or conflicting code by annotating classes or methods with `@Deprecated`, keeping backward-compatible overloads, creating forwarding shims/wrappers/aliases, or leaving dead unreferenced classes/methods in the repository.
2. **Immediate and Complete Deletion**:
   - When an engine, system, helper, or biological formulation is superseded, merged, or identified as a redundant duplicate, **the obsolete code must be immediately and permanently deleted** from the repository.
3. **Exhaustive Upstream & Downstream Refactoring**:
   - Whenever obsolete code is deleted or a signature evolves, all callers, registries, factories, serializers, and unit tests must be updated immediately to reference the single canonical API.
4. **Dedicated Temporal & SI Unit Classes Mandate**:
   - All calendar/time conversions and physical/SI unit conversions MUST pass exclusively through the project's dedicated temporal and unit helper classes (zero inline time or unit conversion literals inside simulation kernels or engines).

---

## 🎯 10. The Tri-Pronged Calibration, Literature Grounding & Zero-Overfitting Directive

During all biological calibration, scenario validation, and bug fixing phases, every constant and equation in the codebase MUST follow a strict three-tier epistemic hierarchy (zero undocumented magic constants left in code):
1. **Published Literature Equations & Constants First**: Every equation and biological/physical constant must be sourced directly from peer-reviewed literature and documented with citations and SI units.
2. **Registered Parametric Deviations**: Where literature lacks a closed-form equation for discrete 3D/ECS mesh scales, the closure formulation, physical units, and divergence rationale must be explicitly registered.
3. **Category A / B / C Discipline**:
   - **Category A (Algorithmic, Biomechanical & Dimensional Bugs — Mandatory Fix)**: Fixes for physical unit mismatches (e.g., $\text{m/s}$ vs. $\text{cm/s}$, seconds vs. ticks $\Delta t$, $\text{mg}$ vs. $\text{g}$), formula transcription errors, off-by-one errors, or spatial coordinate misalignments.
   - **Category B (Universally Invariant Biological & Physical Constants — Registered)**: Calibration of biophysical constants (e.g., Q10 metabolic scaling, Fickian pheromone diffusion coefficients, allometric scaling exponents) that hold universally across scenarios and species according to peer-reviewed entomological literature.
   - **Category C (Ad-Hoc Scenario Hacks & Overfitting — Strictly Forbidden)**: Injecting scenario-specific conditional hacks or magic numbers to force a particular academic scenario outcome is strictly prohibited.

---

## 🛠️ 11. Automated Code Quality, Static Analysis (ArchUnit/PMD/SpotBugs/JaCoCo), i18n & Multi-OS Script Parity Directives

1. **Mandatory Static Analysis & Automated Audit Suite**:
   Every structural refactoring, new feature addition, UI change, or codebase maintenance pass MUST pass both the Maven static analysis suite and the three automated zero-defect audit scripts:
   - **Maven Static Analysis & Architecture Constitution**:
     - **ArchUnit** (`mvn test -pl swarmforge-core -Dtest=ArchitectureConstitutionTest`): enforces zero `@Deprecated`, zero unseeded `Math.random()`, strict `core` vs. UI separation, and `final` pure helper contracts at bytecode level.
     - **PMD & CPD** (`mvn pmd:pmd pmd:cpd`): detects dead/unused private methods, fields, local variables, formal parameters, and duplicated code blocks ($\ge 100$ tokens).
     - **SpotBugs** (`mvn spotbugs:spotbugs` / `mvn spotbugs:check`): bytecode-level bug, nullability, and dead-store static analysis.
     - **JaCoCo** (`mvn verify`): code coverage reporting.
   - **1. Architecture & Zero-Defect Compliance Audit (`scripts/test/audit-architecture-compliance.ps1` / `.sh`)**:
     - Enforces the $\le 500$ lines ceiling across all `.java` files (R1), zero silent exception swallowing (R2), zero duplicate class names across packages (R3), pure stateless `*Helper` / `*Util` / `*Validator` / `*Formatter` contracts (`public final class`, `private` constructor, zero instance fields) (R4), canonical Singleton contracts (R5), `*Engine` / `*System` / `*Manager` structural consistency (R6), and explicit `public` top-level visibility (R7).
     - Execute via: `powershell -ExecutionPolicy Bypass -File scripts/test/audit-architecture-compliance.ps1 -StrictExitCode` (Windows) or `./scripts/test/audit-architecture-compliance.sh --strict` (Linux/macOS).
   - **2. Comprehensive Code Quality, Naming, Javadoc, Determinism & Encoding Audit (`scripts/test/audit-full-quality-and-naming.ps1` / `.sh`)**:
     - Verifies canonical naming archetypes (Q1), zero `@Deprecated` annotations (Q2), 100% class-level Javadoc coverage (Q3), strict English-only source code comments (Q4), zero unseeded `new Random()` or `Math.random()` calls in `swarmforge-core` and `swarmforge-compute` (Q5), and zero UTF-8 mojibake/encoding corruptions (Q6).
     - Execute via: `powershell -ExecutionPolicy Bypass -File scripts/test/audit-full-quality-and-naming.ps1 -StrictExitCode` (Windows) or `./scripts/test/audit-full-quality-and-naming.sh --strict` (Linux/macOS).
   - **3. Universal 5-Language Localization, Hardcoded Strings & UI Tooltip Audit (`scripts/i18n/audit-i18n-and-hardcoded-strings.ps1` / `.sh`)**:
     - Verifies 100% key parity across all 6 resource bundles (`messages.properties`, `en`, `fr`, `de`, `es`, `zh`) in `swarmforge-editor`, `swarmforge-client`, and `swarmforge-core` (I1), 100% mirror parity between `editor` and `client` (I2), 100% 5-language key parity in `swarmforge-web/src/i18n/locales/` (I3), hardcoded UI string scanning (I4), and interactive control tooltip coverage (I5).
     - Execute via: `powershell -ExecutionPolicy Bypass -File scripts/i18n/audit-i18n-and-hardcoded-strings.ps1` (Windows) or `./scripts/i18n/audit-i18n-and-hardcoded-strings.sh` (Linux/macOS).

2. **Strict Cross-Platform Script Parity (Windows PowerShell/Batch & Linux/macOS Bash) & Directory Organization**:
   - **Mandatory Dual-OS Parity**: Every operational, build, test, benchmark, or audit script MUST maintain strict cross-platform parity with both a Windows version (`.ps1` and/or `.bat`) and a POSIX Linux/macOS Bash version (`.sh`). Creating a standalone Windows-only or Linux-only operational script is strictly prohibited.
   - **Strict Subdirectory Categorization (`scripts/`)**: No ad-hoc or temporary refactoring scripts may be left at the root of `scripts/` (other than `clean_workspace.*` and `README.md`) or the project root. All scripts must reside in their designated functional subdirectory:
     - `scripts/build/`: Compilation, native Rust JNI builds, Javadoc generation, and standalone multi-OS release packagers (`package-release.ps1`, `deploy-release-*`).
     - `scripts/run/`: Desktop GUI launchers (Client, Editor, Server, Web, Compute Node) and Docker Compose lifecycles.
     - `scripts/test/`: Architecture compliance audits (`audit-architecture-compliance.ps1` / `.sh`), full code quality & determinism audits (`audit-full-quality-and-naming.ps1` / `.sh`), unit tests, and JMH benchmarks.
     - `scripts/i18n/`: Native PowerShell/Bash localization & UI audits (`audit-i18n-and-hardcoded-strings.ps1` / `.sh`) and the Python 5-language synchronizer (`i18n_validator_and_translator.py`).
     - `scripts/dev/`: Developer convenience wrappers (`i18n-audit.bat` / `.sh`).
     - `scripts/gcp/`: Google Cloud Platform Batch and Compute Engine cluster automation.

---

## 🤖 12. AI Agent Operating Rules & Directives

Whenever assisting with design, refactoring, feature implementation, or bug fixes:
1. **Automatic Adherence to Principles**:
   - Automatically preserve and uphold all scientific, architectural, UI/UX, and zero-defect directives in **all** interactions without requiring explicit reminders from the user.
2. **Code Standards**:
   - Write idiomatic Java 21+ code utilizing modern features (Virtual Threads, Records, Sealed Interfaces, Pattern Matching).
   - Run the three automated audit scripts (`audit-architecture-compliance`, `audit-full-quality-and-naming`, `audit-i18n-and-hardcoded-strings`) after structural or UI changes to guarantee zero regression.
3. **Documentation & Tests**:
   - Keep architectural documentation (`docs/ARCHITECTURE.md`, `docs/CODE_EXCELLENCE_AND_ZERO_DEFECT_DIRECTIVES.md`, `README.md`, `AGENTS.md`, `scripts/README.md`) in sync with codebase changes.
