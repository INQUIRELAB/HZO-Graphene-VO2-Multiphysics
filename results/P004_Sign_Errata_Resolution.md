# P-004 Sign Errata Resolution — VO₂ Carrier Modulation Equation

**Errata ID:** P-004  
**Filed:** 2026-11-30  
**Status:** ✅ RESOLVED — All simulation outputs re-verified under corrected sign convention.

---

## 1. Root Cause

**Equation 4** in the manuscript originally read:

```
delta_sigma_carrier = +mu_e * es.Dz / t_vo2
```

**Corrected form:**

```
delta_sigma_carrier = -mu_e * es.Dz / t_vo2
```

### Physical Justification

- **Boundary 16** is the VO₂/HZO interface. The outward normal from VO₂ into HZO is `(0,0,+1)` (confirmed from 3D mesh geometry audit).
- A **positive write** (`V_write = +1.80 V`) polarizes HZO downward (`Pz < 0`), so `es.Dz` on the VO₂ side is **negative** (measured: `−3.89` to `−6.17 mC/m²`).
- Accumulation state (HCS) corresponds to increased free-electron density at the VO₂ surface → **higher conductance**.
- For the channel to exhibit higher conductance under negative `es.Dz` (HCS), the correction factor must carry a **negative** sign:  
  `delta_sigma_carrier = −mu_e * es.Dz / t_vo2 > 0` when `es.Dz < 0`. ✓

### Original Error Consequence

Under the old `+es.Dz` formula the L0–L1 pair inverted in rank (depletion state appeared above accumulation state in conductance). Under the corrected `−es.Dz` formula, the 8-level ladder is strictly monotone from L0 (LCS) to L7 (HCS) in the stationary readout.

---

## 2. Forensic Audit Results

**Driver:** `COMSOL_Physical_Closure/RunP004SignAuditAndStationaryReads.java`  
**Outputs:** [`P004_Carrier_Sign_Trace_Audit.csv`](./manuscript_data/06_reviewer_weaknesses_resolved/P004_Carrier_Sign_Trace_Audit.csv) (15 rows), [`P004_Vertical_Cutline_Trace.csv`](./manuscript_data/06_reviewer_weaknesses_resolved/P004_Vertical_Cutline_Trace.csv) (213 rows)

| Item | Verified Value |
|---|---|
| Boundary 16 outward normal from VO₂ | `(0, 0, +1)` |
| `es.Dz` at HCS (`V_write = +1.80 V`, `Pz = −14.09 µC/cm²`) | `−3.89` to `−6.17 mC/m²` |
| `es.Dz` at LCS (`V_write = −1.80 V`, `Pz = +14.09 µC/cm²`) | `+3.89` to `+6.17 mC/m²` |
| Corrected sign | **`−mu_e * es.Dz / t_vo2`** |
| Ballast residual under corrected formula | `0.000 mV` |

---

## 3. Stationary Endpoint Results

**Driver:** `COMSOL_Physical_Closure/RunP004SignAuditAndStationaryReads.java`  
**Output:** [`P004_Stationary_Endpoint_Reads.csv`](./manuscript_data/06_reviewer_weaknesses_resolved/P004_Stationary_Endpoint_Reads.csv) (29 rows)

Circuit: `V_src = 0.50 V`, `R_load = 50 kΩ`, `es+ec+cir` coupled.

| State | Pz (µC/cm²) | G (µS) | I_d (µA) | V_ch (V) |
|---|---|---|---|---|
| **HCS** (`+1.80 V`) | −14.092 | **5.10009** | 2.03188 | 0.39840 |
| **LCS** (`−1.80 V`) | +14.092 | **4.85200** | 1.95233 | 0.40238 |
| **Endpoint gap** | — | **+248.09 nS** | — | — |
| Ladder monotone (L0→L7) | 4.852 → 5.100 µS | ✓ strictly monotone | — | — |

---

## 4. Corrected L0/L7 Paired Transient (5.0 ns)

**Driver:** `COMSOL_Physical_Closure/RunP004CorrectedL0L7Pair.java`  
**Output:** [`P004_L0L7_Coupled_Switching_Readback_Results.csv`](./manuscript_data/06_reviewer_weaknesses_resolved/P004_L0L7_Coupled_Switching_Readback_Results.csv) (4 rows)

| Run | PreG (µS) | PostG Pulsed (µS) | PostG Control (µS) | ΔG Pulsed (nS) | Switched |
|---|---|---|---|---|---|
| L0 LCS (−1.80 V) | 4.85428 | 4.87088 | 4.85730 | +16.61 | ✓ |
| L7 HCS (+1.80 V) | 5.09924 | 5.04029 | 5.09647 | −58.95 | ✓ |
| **Control gap L0–L7** | — | — | **+239.17 nS** | — | — |
| **Pulsed gap L0–L7** | — | **+169.41 nS** | — | — | — |
| **Narrowing** | — | — | — | **+69.76 nS (29.17%)** | — |

`withsol` stationary readbacks match transient within 0.004 nS.  
Tpeak: L0 = 358.04 K, L7 = 361.15 K.

