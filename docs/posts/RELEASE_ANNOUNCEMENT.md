# Ether 1.0.0-beta.8 — Official Release Announcement & Changelog

> **Release Version**: 1.0.0-beta.8  
> **Release Date**: December 2026  
> **Repository**: [https://github.com/silveremartin-dev/Ether](https://github.com/silveremartin-dev/Ether)  
> **License**: MIT License  

---

## 🌟 Major Highlights of Ether 1.0.0-beta.8

### 1. Canonical Geodesic Surface System & Girard Spherical Curvature
* **Centralized Geodesic Surface Contract (`SpatialSurfaceHelper`)**: All Uber H3 hexagonal surface area calculations across the entire engine and telemetry modules are now strictly centralized. Surface areas are computed using exact Girard spherical geodesic excess on the WGS84 authalic sphere ($A = R_{\text{authalic}}^2 \cdot E$), completely eliminating planar flat-projection distortion across all resolutions ($\text{Res } 0$ to $\text{Res } 15$).
* **Planetary Radius Scaling**: Multi-planetary meshes (Mars, Moon, Venus, Mercury, Titan, exoplanets) scale dynamically with planetary radius $(R_{\text{planet}} / R_{\oplus})^2$ with zero hardcoded resolution multipliers.

### 2. Tri-Document Scientific Epistemic Ecosystem
* **Canonical Literature Norm (`docs/SIMULATION_EQUATIONS_AND_VARIABLES.md`)**: Exhaustive scientific encyclopedia of all published equations, biophysical invariants, SI units, and authoritative literature citations implemented as published.
* **Type A' Algorithmic & Mesh Closures (`docs/PARAMETRIC_DEVIATIONS_AND_MODEL_CALIBRATION_REGISTRY.md`)**: Registered record of macroscopic cohort closures and $C^1$ smooth operators regularizing discontinuous empirical kinks.
* **Categories B & C Systematic Model Limitations Catalog (`docs/KNOWN_SYSTEMATIC_MODEL_LIMITATIONS_AND_CALIBRATION_DRIFTS.md`)**: Formal categorization of systematic macro-dynamical feedback drifts (Turchin SDT war-instability ratchets, endogenous coal takeoff, C3/C4 stoichiometry, post-crisis soil erosion lag, ancient constructal information speed) and structural discretization boundaries, bound by a strict ban on ad-hoc curve-fitting or epoch-gated conditionals.

### 3. Multi-Decadal High-Resolution Historical Corpus (51 Scenarios, 140 Engines & 29 Observables)
* **Three-Stratum Architecture & Native Rust Panama FFM**: **61 Tier 1 biophysical conservation engines**, **5 Universal Stratum 2 Cross-Taxa Operators**, and **79 Tier 2 cliodynamic engines** executed on Java 25 SIMD + Native Rust (`libether_core_native`, per-cell spherical `cell_area_km2`).
* **29 Canonical Observables**: Adds Milanovic Inequality Extraction Ratio (`inequalityExtractionRatio`) and Scheidel Elite-to-Base Wealth Multiple (`eliteWealthMultiple`) alongside full 2D spatial SSIM/Pearson validation ($r \ge +0.96\text{--}+1.00$ across Antiquity, Song China, Black Death, and 1800 CE).
* **Autonomous Cloud Compute & Scientific Pipeline**: Includes Google Colab Data Release runner (`scripts/colab/ether_colab_runner.ipynb`) and full Leave-One-Out engine attribution wired into `scripts/benchmark/generate-white-paper.sh --full-academic-pipeline`.
* **Zero Category A Defects**: 100% bitwise deterministic, 0 crashes, 0 NaNs, with exact Lavoisier mass and Carnot energy conservation across all epochs.

### 4. Persistent Binary Replay Snapshots & Reusable Run Cache
* **Persistent Disk Snapshots (`saves/RUN-*`)**: Every headless simulation automatically persists its static topology (`topology.bin.gz`), full compressed world state (`state.bin.gz`), intermediate replay snapshots (`snapshot_tick_*.bin.gz`), **29-observable telemetry history** (`history.json`), and chronological events (`chronicles.json`/`.csv`).
* **Zero-Recalculation Capability**: Finished historical runs are immediately reloadable by `SimulationPersistenceService.loadSimulation()` without requiring repeated CPU recalculation.

---

## 📦 Download & Installation

```bash
# Clone and run
git clone https://github.com/silveremartin-dev/Ether.git
cd Ether
run.bat      # Windows
./run.sh     # Linux/macOS
```

Portable standalone release packages:
* `Ether-v1.0.0-beta.8-windows-x64.zip`
* `Ether-v1.0.0-beta.8-linux-x64.tar.gz`
* `Ether-v1.0.0-beta.8-macos-universal.tar.gz`
* `Ether-v1.0.0-beta.8-standalone.zip`
* `Ether-v1.0.0-beta.8-standalone.tar.gz`
* `society-simulation-1.0.0-beta.8-executable.jar`
