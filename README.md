# Non-Volatile Ferroelectric VO₂ Research — Reproducibility Package

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

> **Companion repository for:**  
> *"Non-Volatile Ferroelectric Modulation of VO₂ Metal-Insulator Transition via HZO Gating with Graphene Contacts"*

---

## 1. Repository Structure

```
.
├── README.md                          # This guide
├── COMSOL_PARAMETERS.md               # Complete 3D COMSOL geometry, material, BC & solver parameters
├── authoritative_model_config.json    # Machine-readable 0D/ODE model constants
├── sanitize_paths.py                  # Utility to strip local paths
├── .gitignore                         # Excludes *.mph, *.class, logs, caches
├── LICENSE                            # MIT License
│
├── drivers/                           # Final COMSOL 6.3 Java drivers (rebuild & run from scratch)
│   ├── Gate1_Geometry_Builder_And_Audit.java
│   ├── RunP004SignAuditAndStationaryReads.java
│   ├── RunP004CorrectedL0L7Pair.java
│   ├── RunP004CorrectedEightLevel5ns.java
│   ├── RunP004JointRefinementTriad.java
│   ├── RunP002GrapheneHeatSpreadingCheck.java
│   ├── RunP045ResidualHeatingReadback.java
│   ├── RunEndOfHoldThreePulseTrain.java
│   ├── RunMultiPulseEnduranceAndIntermediateStates.java
│   ├── SimulateBinaryBitPowerAndRetention3D.java
│   ├── SimulateCrossbarPatternRecognition3D.java
│   ├── SimulateHandwrittenDigits64x10Crossbar3D.java
│   └── Handwritten_Digits_20Samples_8x8.csv
│
├── results/                           # Final verified simulation CSV outputs & errata note
│   ├── P004_Carrier_Sign_Trace_Audit.csv
│   ├── P004_Vertical_Cutline_Trace.csv
│   ├── P004_Stationary_Endpoint_Reads.csv
│   ├── P004_L0L7_Coupled_Switching_Readback_Results.csv
│   ├── P004_L0L7_Waveforms.csv
│   ├── P004_EightLevel_5ns_Switching_Readback_Results.csv
│   ├── P004_EightLevel_5ns_Summary.csv
│   ├── P004_JointRefinement_Fine1_5ps_Results.csv
│   ├── P004_JointRefinement_Fine1_5ps_GapSummary.csv
│   ├── P002_Graphene_HeatSpreading_2p40V_Check.csv
│   ├── P045_Residual_Heating_Readback_Detail.csv
│   ├── P045_Residual_Heating_Readback_Summary.csv
│   └── P004_Sign_Errata_Resolution.md
│
├── scripts/                           # Python 0D/ODE & plotting scripts
└── validation_audit/scripts/          # Python verification & audit scripts
```

---

## 2. Why COMSOL `.mph` Binary Files Are Excluded

Solved 3D COMSOL `.mph` files are **up to 17 GB each** (exceeding GitHub's 100 MB limit) and are excluded via [`.gitignore`](.gitignore).

- **To inspect or verify numerical results:** You do **not** need COMSOL. Every final numerical result is provided as a plain-text CSV in [`results/`](results/).
- **To reproduce the 3D FEA simulations:** All geometry, material parameters, physics interfaces, boundary conditions, meshes, and solver settings are documented in [`COMSOL_PARAMETERS.md`](COMSOL_PARAMETERS.md) and encoded directly in [`drivers/`](drivers/).

---

## 3. Prerequisites

- **Inspecting data / running Python scripts:** Python 3.9+ with:
  ```bash
  pip install numpy pandas matplotlib scipy
  ```
- **Re-running 3D FEA simulations:** COMSOL Multiphysics 6.3+ (Heat Transfer + AC/DC + LiveLink / Java API) and JDK 11+.

---

## 4. Quick Start — Inspect Pre-Computed Results

Open any CSV in [`results/`](results/):

| File | Description |
|---|---|
| `P004_Carrier_Sign_Trace_Audit.csv` | Forensic trace of `es.Dz` and carrier modulation sign on Boundary 16 |
| `P004_Stationary_Endpoint_Reads.csv` | Stationary 8-level conductance ladder (L0–L7) |
| `P004_EightLevel_5ns_Summary.csv` | Full 8-level 5 ns switching & readback summary |
| `P004_JointRefinement_Fine1_5ps_GapSummary.csv` | Fine1 (37,897 tets, 5 ps) mesh/time-step convergence summary |
| `P002_Graphene_HeatSpreading_2p40V_Check.csv` | Graphene thermal spreading (`hcl_gr`) endpoint check |
| `P045_Residual_Heating_Readback_Summary.csv` | Residual heating readback sensitivity check |

---

## 5. Re-Running the COMSOL 6.3 Simulations

Run from the repository root:

### Step 1 — Build the base geometry (`Geometry_Audited.mph`)

```powershell
$COMSOL = "C:\Program Files\COMSOL\COMSOL63\Multiphysics"
javac -cp "$COMSOL\plugins\*" drivers\Gate1_Geometry_Builder_And_Audit.java
& "$COMSOL\bin\win64\comsolbatch.exe" -inputfile drivers\Gate1_Geometry_Builder_And_Audit.class -nosave
```

### Step 2 — Compile and run a simulation driver

```powershell
# Example: P-004 8-level 5 ns sweep
javac -cp "$COMSOL\plugins\*" drivers\RunP004CorrectedEightLevel5ns.java
& "$COMSOL\bin\win64\comsolbatch.exe" -inputfile drivers\RunP004CorrectedEightLevel5ns.class -nosave
```

*(Note: Update the `Geometry_Audited.mph` load path and `outDir` string inside the `.java` driver if running from `drivers/` directly, or place `Geometry_Audited.mph` at the path expected by the driver. On Linux/macOS, replace `comsolbatch.exe` with `"$COMSOL/bin/comsol" batch`.)*

---

## 6. Key Numerical Results Summary

| Metric | Value | Source |
|---|---|---|
| Corrected carrier modulation sign | `delta_sigma_carrier = -mu_e * es.Dz / t_vo2` | `results/P004_Sign_Errata_Resolution.md` |
| Stationary 8-level ladder (L0 → L7) | 4.852 µS → 5.100 µS (strictly monotone) | `results/P004_Stationary_Endpoint_Reads.csv` |
| Baseline 5 ns gap narrowing (L0–L7) | 239.17 nS → 169.41 nS (**29.17%**) | `results/P004_EightLevel_5ns_Summary.csv` |
| Fine1 (37,897 tets, 5 ps) gap narrowing | 288.36 nS → 203.37 nS (**29.48%**) | `results/P004_JointRefinement_Fine1_5ps_GapSummary.csv` |
| Graphene `hcl_gr` peak $T$ reduction | 9–12 K (narrowing **29.43%**) | `results/P002_Graphene_HeatSpreading_2p40V_Check.csv` |

---

## 7. License

Released under the [MIT License](LICENSE). COMSOL Multiphysics Java API libraries (`com.comsol.*`) remain subject to your COMSOL license.
