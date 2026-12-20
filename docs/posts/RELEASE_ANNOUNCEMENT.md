# Ether 1.0.0-beta.12 — Official Release Announcement & Changelog

> **Release Version**: 1.0.0-beta.12  
> **Release Date**: December 2026  
> **Repository**: [https://github.com/silveremartin-dev/Ether](https://github.com/silveremartin-dev/Ether)  
> **License**: MIT License  

---

## 🌟 Major Highlights of Ether 1.0.0-beta.12

This release concludes an 8-pass end-to-end forensic hardening campaign across the simulation core, native Rust FFM bridge, security sandbox, distributed cluster protocol, persistence layer, and UI.

### 1. Core Simulation, Physics & Native Rust Parity Hardening
* **Pure-DoD Endogenous Polities & Diplomacy**: `WarDiplomacyEngine`, `WarDiplomacyDeterrenceHelper`, `PolityEvolutionEngine`, and `CliodynamicMetricsHelper` now operate seamlessly on pure-DoD endogenous polities without legacy `H3Cell` split-brain or synchronization drift.
* **L-Stability & Conservation Guards**: Hardened `SpatialMetapopulationSEIREngine` (fast waning stability), `AquiferDepletionEngine` (eliminated parallel Jacobi data race), `NetworkFlowKernel`, `GreenhouseRadiativeEngine`, `KummelAyresExergyEngine`, `EnvironmentalKernel`, and `InvariantConservationGuard`.
* **Java-Rust Panama FFM Parity**: Aligned watershed/precipitation scaling and `NativeWorldArena` / `NativeTier1BatchDispatcher` memory synchronization between Java 25 and Rust (`ether-core-native v1.0.0-beta.12`).

### 2. Security Sandbox, Persistence & Distributed Cluster Reliability
* **Dynamic Engine Compiler Sandbox**: Added a lexical comment scanner and hardened reflection, static-import, and thread restrictions in `DynamicEngineCompiler`.
* **Path Containment & Bundle Integrity**: Hardened path traversal containment in `GitHubContentSyncService` and strengthened `EtherBundleSigner` and `SaveEncryptionVault`.
* **Cluster & Wire Codec Stability**: Fixed distributed clock/dt synchronization and buffer wire serialization in `ClusterCoordinator`, `ClusterNodeSessionHandler`, `CellTopologyWireCodec`, and `WorldBufferWireCodec`.

### 3. Analytics, Telemetry & Automated Guardrail Coverage
* **Calibration & Interpolation**: Fixed ABC-SMC sorting in `BayesianInverseCalibrationEngine` and spline edge cases in `BenchmarkInterpolator`.
* **Comprehensive Guardrail Suites**: Added `ThirdAuditHardeningIntegrityTest` and `FourthAuditHardeningIntegrityTest` to the Maven `-Pguardrails` suite, verifying zero regressions across core physics, security, persistence, and UI.
* **Release Packaging & Javadoc**: Fixed `.github/workflows/release.yml` Javadoc discovery so `docs/javadoc` is bundled in the standalone packages and `Ether-v1.0.0-beta.12-javadoc.zip` is published as a release asset.

---

## 📦 Download & Installation

```bash
# Clone and run
git clone https://github.com/silveremartin-dev/Ether.git
cd Ether
run.bat      # Windows
./run.sh     # Linux/macOS
```

Portable standalone release assets:
* `Ether-v1.0.0-beta.12-standalone.zip`
* `Ether-v1.0.0-beta.12-standalone.tar.gz`
* `Ether-v1.0.0-beta.12-executable.jar`
* `Ether-v1.0.0-beta.12-javadoc.zip`
