# COMSOL Model Parameters Reference

> **Why this file exists:** All COMSOL `.mph` binary model files are excluded from this repository (individual solved `.mph` files are up to 17 GB). This document lists the exact geometry, material parameters, physics interfaces, boundary conditions, and solver settings used in the active 3D COMSOL 6.3 Java drivers (`COMSOL_Physical_Closure/RunP00*.java`) so anyone can reconstruct the models from scratch.

---

## 1. Geometry (`Geometry_Audited.mph`)

Built by `COMSOL_Phase_IV_Physical_Validation/01_geometry/Gate1_Geometry_Builder_And_Audit.java` (and `COMSOL_Phase_III_Corrective_Validation/.../Build_Corrected_Geometry.java`).

| Parameter | Symbol | Value | Unit |
|---|---|---|---|
| VO₂ channel length | $L$ | 50 | nm |
| VO₂ channel width | $W$ | 50 | nm |
| VO₂ channel thickness | $t_{\mathrm{VO2}}$ | 5.0 | nm |
| HZO gate oxide thickness | $t_{\mathrm{fe}}$ | 5.0 | nm |
| Au source contact ($x$ range) | — | −30 to 0 | nm |
| Au drain contact ($x$ range) | — | 50 to 80 | nm |
| SiO₂ substrate ($z$ range) | — | −50 to 0 | nm |
| Graphene interface | Boundary 16 | $z = 5\text{ nm},\; x \in [0, 50]\text{ nm}$ | — |

### Domain Assignments (`geom1`)

| Domain | Material (`RunP00*.java`) | Description |
|---|---|---|
| `1` | `mat_sub` | SiO₂ substrate |
| `3` | `mat_vo2` | VO₂ active channel |
| `4` | `mat_fe` | HZO ferroelectric gate dielectric |
| `2, 5, 6` | `mat_metal` | Source, Gate, and Drain metal contacts |

---

## 2. Material Parameters (Active 3D COMSOL Drivers)

### VO₂ (`mat_vo2`, Domain 3)

| Property | Symbol | Value | Unit |
|---|---|---|---|
| Relative permittivity | $\varepsilon_{\mathrm{vo2}}$ | 36.0 | — |
| Mass density | $\rho_{\mathrm{vo2}}$ | 4340 | $\text{kg}/\text{m}^3$ |
| Specific heat | $C_{p,\mathrm{vo2}}$ | 690 | $\text{J}/(\text{kg}\cdot\text{K})$ |
| Thermal conductivity | $k_{\mathrm{vo2}}$ | 6.0 | $\text{W}/(\text{m}\cdot\text{K})$ |
| Baseline insulating conductivity | $\sigma_{\mathrm{vo2,ins}}$ | 1000.0 | $\text{S}/\text{m}$ |
| Metallic conductivity | $\sigma_{\mathrm{vo2,met}}$ | $1.0 \times 10^5$ | $\text{S}/\text{m}$ |
| Electron mobility (carrier modulation) | $\mu_e$ | $0.2 \times 10^{-4}$ | $\text{m}^2/(\text{V}\cdot\text{s})$ |
| MIT transition temperature | $T_{\mathrm{mit}}$ | 341.15 | K |
| MIT smoothing half-width | $\Delta T_{\mathrm{mit}}$ | 3.0 | K |

**Active conductivity expression (P-004 corrected sign):**
```text
delta_sigma_carrier = -mu_e * es.Dz / t_vo2
sigma_vo2_active = max(10.0[S/m], sigma_vo2_ins + delta_sigma_carrier)
                 + (sigma_vo2_met - sigma_vo2_ins) * flc2hs(T_eff - T_mit, dT_mit)
```
*(In Phase 1 write-hold, `T_eff = T_amb`; in Phase 2/3 coupled switching, `T_eff = T`.)*

### HZO Ferroelectric (`mat_fe`, Domain 4, $\mathrm{Hf}_{0.5}\mathrm{Zr}_{0.5}\mathrm{O}_2$ single-phase $Pca2_1$ LK)

| Property | Symbol | Value | Unit |
|---|---|---|---|
| Relative permittivity | $\varepsilon_{\mathrm{fe}}$ | 28.0 | — |
| Mass density | $\rho_{\mathrm{fe}}$ | 8400 | $\text{kg}/\text{m}^3$ |
| Specific heat | $C_{p,\mathrm{fe}}$ | 280 | $\text{J}/(\text{kg}\cdot\text{K})$ |
| Thermal conductivity | $k_{\mathrm{fe}}$ | 2.5 | $\text{W}/(\text{m}\cdot\text{K})$ |
| Curie temperature | $T_C$ | 673.15 | K |
| LK coefficient $\alpha_0$ | $\alpha_0$ | $1.3674084 \times 10^6$ | $\text{V}\cdot\text{m}/(\text{C}\cdot\text{K})$ |
| LK coefficient $\beta$ | $\beta_{\mathrm{fe}}$ | $+1.299038 \times 10^{10}$ | $\text{V}\cdot\text{m}^5/\text{C}^3$ |
| LK viscosity | $\gamma_{\mathrm{LK}}$ | 0.312 | $\text{V}\cdot\text{m}\cdot\text{s}/\text{C}$ |
| Pinning field | $E_{\mathrm{pin}}$ | $1.5 \times 10^8$ | $\text{V}/\text{m}$ |
| Pinning smoothing width | $\Delta E_{\mathrm{pin}}$ | $0.1 \times 10^8$ | $\text{V}/\text{m}$ |

> **Note:** `authoritative_model_config.json` (v1.1.0) reflects an earlier 0D/ODE configuration (`HfO2`, $\varepsilon_r = 25.0$). The active 3D COMSOL drivers use the HZO parameters above.

