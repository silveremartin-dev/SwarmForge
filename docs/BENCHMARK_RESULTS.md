# 📊 SwarmForge Performance Benchmark Report

## 🖥️ System Architecture & Hardware Environment

| Parameter | Specification |
| :--- | :--- |
| **Operating System** | Windows 11 10.0 (amd64) |
| **Java Runtime** | 25 (Oracle Corporation) |
| **CPU Cores** | 4 Threads / Logical Cores |
| **System RAM / JVM** | 5068 MB Max Heap |
| **GPU Acceleration** | *Integrated Graphics / CPU Software Renderer (No Dedicated GPU)* |

## 🐜 1. Species Comparative Performance & Scaling

| Species Name | Scientific Name | Population | TPS (ticks/s) | Avg Latency (ms) | p95 Latency (ms) | Memory (MB) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| Black Garden Ant | *Lasius niger* | 100 | 243,01 | 4,1144 | 14,8754 | 62 MB |
| Black Garden Ant | *Lasius niger* | 500 | 53,43 | 18,7168 | 136,6607 | 90 MB |
| Black Garden Ant | *Lasius niger* | 1 000 | 110,78 | 9,0264 | 60,5799 | 97 MB |
| Black Garden Ant | *Lasius niger* | 2 500 | 36,34 | 27,5143 | 267,4189 | 256 MB |
| Black Garden Ant | *Lasius niger* | 5 000 | 25,43 | 39,3208 | 630,1604 | 186 MB |
| Wood Ant | *Formica rufa* | 100 | 1987,04 | 0,5028 | 2,6374 | 123 MB |
| Wood Ant | *Formica rufa* | 500 | 565,25 | 1,7683 | 9,2086 | 172 MB |
| Wood Ant | *Formica rufa* | 1 000 | 304,66 | 3,2807 | 29,2480 | 199 MB |
| Wood Ant | *Formica rufa* | 2 500 | 116,81 | 8,5595 | 119,0742 | 341 MB |
| Wood Ant | *Formica rufa* | 5 000 | 41,99 | 23,8157 | 379,9488 | 218 MB |
| Leafcutter Ant | *Atta cephalotes* | 100 | 1590,55 | 0,6281 | 2,9269 | 191 MB |
| Leafcutter Ant | *Atta cephalotes* | 500 | 443,22 | 2,2548 | 17,2777 | 241 MB |
| Leafcutter Ant | *Atta cephalotes* | 1 000 | 546,38 | 1,8293 | 16,3045 | 267 MB |
| Leafcutter Ant | *Atta cephalotes* | 2 500 | 69,30 | 14,4279 | 127,2984 | 267 MB |
| Leafcutter Ant | *Atta cephalotes* | 5 000 | 35,18 | 28,4219 | 476,8132 | 367 MB |
| Fire Ant | *Solenopsis invicta* | 100 | 7373,00 | 0,1354 | 0,3719 | 260 MB |
| Fire Ant | *Solenopsis invicta* | 500 | 1306,27 | 0,7644 | 3,8352 | 310 MB |
| Fire Ant | *Solenopsis invicta* | 1 000 | 383,72 | 2,6042 | 24,5955 | 336 MB |
| Fire Ant | *Solenopsis invicta* | 2 500 | 146,23 | 6,8368 | 95,4926 | 477 MB |
| Fire Ant | *Solenopsis invicta* | 5 000 | 42,08 | 23,7644 | 402,3092 | 398 MB |
| Black Carpenter Ant | *Camponotus pennsylvanicus* | 100 | 4928,41 | 0,2024 | 0,6319 | 329 MB |
| Black Carpenter Ant | *Camponotus pennsylvanicus* | 500 | 1259,33 | 0,7935 | 7,1949 | 379 MB |
| Black Carpenter Ant | *Camponotus pennsylvanicus* | 1 000 | 734,98 | 1,3598 | 14,4897 | 407 MB |
| Black Carpenter Ant | *Camponotus pennsylvanicus* | 2 500 | 144,05 | 6,9406 | 102,4569 | 569 MB |
| Black Carpenter Ant | *Camponotus pennsylvanicus* | 5 000 | 29,52 | 33,8682 | 592,6968 | 877 MB |
| Western Honey Bee | *Apis mellifera* | 100 | 716,83 | 1,3935 | 12,6763 | 399 MB |
| Western Honey Bee | *Apis mellifera* | 500 | 616,60 | 1,6202 | 8,6158 | 448 MB |
| Western Honey Bee | *Apis mellifera* | 1 000 | 542,01 | 1,8440 | 19,2543 | 476 MB |
| Western Honey Bee | *Apis mellifera* | 2 500 | 127,03 | 7,8710 | 120,0073 | 638 MB |
| Western Honey Bee | *Apis mellifera* | 5 000 | 24,09 | 41,5131 | 703,9271 | 759 MB |


