# SwarmForge — Directives d'Excellence Architecturale, Patrons de Conception Canoniques & Politique Zéro Défaut

> **Référentiel d'Ingénierie Logicielle & d'Architecture — SwarmForge (Java 21 LTS)**
> Standard inspiré des règles **NASA JPL "Power of 10"**, du **Data-Oriented Design (DOD / ECS)**, d'**Effective Java (3e éd., Joshua Bloch)** et du **Domain-Driven Design (DDD)**.
> Toutes les règles de ce document sont **vérifiables mécaniquement** via le script d'audit automatisé `scripts/audit-architecture-compliance.ps1`.

---

## 🎯 1. Objectif & Philosophie Architecturale

Un moteur de simulation distribué modélisant des sociétés d'insectes eusociaux à haute fréquence (100 000+ agents, champs de phéromones 3D, thermodynamique souterraine, neuro-éthologie) ne peut tolérer aucune ambiguïté structurelle.

L'objectif de ce référentiel est d'éliminer **toute dérive de style (« un bout codé d'une manière, un autre bout d'une autre manière »)** en imposant :
1. **Une taxonomie stricte en 8 Archétypes Architecturaux** : Chaque classe du projet appartient à un et un seul archétype identifiable dès son nom (suffixe) et régi par un contrat d'implémentation Java 21 canonique (constructeurs, modificateurs `public`/`final`, gestion d'état, concurrence).
2. **Une lisibilité immédiate et prévisible** : Un développeur ou auditeur qui ouvre n'importe quel fichier `*Engine`, `*System`, `*Manager`, `*Builder`, `*Factory`, `*Registry`, `*Executor` ou `*Helper` sait exactement comment il est construit, s'il possède un état mutable, comment il s'instancie et quel est son cycle de vie.
3. **Une conformité mesurable à 100 %** : Aucune règle purement déclarative ; chaque directive est contrôlée par `scripts/audit-architecture-compliance.ps1`.

---

## 🏛️ 2. Les 8 Archétypes Canoniques de SwarmForge

Chaque classe Java du projet (hors tests et `package-info.java`) doit se conformer strictement à l'un des **8 archétypes** suivants :

```
Total des fichiers Java du projet : 676 fichiers (559 classes principales, 93 classes de test, 24 package/module-info)
├── 1. Stratégie de Calcul & Simulation (*Engine, *System, *Kernel, *Architecture, *Behavior, *Strategy)
├── 2. Orchestration, Cycle de Vie & Médiation (*Coordinator, *Manager, *Runner, *Controller, *Scheduler)
├── 3. Construction, Assemblage & Génération (*Factory, *Builder, *Generator, *Populator)
├── 4. Registres, Persistance, Pools & Index Spatiaux (*Registry, *Repository, *Pool, *Cache, *Grid, *Buffer)
├── 5. Exécution Discrète, Dispatch & Sérialisation I/O (*Executor, *Dispatcher, *Handler, *Serializer, *Provider)
├── 6. Utilitaires Purs, Validation & Formatage (*Helper, *Util, *Validator, *Calculator, *Formatting)
├── 7. Présentation JavaFX & Rendu 3D jMonkeyEngine (*Pane, *Panel, *Renderer, *Visualizer, *Overlay, *Dialog, *Card)
└── 8. Modèles de Domaine, Composants ECS & Événements (Entities, Records, *Component, *Trait, *Event, *Snapshot, Enums)
```

---

### Archétype 1 : `*Engine`, `*System`, `*Kernel` & `*Strategy` (Calcul de Simulation & Patrons Stratégie)

#### Rôle & Responsabilité (SRP)
Exécute une loi biophysique, un noyau de diffusion, un système ECS ou une politique cognitive sur un pas de temps (`tick(dt)` / `processSystem()`).
- **Interdiction absolue** de confondre un moteur de simulation avec une classe utilitaire statique.
- **Zéro allocation mémoire superflue** dans la boucle chaude (`tick`, `process`, `diffuse`).
- **Zéro I/O disque ou réseau** et **zéro dépendance UI (JavaFX)**.

