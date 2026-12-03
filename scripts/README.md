# 🐝 SwarmForge — Scripts, Audits & Deployment Guide

This directory contains all cross-platform operational, build, benchmarking, quality audit, localization, containerization, and cloud deployment scripts for the **SwarmForge Eusocial Insect Simulation Platform**.

All scripts maintain strict Windows (`.bat` / `.ps1`) and Linux/macOS (`.sh`) parity and are organized into functional subdirectories:

```
scripts/
├── build/                 # Maven builds, Rust JNI native builds, Javadoc, and multi-OS release packagers
├── run/                   # Operational launchers (3D Client, Web SPA, Server, Studio Editor, Compute Node, Docker)
├── test/                  # Architecture & Code Quality audits, unit test runners, JMH benchmarks, multi-client harness
├── i18n/                  # Native 5-language localization & UI audits (.ps1/.sh) + Python translation synchronizer
├── dev/                   # Developer convenience wrappers (i18n-audit.bat/.sh)
├── gcp/                   # Google Cloud Platform Compute Engine & Batch distributed orchestration
└── clean_workspace.*      # Cross-platform workspace hygiene & temporary artifact cleaner (.bat, .ps1, .sh)
```

---

## 🛡️ 1. Automated Three-Script Audit Suite (`scripts/test/` & `scripts/i18n/`)

Every structural refactoring, feature addition, or localization change is verified by three zero-defect audit suites:

| Subdirectory | Script Name | Target OS | Audited Invariants |
| :--- | :--- | :---: | :--- |
| **`test/`** | `audit-architecture-compliance.ps1` / `.sh` | Win / Linux / macOS | **Architecture & Zero-Defect Compliance (R1–R7)**: Enforces $\le 500$ lines ceiling across all `.java` files, `0` silent empty `catch` blocks, `0` duplicate class names across packages, pure stateless `*Helper`/`*Util`/`*Validator`/`*Formatter` contracts, canonical Singletons, `*Engine`/`*System`/`*Manager` consistency, and explicit `public` visibility. |
| **`test/`** | `audit-full-quality-and-naming.ps1` / `.sh` | Win / Linux / macOS | **Code Quality, Naming, Javadoc & Determinism (Q1–Q6)**: Verifies canonical naming archetypes, `0` `@Deprecated` annotations, 100% class-level Javadoc coverage, 100% English-only source comments, `0` unseeded `new Random()` or `Math.random()` in `core`/`compute`, and `0` UTF-8 mojibake corruptions. |
| **`i18n/`** | `audit-i18n-and-hardcoded-strings.ps1` / `.sh` | Win / Linux / macOS | **5-Language Localization & UI Audit (I1–I5)**: Verifies 100% key parity across `EN`, `FR`, `DE`, `ES`, `ZH` + base `messages.properties` in `editor`, `client`, and `core`, 100% `editor` $\leftrightarrow$ `client` mirror sync, 100% Web React locale parity (`locales/{lang}_part*.js`), hardcoded UI string detection, and mouse-over tooltip coverage. |
| **`root`** | `clean_workspace.bat` / `.ps1` / `.sh` | Win / Linux / macOS | **Workspace Cleaner**: Purges temporary staging directories (`dist/staging`), old logs (`logs/*.log*`), and optional Maven `target` directories. |

---

## 🚀 2. Execution & Operational Launchers (`scripts/run/`)

| Windows Script (`.bat`) | Unix Script (`.sh`) | Description |
| :--- | :--- | :--- |
| **`run-client.bat`** | **`run-client.sh`** | Launches the **Standalone 3D Client Viewer** (`swarmforge-client`). |
| **`run-client-and-server.bat`** | **`run-client-and-server.sh`** | Launches the **3D Client WITH Dedicated Server** (`swarmforge-server` + `swarmforge-client`). |
| **`run-web.bat`** | **`run-web.sh`** | Launches the **Web SPA Dashboard** on `http://localhost:5173`. |
| **`run-web-and-server.bat`** | **`run-web-and-server.sh`** | Launches the **Web SPA Dashboard WITH Dedicated Server** (`swarmforge-server` + `swarmforge-web`). |
| **`run-server.bat`** | **`run-server.sh`** | Launches the **Simulation Server** (GUI by default; supports `--nogui`, `--scenario <ID>`, `--postgres`). |
| **`run-editor.bat`** | **`run-editor.sh`** | Launches the **Standalone SwarmForge Studio Editor** (JavaFX / jMonkeyEngine, `swarmforge-editor`). |
| **`run-computenode.bat`** | **`run-computenode.sh`** | Launches a **Headless Compute Worker Node** (`swarmforge-compute`). |
| **`start-docker.bat`** | **`start-docker.sh`** | Starts PostgreSQL and Redis infrastructure via Docker Compose. |
| **`stop-docker.bat`** | **`stop-docker.sh`** | Stops and tears down Docker Compose containers. |
| **`database-status.bat`** | **`database-status.sh`** | Checks health and port status of PostgreSQL and Redis containers. |

### 🔬 Academic Research Scenarios (IDs 1 to 16)