---

## 5. All-Eight-Level 5.0 ns Corrected Sweep

**Driver:** `COMSOL_Physical_Closure/RunP004CorrectedEightLevel5ns.java`  
**Output:** [`P004_EightLevel_5ns_Switching_Readback_Results.csv`](./manuscript_data/06_reviewer_weaknesses_resolved/P004_EightLevel_5ns_Switching_Readback_Results.csv), [`P004_EightLevel_5ns_Summary.csv`](./manuscript_data/06_reviewer_weaknesses_resolved/P004_EightLevel_5ns_Summary.csv)

- **8/8** pulsed runs switched MIT, **0/8** controls switched, `0.0 mV` ballast residual.
- Pre-pulse ladder (L0→L7): `4.852 → 4.872 → 4.901 → 4.955 → 5.008 → 5.056 → 5.083 → 5.099 µS` (248.09 nS span, strictly monotone).
- Post-pulse ladder: `4.871 → 4.876 → 4.900 → 4.937 → 4.989 → 5.026 → 5.042 → 5.040 µS`
  - L0–L5: monotone (+4.64 nS over L0–L1).
  - **L6–L7 inverts by −1.50 nS**: Both `+1.80 V` and `+1.55 V` depolarize to `Pz ≈ −8.03` to `−8.09 µC/cm²` under the `+2.40 V` drain spike (plateau effect); crossing occurs in the depolarized Pz distribution, not in a rank reversal of the corrected conductance formula.

---

## 6. Fine 1 / 5 ps Joint Space–Time Refinement Triad (L0, L6, L7)

**Driver:** `COMSOL_Physical_Closure/RunP004JointRefinementTriad.java`  
**Run time:** 12,582 s  
**Outputs:** [`P004_JointRefinement_Fine1_5ps_Results.csv`](./manuscript_data/06_reviewer_weaknesses_resolved/P004_JointRefinement_Fine1_5ps_Results.csv) (6 rows), [`P004_JointRefinement_Fine1_5ps_GapSummary.csv`](./manuscript_data/06_reviewer_weaknesses_resolved/P004_JointRefinement_Fine1_5ps_GapSummary.csv)

**Mesh:** 37,897 tets (Fine 1), `dt_max = 5.0 ps`, `rtol = 3×10⁻⁴`, `Qmin = 0.2153`.

| Level | PreG (µS) | PostG Control (µS) | PostG Pulsed (µS) | ΔG (nS) | Tpeak VO₂ (K) | Switched |
|---|---|---|---|---|---|---|
| **L0** (−1.80 V) | 4.82724 | 4.82784 | 4.83728 | +9.44 | 351.39 | ✓ |
| **L6** (+1.55 V) | 5.09880 | 5.09821 | 5.04379 | −54.42 | 352.99 | ✓ |
| **L7** (+1.80 V) | 5.11687 | 5.11621 | 5.04065 | −76.21 | 356.57 | ✓ |

**Gap Convergence (Fine 1 / 5 ps vs Size 4 / 10 ps):**

| Tier | Mesh (tet) | dt (ps) | rtol | Ctrl L0–L7 (nS) | Pulsed L0–L7 (nS) | Narrowing (nS) | Narrowing (%) | Ctrl L6–L7 (nS) | Pulsed L6–L7 (nS) |
|---|---|---|---|---|---|---|---|---|---|
| Size4 / 10 ps (L0+L7 pair) | 12,819 | 10.0 | 1×10⁻³ | 239.17 | 169.41 | 69.76 | 29.17 | N/A | N/A |
| **Fine1 / 5 ps Triad** | **37,897** | **5.0** | **3×10⁻⁴** | **288.36** | **203.37** | **84.998** | **29.48** | **+18.00** | **−3.14** |

**Mesh sensitivity conclusion:** Narrowing percentage is stable at **~29.2–29.5%** across a 3× mesh refinement and 2× time-step tightening. Absolute gaps shift with pre-pulse stationary G (which is sensitive to mesh-dependent boundary layer resolution) but the **fractional narrowing is insensitive to discretization**. The L6–L7 inversion (−3.14 nS pulsed, +18.00 nS control) persists and is slightly larger in magnitude under Fine 1 refinement.

---

## 7. P-045: Residual Heating at Readback (Sensitivity Check)

**Driver:** `COMSOL_Physical_Closure/RunP045ResidualHeatingReadback.java`  
**Run time:** 78 s  
**Outputs:** [`P045_Residual_Heating_Readback_Detail.csv`](./manuscript_data/06_reviewer_weaknesses_resolved/P045_Residual_Heating_Readback_Detail.csv), [`P045_Residual_Heating_Readback_Summary.csv`](./manuscript_data/06_reviewer_weaknesses_resolved/P045_Residual_Heating_Readback_Summary.csv)

Residual VO₂ Tavg at readback (4.800 ns): **304.03–304.10 K** (pulsed) vs **294.15–294.19 K** (control).