#### Sous-familles & Contrats Java 21 obligatoires
| Suffixe | Patron GoF / DOD | Contrat Java obligatoire | Exemple canonique |
| :--- | :--- | :--- | :--- |
| `*Engine` (Runtime) | **Strategy / Bridge** | `public final class` implémentant `SimulationEngine` (`AutoCloseable`), cycle `step(dt)`, `reset()`, `close()`. | `JavaEcsEngine`, `RustNativeEngine` |
| `*System` (ECS) | **ECS Data Processor** | `public class` dérivant de `IteratingSystem`, `BaseSystem` ou `DeterministicParallelIteratingSystem` (ou implémentant un contrat commun `SimulationSubsystem`). | `EthologyEcsSystem`, `SpatialPartitioningSystem`, `SubterraneanHydrologySystem` |
| `*Kernel` (GPU / SIMD) | **Data-Parallel Kernel** | `public final class` dérivant de TornadoVM `Kernel` ou exposant des méthodes vectorielles pures sans état d'instance mutable. | `PheromoneKernel`, `MandibularBiomechanicsKernel`, `VectorSimdKernel` |
| `*Architecture`, `*Behavior`, `*Strategy` | **Strategy / State** | Implémente explicitement l'interface scellée ou polymorphe (`ReasoningArchitecture`, `Behavior`, `HuntingStrategy`). | `FSMArchitecture`, `BDIArchitecture`, `ForagingBehavior`, `AmbushStrategy` |

#### Anti-patterns interdits sur l'Archétype 1
- ❌ Appeler `*Engine` une classe qui ne contient que des méthodes `static` sans état (ex. `HeatmapEngine`, `SoilMechanicsEngine`, `OptimalColonyPlacementEngine`, `SparsePheromoneDiffusionEngine`). Si c'est un calcul statique pur, c'est un `*Calculator` ou `*Kernel` ; si c'est un sous-système de simulation, il doit implémenter le contrat de cycle de vie.
- ❌ Appeler `*System` une classe qui n'hérite pas d'un système ECS (`BaseSystem` / `IteratingSystem`) sans implémenter une interface commune de sous-système (dérive actuelle entre les 17 `IteratingSystem` ECS et les 10 classes autonomes `WeatherSystem`, `VegetationSystem`, `DiapauseSystem`, etc.).
- ❌ Faire hériter un `*Engine` de `IteratingSystem` (`SwarmNeuralDecisionEngine`) ou de `BaseSystem` (`HierarchicalSubstrateDecayEngine`) : s'il dérive de `BaseSystem`/`IteratingSystem`, son nom doit se terminer par `*System`.

---

### Archétype 2 : `*Coordinator`, `*Manager`, `*Runner` & `*Controller` (Orchestration & Cycle de Vie)

#### Rôle & Responsabilité (SRP)
Orchestre le flux de vie (`init`, `start`, `step`, `pause`, `reset`, `shutdown`), coordonne plusieurs sous-systèmes ou gère un état transverse de haut niveau, **sans effectuer directement de sérialisation bas niveau ni de mathématique granulaire**.

#### Règles de Découpage & de Nommage
| Suffixe | Rôle exact | Règle d'instanciation |
| :--- | :--- | :--- |
| `*Coordinator` / `*Updater` | **Mediator** : Synchronise les étapes d'un pipeline (ex. mise à jour entités/environnement lors d'un tick). | Instancié par injection de dépendances dans le constructeur (`public final class`). |
| `*Manager` (Domaine/Serveur) | **Lifecycle / State Facade** : Gère un sous-domaine à état (`DiplomacyManager`, `DiseaseManager`, `PredatorManager`, `CheckpointRetentionManager`). | Instance attachée à `Simulation`, `Colony` ou `SwarmForgeServer` (jamais de variables globales statiques cachées). |
| `*Manager` (Service Transverse UI) | **Singleton de Service Client** (`I18nManager`, `ThemeManager`, `SoundEffectManager`, `SimulationAudioManager`). | Si Singleton : `public final class`, constructeur `private`, champ `private static final T INSTANCE = new T()`, accesseur `public static T getInstance()`. |
| `*Runner` | **Execution Harness** : Pilote l'exécution d'une campagne batch, d'un benchmark ou d'une boucle temps réel. | `public final class` avec cycle d'exécution explicite. |
| `*Controller` | **MVC / Viewport Controller** : Gère les entrées utilisateur et la caméra/scène (`JmeCameraNavigationController`). | `public final class` prenant sa vue ou scène par constructeur. |