## 🌐 2. Full 3D Virtual World Scenario Benchmarks

| Scenario Name | Species | Nest Architecture | Entities | TPS (ticks/s) | Avg Latency (ms) | p95 Latency (ms) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| Jardin Tempéré (Lasius niger) | Lasius niger | Terrier Souterrain | 1 000 | 157,68 | 6,3403 | 31,6411 |
| Forêt Épicéa (Formica rufa) | Formica rufa | Dôme de Pin | 2 500 | 137,58 | 7,2668 | 57,1580 |
| Jungle Tropicale (Atta cephalotes) | Atta cephalotes | Chambres Fongiques | 3 500 | 96,08 | 10,4056 | 106,2610 |
| Supercolonie Aride (Solenopsis invicta) | Solenopsis invicta | Supercolonie Mature | 5 000 | 69,73 | 14,3395 | 158,4131 |


## 🖥️ 3. Headless vs Non-Headless (GUI 3D Interface) Mode Comparison

| Execution Mode | Entities | TPS (ticks/s) | FPS (Render) | Avg Latency (ms) | p95 Latency (ms) | GUI Overhead |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Headless (Backend Compute)** | 2 000 | 178,00 | N/A | 5,6166 | 9,0173 | Baseline (0%) |
| **Non-Headless (GUI Interface Graphique 3D)** | 2 000 | 143,05 | 211,7 FPS | 6,9907 | 19,5431 | **+19,64% Overhead** |

> **Technical Note**: On systems without discrete GPU acceleration, Non-Headless GUI mode utilizes CPU software rasterization for 3D/2D views. Headless mode isolates pure simulation compute capacity for maximum throughput.

## 🚀 4. Massive Population Scaling Benchmarks (5,000 to 2,000,000 Individuals)

| Population | Entities / Agents | TPS (ticks/s) | Avg Latency (ms) | p95 Latency (ms) | Agent-Updates / sec | Heap Memory (MB) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| 5 000 | 5 000 ants | 475,37 | 2,1036 | 3,5977 | 2 376 837 | 18 MB |
| 10 000 | 10 000 ants | 735,29 | 1,3600 | 2,4425 | 7 352 876 | 36 MB |
| 20 000 | 20 000 ants | 1991,10 | 0,5022 | 1,0724 | 39 821 916 | 8 MB |
| 50 000 | 50 000 ants | 1298,67 | 0,7700 | 0,5790 | 64 933 378 | 16 MB |
| 100 000 | 100 000 ants | 1787,16 | 0,5595 | 0,8970 | 178 715 678 | 34 MB |
| 200 000 | 200 000 ants | 850,39 | 1,1759 | 1,7707 | 170 077 283 | 69 MB |
| 500 000 | 500 000 ants | 351,08 | 2,8484 | 5,1376 | 175 540 020 | 213 MB |
| 1 000 000 | 1 000 000 ants | 232,93 | 4,2932 | 5,3702 | 232 925 765 | 188 MB |
| 1 500 000 | 1 500 000 ants | 171,75 | 5,8225 | 6,4837 | 257 623 067 | 519 MB |
| 2 000 000 | 2 000 000 ants | 115,49 | 8,6586 | 10,4185 | 230 983 957 | 308 MB |