### SiO₂ Substrate (`mat_sub`, Domain 1) & Contacts (`mat_metal`, Domains 2, 5, 6)

| Material | $\varepsilon_r$ | $k$ ($\text{W}/(\text{m}\cdot\text{K})$) | $\rho$ ($\text{kg}/\text{m}^3$) | $C_p$ ($\text{J}/(\text{kg}\cdot\text{K})$) |
|---|---|---|---|---|
| `mat_sub` (SiO₂) | 3.9 | 1.4 | 2200 | 700 |
| `mat_metal` (Contacts) | — | 20.0 | 5220 | 540 |

### Graphene Layer (Boundary 16)

- **Electrostatic quantum capacitance (`es` -> `surf_gr`, all P-004/P-002 runs):**
  - $\alpha_{\mathrm{gr}} = 0.117714\;\text{C}/(\text{V}^2\cdot\text{m}^2)$, $V_{\mathrm{ref}} = 0.0\;\text{V}$, $\delta V = 1.0 \times 10^{-4}\;\text{V}$
  - $\sigma_{\mathrm{gr}} = -\alpha_{\mathrm{gr}} (V - V_{\mathrm{ref}}) \sqrt{(V - V_{\mathrm{ref}})^2 + \delta V^2}$
- **Thermal heat spreading (`ht` -> `HighlyConductiveLayer`, `RunP002GrapheneHeatSpreadingCheck.java` only):**
  - Thickness $d_s = 1.0\;\text{nm}$, $k_s = 201.0\;\text{W}/(\text{m}\cdot\text{K})$, $\rho_s = 737.0\;\text{kg}/\text{m}^3$, $C_{p,s} = 709.0\;\text{J}/(\text{kg}\cdot\text{K})$

---

## 3. Physics Interfaces & Boundary Conditions

| Interface | Type | Active Domains | Key Boundary Conditions |
|---|---|---|---|
| `dode` | Domain ODE (`u`, $P_z = P_{\mathrm{scale}} u$) | `4` (HZO) | $\gamma_{\mathrm{LK}} P_{\mathrm{scale}} \frac{du}{dt} = E_{\mathrm{eff}} \cdot \text{pin\_factor}$ |
| `es` | Electrostatics | `1, 3, 4` | `pot_gate` (Bnd 19): `V_gate` (write) / `0 V` (read); `gnd_sub` (Bnd 3): `0 V`; `gnd_src_es` (Bnd 11): `0 V`; `pot_drn_es` (Bnd 24): `cir.v_1`; `surf_gr` (Bnd 16): `sigma_gr` |
| `ec` | Conductive Media | `3` (VO₂) | `term_drn` (Bnd 24, Circuit Terminal `"1"`); `gnd_src` (Bnd 11): `0 V` |
| `cir` | Electrical Circuit | Global | `V1` (`V_src_t`), `Rload` ($50\;\text{k}\Omega$), `termI_drn` coupled to `ec` Terminal `"1"` |
| `ht` | Heat Transfer in Solids | `1, 2, 3, 4, 5, 6` | `hs_joule` (Dom 3): `Q0 = ec.Qh`; `temp_sink` (Bnd 3): **$T_{\mathrm{amb}} = 293.15\;\text{K}$**; all other exterior boundaries: thermal insulation (adiabatic) |

---

## 4. Waveform & Protocol Parameters (`RunP004CorrectedEightLevel5ns.java` / `RunP004JointRefinementTriad.java`)

- **8 Write Levels ($V_{\mathrm{write}}$):**
  `L0 (-1.80 V)`, `L1 (-1.55 V)`, `L2 (-1.40 V)`, `L3 (-1.20 V)`, `L4 (+1.20 V)`, `L5 (+1.40 V)`, `L6 (+1.55 V)`, `L7 (+1.80 V)`
- **Phase 1 (Write-Hold):** `t = 0 to 4.0 ns`, `p_gate_pulse = flc2hs(t - 0.2e-9, 0.1e-9) - flc2hs(t - 1.2e-9, 0.1e-9)`. Only `dode` and `es` active.
- **Phase 2 & 3 (Switching & Readback):** `t = 0 to 5.0 ns`, initialized from `withsol('sol_wh_k', comp1.u, setval(t, 4.0e-9))`.
  - Pre-read (`0.50 V`): `0 to 0.4 ns`
  - Drain spike (`2.40 V` for `Pulsed_Spike`, `0.00 V` for `Matched_Control`): `0.6 to 2.8 ns`
  - Post-read (`0.50 V`): `4.4 to 5.0 ns`
  - Stationary coupled (`es+ec+cir`) readbacks at `0.200 ns` (Pre) and `4.800 ns` (Post).

---

## 5. Mesh & Solver Settings

| Run | Mesh (`autoMeshSize`) | Tetrahedra | Max BDF Step | `rtol` | Linear Solver |
|---|---|---|---|---|---|
| `RunP004CorrectedEightLevel5ns` | Size `4` | 12,819 | `1.0e-11 s` (10 ps) | `1.0e-3` | MUMPS (`dDef`), Segregated (`se1`) |
| `RunP004JointRefinementTriad` | Size `3` (Fine 1) | 37,897 | `5.0e-12 s` (5 ps) | `3.0e-4` | MUMPS (`dDef`), Segregated (`se1`) |
| `RunP002GrapheneHeatSpreadingCheck` | Size `4` | 12,819 | `1.0e-11 s` (10 ps) | `1.0e-3` | MUMPS (`dDef`), Segregated (`se1`) |