#### Anti-patterns interdits sur l'Archétype 2
- ❌ **Faux `*Manager` purement statiques** : `ColonyPopulationManager` et `WebSocketScenarioManager` n'ont aucun état d'instance et n'exposent que des méthodes `static` avec constructeur `private`. Un `*Manager` ne doit **jamais** être un sac de fonctions statiques (utiliser `*Helper`, `*Coordinator` instancié ou `*Executor`).
- ❌ **Classes package-private accidentelles** : Tous les `*Controller` et `*Updater` extraits lors de refactorings doivent déclarer explicitement leur visibilité (`public final class` s'ils font partie du contrat de package ou s'ils sont appelés entre sous-packages).

---

### Archétype 3 : `*Factory`, `*Builder` & `*Generator` (Création, Assemblage & Génération Procédurale)

#### Rôle & Responsabilité (SRP)
Encapsule la construction d'objets complexes, l'assemblage d'arbres de composants UI/3D ou la génération procédurale déterministe (terrains, nids, flores).

#### Distinction Stricte entre `*Factory`, `*Builder` et `*Generator`
1. **`*Factory` (Fabrique GoF)** :
   - Crée et retourne une instance polymorphe ou un graphe d'entités prêt à l'emploi (`SimulationEngineFactory`, `EcsColonyFactory`, `AtmosphereEntityFactory`).
   - Doit être soit une fabrique statique pure (`public final class` + constructeur `private` + méthodes `create*(...)`), soit une fabrique injectable immuable (`public final class` avec dépendances `private final`).
2. **`*Builder` (Constructeur Fluide GoF vs Assembleur de Vue)** :
   - **Builder GoF de Domaine** : Accumule des paramètres via des méthodes fluides et termine par `.build()` retournant un objet immuable.
   - **Assembleur de Composants UI / Mesh 3D** : S'il s'agit d'une classe statique sans état qui assemble un panneau JavaFX ou un maillage (`VoxelTerrainMeshBuilder`, `SpeciesCasteTableBuilder`, `WorldEditorViewLayoutBuilder`), il doit respecter **un patron unique** : `public final class`, constructeur `private` (ou injection explicite `private final` sans jamais muter directement les champs package-private du parent).
   - **Interdiction absolue** pour un `*Builder` de modifier par effet de bord des champs package-private d'une classe parente (`pane.headerBox = ...`, `pane.presetsCombo = ...`). Il doit **construire et retourner** le composant ou un `record` typé regroupant les nœuds construits !
3. **`*Generator` (Générateur Procédural Déterministe)** :
   - Produit une structure spatiale (terrain voxel, galeries de nid, maillage 3D) à partir d'une graine (`seed`) et de paramètres (`BiomeTerrainGenerator`, `NestGenerator`, `SpecializedNestVoxelGenerator`).
   - Zéro dépendance à `Math.random()` ou à un `new Random()` non semé : la graine (`long seed` ou `Random rng`) est toujours passée explicitement.

---

### Archétype 4 : `*Registry`, `*Repository`, `*Pool` & `*Cache` (Catalogue, Persistance & Mémoire)

#### Rôle & Responsabilité (SRP)
Centralise l'enregistrement, la recherche indexée, la persistance transactionnelle et le recyclage mémoire sans fuite.