| Conductivity Model | Ctrl L0–L7 (nS) | Pulsed L0–L7 (nS) | Narrowing (nS) | Δ vs Const |
|---|---|---|---|---|
| Const 1,000 S/m | 239.20 | 169.42 | 69.77 | — |
| Arrhenius 0.15 eV / 293.15 K | 242.99 | 173.02 | 69.96 | +0.19 nS (+0.27%) |
| Arrhenius 0.25 eV / 293.15 K | 245.59 | 176.09 | 69.50 | −0.27 nS (−0.39%) |

**Conclusion:** Narrowing is robust to residual thermal conductivity variation. A fully coupled re-run with temperature-dependent insulating conductivity is **not required** to protect the central claim.

---

## 8. P-002: Graphene Heat-Spreading (2.40 V Endpoint Check)

**Status:** ✅ VERIFIED (`902.8 s`, exit code 0)  
**Driver:** `COMSOL_Physical_Closure/RunP002GrapheneHeatSpreadingCheck.java`  
**Output:** [`P002_Graphene_HeatSpreading_2p40V_Check.csv`](./manuscript_data/06_reviewer_weaknesses_resolved/P002_Graphene_HeatSpreading_2p40V_Check.csv) (4 rows)

With graphene high-conductivity thermal layer (`hcl_gr`, `201 W/m·K`) active on Boundary 16 at `V_peak = 2.40 V`:

| Level | Run | PostG (µS) | Tpeak VO₂ (K) | Tpeak HZO (K) | Spike σ_max (S/m) | PostPz (µC/cm²) | Switched MIT |
|---|---|---|---|---|---|---|---|
| **L0** (−1.80 V) | Pulsed | 4.87066 | 348.96 | 341.15 | 100,025 | +11.35 | ✓ |
| **L0** (−1.80 V) | Control | 4.85730 | 294.37 | 294.31 | 1,041 | +13.90 | ✗ |
| **L7** (+1.80 V) | Pulsed | 5.03945 | 348.65 | 341.59 | 100,109 | −8.01 | ✓ |
| **L7** (+1.80 V) | Control | 5.09648 | 294.41 | 294.35 | 1,243 | −13.88 | ✗ |

- **Control gap L0–L7:** `+239.18 nS`
- **Pulsed gap L0–L7:** **`+168.79 nS`** (vs `+169.41 nS` without HCL; Δ = `−0.62 nS`)
- **Narrowing:** **`+70.39 nS` (29.43%)** (vs `69.76 nS / 29.17%` without HCL)
- **Thermal effect:** Peak VO₂ temperature drops by ~9–12 K (`348.7–349.0 K` vs `358.0–361.2 K`), yet **2.40 V still switches both L0 and L7 into full MIT** (`Collapse ~31.1–32.6×`).

**Physical approximation scope:**  
- Graphene contributes electrostatic sheet charge in the transient (Boundary 16, `hcl_gr`).  
- Lateral current is solved in VO₂ (domain 3).  
- The graphene heat-spreading calculation is a separate stationary control.  
- Open configurations: (a) graphene–source contact resistance, (b) graphene lateral thermal path under full pulse train, (c) multi-layer graphene stack dielectric screening.

---

## 9. How to Re-Run

```powershell
# P-004 Sign Audit + Stationary Reads
& "C:\Program Files\COMSOL\COMSOL63\Multiphysics\bin\win64\comsolbatch.exe" `
  -inputfile COMSOL_Physical_Closure\RunP004SignAuditAndStationaryReads.class

# P-004 Corrected L0/L7 Paired Transient
& "C:\Program Files\COMSOL\COMSOL63\Multiphysics\bin\win64\comsolbatch.exe" `
  -inputfile COMSOL_Physical_Closure\RunP004CorrectedL0L7Pair.class

# P-004 All-8-Level 5.0 ns Sweep
& "C:\Program Files\COMSOL\COMSOL63\Multiphysics\bin\win64\comsolbatch.exe" `
  -inputfile COMSOL_Physical_Closure\RunP004CorrectedEightLevel5ns.class

# P-004 Fine1/5ps Joint Refinement Triad (L0, L6, L7)  [~12,582 s]
& "C:\Program Files\COMSOL\COMSOL63\Multiphysics\bin\win64\comsolbatch.exe" `
  -inputfile COMSOL_Physical_Closure\RunP004JointRefinementTriad.class

# P-045 Residual Heating Readback Sensitivity
& "C:\Program Files\COMSOL\COMSOL63\Multiphysics\bin\win64\comsolbatch.exe" `
  -inputfile COMSOL_Physical_Closure\RunP045ResidualHeatingReadback.class

# P-002 Graphene Heat-Spreading 2.40 V Check
& "C:\Program Files\COMSOL\COMSOL63\Multiphysics\bin\win64\comsolbatch.exe" `
  -inputfile COMSOL_Physical_Closure\RunP002GrapheneHeatSpreadingCheck.class
```

---

*All runs use COMSOL 6.3.0.290, AMD64, 12 cores, 31.76 GB RAM, `MaxStepBDF = const`.*