| ID | Scenario Code | Scientific Focus |
| :---: | :--- | :--- |
| **1** | `ACAD_01_LEVY_BROWNIAN` | Lévy flight random walks vs. Brownian motion foraging optimization |
| **2** | `ACAD_02_POLYETHISM_BDI` | Age polyethism and task specialization under BDI cognitive architecture |
| **3** | `ACAD_03_NEST_MORPHOGENESIS` | 3D subterranean nest morphogenesis and thermodynamic microclimate |
| **4** | `ACAD_04_INTERSPECIFIC_COMPETITION` | Territorial inter-species competition (*Lasius niger* vs. *Linepithema humile*) *(Default)* |
| **5** | `ACAD_05_TROPHALLAXIS` | Stomodeal nutritive flux dynamics and collective trophallaxis |
| **6** | `ACAD_06_EPIDEMIOLOGY_QUARANTINE` | SIR epidemiological dynamics, self-quarantine, and allogrooming |
| **7** | `ACAD_07_ATTINE_FUNGI` | Leafcutter ant (*Atta*) mutualistic fungus-garden symbiosis |
| **8** | `ACAD_08_STIGMERGIC_PHEROMONES` | Chemical stigmergy and shortest-path maze solving |
| **9** | `ACAD_09_DULOSIS_RAID` | Dulotic slave-making raids by *Polyergus rufescens* on *Formica fusca* |
| **10** | `ACAD_10_SAVANNA_COEVOLUTION` | Thermotolerant tropical savanna adaptation (Serengeti) |
| **11** | `ACAD_11_ALPINE_THERMOREGULATION` | High-altitude cryotolerance and glycerol supercooling |
| **12** | `ACAD_12_BOREAL_SOLAR_DOMES` | Boreal forest pine-needle thatch domes and solar heat trapping |
| **13** | `ACAD_13_STEPPE_HARVESTING` | Granivory, seed de-germination, and steppe xerotolerance |
| **14** | `ACAD_14_WETLAND_FLOOD_RAFTING` | Self-assembling buoyant living rafts (*Solenopsis invicta*) |
| **15** | `ACAD_15_WASP_WILD_BEEHIVE` | Predation and colony defense: aerial wasp nest vs. wild beehive |
| **16** | `ACAD_16_APICULTURAL_APIARY` | Managed Dadant apiary, brood thermoregulation, and landscape foraging |

---

## 📦 3. Build & Multi-Platform Release Packaging (`scripts/build/`)

| Script | Target Platform | Artifacts Generated in `dist/release/` |
| :--- | :--- | :--- |
| **`deploy-release-linux.sh`** | Linux (x64) | `SwarmForge-v<version>-Linux-x64.tar.gz` & `.zip` |
| **`deploy-release-macos.sh`** | macOS (Universal) | `SwarmForge-v<version>-macOS-Universal.tar.gz` & `.zip` |
| **`deploy-release-windows.bat` / `.sh`** | Windows (x64) | `SwarmForge-v<version>-Windows-x64.zip` |
| **`deploy-release-all.bat` / `.sh`** | **Linux + macOS + Windows** | All OS bundles + `SwarmForge-v<version>-AllPlatforms.zip` + `SHA256SUMS.txt` |
| **`package-release.ps1`** | **All Platforms** (PowerShell) | Packages according to `-Platform [windows\|linux\|macos\|all]` |
| **`build-all.bat` / `.sh`** | All OS | Full Maven compilation (`mvn clean install -DskipTests`). |
| **`build-rust-native.bat` / `.sh`** | All OS | Compiles native Rust JNI SIMD libraries (`swarmforge-core`). |
| **`generate-javadoc.bat` / `.sh`** | All OS | Generates complete HTML Javadoc into `/javadoc`. |

---

## 🧪 4. Test Harnesses & Benchmarks (`scripts/test/`)

| Windows Script | Unix Script | Description |
| :--- | :--- | :--- |
| **`audit-architecture-compliance.ps1`** | **`audit-architecture-compliance.sh`** | Runs the 7-rule Architecture & Zero-Defect Compliance Audit. |
| **`audit-full-quality-and-naming.ps1`** | **`audit-full-quality-and-naming.sh`** | Runs the 6-rule Code Quality, Naming, Javadoc, Determinism & UTF-8 Audit. |
| **`test-all-in-one.bat`** | **`test-all-in-one.sh`** | Unified multi-client test bench (Server + Web clients + JavaFX Studio + Compute Node). |
| **`run-all-tests.bat`** | **`run-all-tests.sh`** | Executes the full Maven unit and integration test suite (`mvn test`). |
| **`run-benchmarks.bat`** | **`run-benchmarks.sh`** | Compiles and executes the JMH benchmark suite (`swarmforge-benchmarks`). |

---

## ☁️ 5. Google Cloud Platform Deployment (`scripts/gcp/`)

- **`deploy-gcp.sh`**: Automated deployment of the full SwarmForge cluster on GCP Compute Engine.
- **`create-infra.sh` / `start-vm.sh` / `stop-vm.sh` / `status-vm.sh`**: Lifecycle management of GCP Compute Engine VMs.
- **`sync-code.sh` / `sync-and-rebuild.sh`**: Remote source synchronization and rebuild.
- **`batch/`**: GCP Batch API job submission, monitoring, and snapshot retrieval.