#### Contrats Canoniques par Suffixe
| Suffixe | Contrat d'implémentation | Thread-Safety & Cycle de vie |
| :--- | :--- | :--- |
| `*Registry` | Catalogue en mémoire (`SpeciesRegistry`, `BrainPluginRegistry`, `SpeciesCompatibilityRegistry`, `ColonyRegistry`). | `public final class`, structure interne `ConcurrentHashMap`, méthodes normalisées `register(...)`, `get(id)` retournant `Optional<T>`, `getAll()` retournant une vue non modifiable (`Collections.unmodifiableCollection`). |
| `*Repository` | Accès base de données SQL / stockage persistant (`WorldRepository`, `ColonyRepository`, `CheckpointRepository`). | `public final class`, injection de `DatabaseManager`, requêtes préparées (`PreparedStatement` dans `try-with-resources`), zéro logique métier. |
| `*Pool` | Recyclage d'objets Zéro-GC (`ObjectPool<T>`, `NodePool`, `ChaseLevWorkStealingPool`). | `public final class`, méthodes `obtain()` / `free(T)` avec réinitialisation obligatoire de l'objet avant remise dans le pool. |
| `*Grid` / `*Octree` / `*Partition` / `*Buffer` | Structures de données spatiales et DoD (`SparsePheromoneGrid`, `Octree`, `SpatialPartition`, `OffHeapDodEntityBuffer`). | Zéro allocation d'objets temporaires lors des requêtes spatiales (`queryRadius`, `encode`, `decode`). |

#### Anti-patterns interdits sur l'Archétype 4
- ❌ Mélanger des `*Registry` Singletons (`SpeciesRegistry.getInstance()`, `BrainPluginRegistry.getInstance()`) et des `*Registry` purement statiques à constructeur public implicite (`ColonyRegistry`, `SpeciesCompatibilityRegistry`). Tous les `*Registry` doivent être `public final class` avec constructeur `private`.

---

### Archétype 5 : `*Executor`, `*Dispatcher`, `*Handler`, `*Serializer` & `*Provider` (Commandes & I/O)

#### Rôle & Responsabilité (SRP)
Exécute une action atomique découplée, achemine un événement/tâche vers sa cible ou assure une entrée/sortie externe (disque, réseau, API météo/topographie).

#### Contrats Canoniques par Suffixe
1. **`*Executor` & `*Dispatcher` (Exécution de Commandes / Tâches)** :
   - Exécute une action discrète bornée (`IndividualActionExecutor`, `SimulationTickExecutor`, `EthologyInteractionDispatcher`, `GpuComputeDispatcher`).
   - Doit être `public final class` avec constructeur `private` (si sans état) ou injection de dépendances `final`, sans conserver d'état résiduel entre deux appels.
2. **`*Serializer` & `*Loader` (Sérialisation & Chargement Disque)** :
   - Convertit des modèles de domaine vers/depuis des flux binaires, FlatBuffers, ONNX ou JSON (`FlatBuffersCheckpointSerializer`, `OnnxModelSerializer`, `NestConfigSerializer`, `EthologySpeciesLoader`).
   - **Sécurité obligatoire** : Validation systématique anti-Path Traversal (`Path.normalize()`, rejet des octets nuls `\0`), plafonnement de la taille des payloads (`MAX_PAYLOAD_BYTES`), et filtre strict `ObjectInputFilter` sur tout flux `ObjectInputStream`.
   - **Unicité de nommage** : Interdiction d'avoir deux classes portant le même nom `SimulationSerializer` dans deux modules différents (`org.swarmforge.core.simulation.SimulationSerializer` vs `org.swarmforge.server.persistence.SimulationSerializer`).
3. **`*Provider` (Adaptateur de Données Externes)** :
   - Implémente une interface de fournisseur (`WeatherProvider`, `ElevationProvider`) avec gestion explicite des timeouts réseau et résilience.
   - Interdiction de dupliquer une classe de provider dans deux sous-packages (`org.swarmforge.core.world.OpenWeatherMapProvider` vs `org.swarmforge.core.world.providers.OpenWeatherMapProvider`).

---

### Archétype 6 : `*Helper`, `*Util`, `*Validator` & `*Formatter` (Fonctions Pures & Utilitaires Sans État)

