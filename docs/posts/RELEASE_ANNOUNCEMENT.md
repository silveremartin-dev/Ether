# Ether 1.0.0-beta.6 — Official Release Announcement & Changelog

> **Release Version**: 1.0.0-beta.6  
> **Release Date**: November 2026  
> **Repository**: [https://github.com/silveremartin-dev/Ether](https://github.com/silveremartin-dev/Ether)  
> **License**: MIT License  

---

## 🌟 Major Highlights of Ether 1.0.0-beta.6

### 1. Canonical Geodesic Surface System & Girard Spherical Curvature
* **Centralized Geodesic Surface Contract (`SpatialSurfaceHelper`)**: All Uber H3 hexagonal surface area calculations across the entire engine and telemetry modules are now strictly centralized. Surface areas are computed using exact Girard spherical geodesic excess on the WGS84 authalic sphere ($A = R_{\text{authalic}}^2 \cdot E$), completely eliminating planar flat-projection distortion across all resolutions ($\text{Res } 0$ to $\text{Res } 15$).
* **Planetary Radius Scaling**: Multi-planetary meshes (Mars, Moon, Venus, Mercury, Titan, exoplanets) scale dynamically with planetary radius $(R_{\text{planet}} / R_{\oplus})^2$ with zero hardcoded resolution multipliers.

### 2. Tri-Document Scientific Epistemic Ecosystem
* **Canonical Literature Norm (`docs/SIMULATION_EQUATIONS_AND_VARIABLES.md`)**: Exhaustive scientific encyclopedia of all published equations, biophysical invariants, SI units, and authoritative literature citations implemented as published.
* **Type A' Algorithmic & Mesh Closures (`docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md`)**: Registered record of macroscopic cohort closures and $C^1$ smooth operators regularizing discontinuous empirical kinks.
* **Categories B & C Systematic Model Limitations Catalog (`docs/KNOWN_SYSTEMATIC_MODEL_LIMITATIONS_AND_CALIBRATION_DRIFTS.md`)**: Formal categorization of systematic macro-dynamical feedback drifts (Turchin SDT war-instability ratchets, endogenous coal takeoff, C3/C4 stoichiometry, post-crisis soil erosion lag, ancient constructal information speed) and structural discretization boundaries, bound by a strict ban on ad-hoc curve-fitting or epoch-gated conditionals.

### 3. Multi-Decadal High-Resolution Historical Calibration Corpus (13 Scenarios)
* **High-Resolution Multi-Decadal Execution**: Evaluated over 20-year continuous physical runs on canonical global ($\text{Res } 4$, $288\,122$ cells) and windowed regional ($\text{Res } 6$, up to $409\,863$ cells) meshes with monthly/weekly steps:
  * *Classical Antiquity*: Roman Empire (0 CE), Antonine Plague (165 CE), Late Bronze Age Collapse (-1200 BCE), Alexander & Hellenistic Era (-334 BCE).
  * *Late Antiquity & Middle Ages*: Late Antique Little Ice Age (536 CE), Islamic Expansion (632 CE), Carolingian Renaissance (800 CE), Song Dynasty (1000 CE), Pax Mongolica (1206 CE), Mali Empire (1324 CE), Black Death (1347 CE).
  * *Early Modern & Contemporary*: Tawantinsuyu & Anahuac (1491 CE), Tokugawa Japan (1639 CE), Industrial Revolution (1800 CE), World Wars (1914 CE).
* **Autonomous Cultural Affinity & Warfare Matrices**: Dynamic emergence of historical alliance and conflict dyads on border contact friction (e.g. Napoleonic rivalry, WWI alliances, Pax Romana/Parthia, Mongol-Steppe ruptures).
* **High Cartographic Fidelity**: Structural Similarity Index (SSIM) $\ge 0.93\text{--}0.98$, Pearson spatial gradient $r \ge +0.96\text{--}+0.98$, and Jaccard overlap $\ge 88\text{--}98\%$.
* **Zero Category A Defects**: 100% bitwise deterministic, 0 crashes, 0 NaNs, with exact Lavoisier mass and Carnot energy conservation across all epochs.

### 4. Persistent Binary Replay Snapshots & Reusable Run Cache
* **Persistent Disk Snapshots (`saves/RUN-*`)**: Every headless simulation automatically persists its static topology (`topology.bin.gz`), full compressed world state (`state.bin.gz`), 12 intermediate replay snapshots (`snapshot_tick_*.bin.gz`), 27-variable telemetry history (`history.json`), and chronological events (`chronicles.json`/`.csv`).
* **Zero-Recalculation Capability**: Finished historical runs are immediately reloadable by `SimulationPersistenceService.loadSimulation()` without requiring repeated CPU recalculation.

---

## 📦 Download & Installation

```bash
# Clone and run
git clone https://github.com/silveremartin-dev/Ether.git
cd Ether
./install.bat   # Windows
./install.sh    # Linux/macOS
```

Portable standalone release packages:
* `Ether-v1.0.0-beta.6-windows-x64.zip`
* `Ether-v1.0.0-beta.6-linux-x64.tar.gz`
* `Ether-v1.0.0-beta.6-macos-universal.tar.gz`
* `Ether-v1.0.0-beta.6-standalone.zip`
* `Ether-v1.0.0-beta.6-standalone.tar.gz`
* `Ether-v1.0.0-beta.6-executable.jar`