#### Rôle & Responsabilité (SRP)
Fournit des fonctions pures, déterministes, idempotentes et 100 % sans état mutable (calculs géométriques, formatage d'unités SI, validation de contraintes, aide à la construction de composants).

#### Les 4 Lois d'Airain de l'Archétype 6
Toute classe se terminant par `*Helper`, `*Util`, `*Utils`, `*Validator`, `*Calculator` ou `*Formatting` DOIT impérativement respecter :
1. **Déclaration `public final class`** : Empêche l'héritage et documente l'absence de sous-typage.
2. **Constructeur privé explicite (`private NomDeLaClasse() {}`)** : Empêche toute instanciation accidentelle.
3. **100 % de méthodes `static` et 0 champ d'instance** : Si une classe a besoin de stocker `private final SwarmForgeClient client;` ou `private final WorldEditorPane pane;` en champ d'instance (comme `ClientScenarioExecutionHelper`, `ClientViewportInputHelper`, `WorldEditorInteractionAndInspectorHelper`, `SimulationScenarioIoHelper`), **ce n'est PAS un `*Helper`** — c'est un **`*Coordinator`** ou un **`*Controller`** !
4. **Zéro variable `static` mutable** : Seules des constantes `private static final` ou `public static final` réellement immuables (`Logger`, `Pattern`, primitives, `List.of(...)`) sont autorisées.

---

### Archétype 7 : `*Pane`, `*Panel`, `*Renderer`, `*Visualizer`, `*Dialog` & `*Card` (Présentation UI & 3D)

#### Rôle & Responsabilité (SRP)
Affiche l'état de la simulation, les éditeurs scientifiques (Espèces, Nids, Météo, Monde) et le viewport 3D jMonkeyEngine, en respectant scrupuleusement les directives d'ergonomie scientifique de `AGENTS.md`.

#### Règles Architecturales UI & Rendu 3D
1. **Séparation Modèle-Vue** : Un `*Pane`, `*Renderer` ou `*Visualizer` ne modifie jamais les structures internes de la simulation en dehors des commandes/événements prévus et ne contient aucune équation biophysique primaire.
2. **Visibilité et Encapsulation** :
   - Les sous-panneaux et moteurs de rendu extraits (`*Renderer`, `*SubPanel`, `*Card`) doivent être `public` (ou `public final`) et communiquer via des accesseurs propres ou des modèles de vue (`record`), jamais en exposant 30 champs package-private mutables dans `WorldEditorPane` ou `SwarmForgeClient`.
3. **Conformité I18n, Tooltips, Unités SI et Thèmes CSS** :
   - Zéro texte en dur : liaison dynamique via `I18nManager.getInstance().createStringBinding(...)`.
   - Zéro unité `ticks` affichée à l'utilisateur : conversion systématique en unités métriques (`s`, `min`, `h`, `jours`, `ans`, `°C`, `mm`, `g`, `%`, etc.).
   - Zéro couleur de fond ou de texte codée en dur en Java (`setStyle("-fx-background-color: #18181b")` interdit) : utilisation exclusive des classes CSS de `dark-theme.css` et `light-theme.css`.
   - Confirmation explicite (`Alert.AlertType.CONFIRMATION`) sur toute action de suppression.

---

### Archétype 8 : Modèles de Domaine, `*Component`, `*Trait`, `*Event` & `record` (Données & Entités)

#### Rôle & Responsabilité (SRP)
Représente l'état du domaine biologique (`Individual`, `Colony`, `Species`, `Nest`, `Terrarium`), les composants de données ECS (`*Component`), les instantanés (`*Snapshot`) et les événements (`*Event`).

#### Standards Java 21 Obligatoires
1. **Usage systématique des `record` Java 21** pour tous les objets de transfert (DTO), événements immuables, clés spatiales, configurations de presets et résultats d'évaluation (`SpeciesConfigSnapshot`, `SimulationEngineInfo`, `TerrariumCell`, `Genome`).
2. **Unicité du Modèle de Domaine (Zero Legacy Policy)** :
   - Interdiction absolue de conserver deux classes portant le même nom pour le même concept (ex. `org.swarmforge.core.domain.Genome` vs `org.swarmforge.core.genetics.Genome`).
3. **Composants ECS purs (`*Component`)** :
   - Un `*Component` Artemis/DOD contient exclusivement des champs de données (primitifs ou bitpacks comme `EndocrineBitpackComponent`, `CompactPathogenBitmaskComponent`) et leurs accesseurs/mutateurs directs, sans logique d'orchestration.

---

## 🛡️ 3. Les 10 Règles Zéro Défaut (Inspirées NASA JPL "Power of 10")

| # | Règle d'Excellence | Seuil / Invariant | Vérification Automatisée |
| :--- | :--- | :--- | :--- |
| **R1** | **Plafond strict de taille des classes** | **$\le 500$ lignes** par fichier `.java` (comptage strict `\n`). Aucune classe « Dieu » monolithique. | `audit-architecture-compliance.ps1` (Section 1) |
| **R2** | **Zéro masquage silencieux d'exception** | **0 bloc `catch (...) {}` vide** (même avec un simple commentaire `// ignore`). Toute exception interceptée doit soit être journalisée (`log.debug`/`log.warn`), soit restaurer l'interruption (`Thread.currentThread().interrupt()`), soit être relancée. | `audit-architecture-compliance.ps1` (Section 2) |
| **R3** | **Zéro collision de noms de classes** | **0 doublon de `ClassName`** à travers les packages du projet (`Genome`, `SimulationSerializer`, `OpenWeatherMapProvider` doivent avoir des noms distincts et non ambigus). | `audit-architecture-compliance.ps1` (Section 3) |
| **R4** | **Pureté des `*Helper` & `*Util`** | Tout `*Helper` / `*Util` / `*Validator` est `public final class`, possède un constructeur `private`, 0 champ d'instance, et 100 % de méthodes statiques. | `audit-architecture-compliance.ps1` (Section 4) |
| **R5** | **Homogénéité des Singletons** | Tout Singleton exposant `getInstance()` est `public final class`, possède un constructeur `private` et un champ `private static final T INSTANCE`. | `audit-architecture-compliance.ps1` (Section 5) |
| **R6** | **Cohérence des `*Engine` & `*System`** | Aucun `*Engine` ou `*Manager` purement statique ; aucun `*Engine` héritant de `BaseSystem`/`IteratingSystem` sans s'appeler `*System`. | `audit-architecture-compliance.ps1` (Section 6) |
| **R7** | **Visibilité explicite & Encapsulation** | Pas de classes top-level package-private accidentelles issues de découpages rapides, ni de champs d'UI mutés directement hors de leur classe. | `audit-architecture-compliance.ps1` (Section 7) |
| **R8** | **Zéro allocation dans la boucle chaude** | Pas d'allocations superflues dans les boucles par-agent à 60 Hz ; utilisation de `Morton3D`, `SpatialPartition`, `ObjectPool` et buffers pré-alloués. | Benchmarks JMH & Revue DOD |
| **R9** | **Déterminisme reproductible** | Toute génération procédurale ou stochastique de simulation utilise une instance `Random` semée par la graine du scénario (`seed`), jamais `Math.random()` non contrôlé. | Tests de déterminisme |
| **R10**| **Parité Thème Clair/Sombre & I18n** | Zéro couleur hexadécimale de fond/texte codée en dur dans `setStyle(...)` ; 100 % des chaînes UI externalisées dans `messages_*.properties`. | `audit-architecture-compliance.ps1` (Section 8) |

---

## 🔍 4. Outil d'Audit Automatisé

La conformité de l'intégralité du dépôt à ce document de référence se vérifie à tout moment via la commande PowerShell suivante à la racine du projet :

```powershell
powershell -ExecutionPolicy Bypass -File scripts/audit-architecture-compliance.ps1
```

Ce script inspecte mécaniquement l'ensemble des fichiers `.java` du projet et produit un rapport chiffré détaillant chaque écart par rapport aux règles **R1 à R10** et aux **8 Archétypes Canoniques**.
