#!/usr/bin/env python3
"""
validation_audit/scripts/audit_claim_to_evidence.py
Generates machine-readable claim-to-evidence audit matrix.
"""

import os
import sys
import pandas as pd

def main():
    script_dir = os.path.dirname(os.path.abspath(__file__))
    audit_dir = os.path.dirname(script_dir)

    claims = [
        {
            "claim_id": "C01",
            "claim_description": "HZO (+Pr) Depolarization field Edep = 0.9405 MV/cm, Ec = 1.20 MV/cm, Retention Margin = 21.6% (Stable)",
            "reported_value": "0.9405 MV/cm",
            "source_file": "comsol/Run_Ferroelectric_GIV_PTS_3D.java, csv_exports/FE_3D_COMSOL_Electrostatics_Summary.csv",
            "calculation_method": "COMSOL 3D stationary electrostatic solve at V_gate=0, Edep = |V_gr| / t_fe",
            "initial_status": "CONDITIONALLY SUPPORTED",
            "notes": "Calculated value matches COMSOL solution, but relies on decoupled analytical sigma_gr pre-solve."
        },
        {
            "claim_id": "C02",
            "claim_description": "AlScN (+Pr) Depolarization field Edep = 1.7270 MV/cm, Ec = 4.00 MV/cm, Retention Margin = 56.8% (Highly Stable)",
            "reported_value": "1.7270 MV/cm",
            "source_file": "comsol/Run_Ferroelectric_GIV_PTS_3D.java, csv_exports/FE_3D_COMSOL_Electrostatics_Summary.csv",
            "calculation_method": "COMSOL 3D stationary electrostatic solve at V_gate=0, Edep = |V_gr| / t_fe",
            "initial_status": "CONDITIONALLY SUPPORTED",
            "notes": "Calculated value matches COMSOL solution, but relies on decoupled analytical sigma_gr pre-solve."
        },
        {
            "claim_id": "C03",
            "claim_description": "BFO (+Pr) Depolarization field Edep = 2.7148 MV/cm, Ec = 0.40 MV/cm, Edep/Ec = 6.787 (Depolarization Failure)",
            "reported_value": "2.7148 MV/cm",
            "source_file": "comsol/Run_Ferroelectric_GIV_PTS_3D.java, csv_exports/FE_3D_COMSOL_Electrostatics_Summary.csv",
            "calculation_method": "COMSOL 3D stationary electrostatic solve at V_gate=0, Edep = |V_gr| / t_fe",
            "initial_status": "VERIFIED",
            "notes": "Correctly shows severe depolarization failure in sub-10 nm film."
        },
        {
            "claim_id": "C04",
            "claim_description": "Transferred carrier density into VO2 for AlScN is Delta_n = 5.688e20 cm^-3",
            "reported_value": "5.688e20 cm^-3",
            "source_file": "comsol/Run_Ferroelectric_GIV_PTS_3D.java line 344",
            "calculation_method": "Analytical pre-solve: Delta_n = (eta_CT * N_2D / t_vo2) with eta_CT=0.5, N_2D=5.688e14 cm^-2",
            "initial_status": "CONTRADICTED",
            "notes": "At the COMSOL solved potential V_gr = 0.8635 V, true Dirac N_2D is 5.48e13 cm^-2 (10.4x smaller)."
        },
        {
            "claim_id": "C05",
            "claim_description": "AlScN suppresses effective transition temperature Tc* below 300 K, locking metallic phase at zero bias (VD=0, VG=0)",
            "reported_value": "Tc* < 300 K (or ~0 K)",
            "source_file": "scripts/run_fe_full_analysis.py line 371-373",
            "calculation_method": "Linear kinetic barrier coupling formula Tc* = T0 - [(alpha_IMTg + alpha_MITg)/(2 alpha_th)] * N_2D",
            "initial_status": "CONTRADICTED",
            "notes": "Formula extrapolates linear coupling parameter beta_X=1e-18 by 3 orders of magnitude, predicting Tc* = -326 K (below absolute zero). Clamped in plot."
        },
        {
            "claim_id": "C06",
            "claim_description": "HZO and AlScN dynamic memory window is Delta_V_SET = 28.0 mV",
            "reported_value": "28.0 mV",
            "source_file": "scripts/run_fe_full_analysis.py line 206",
            "calculation_method": "100 ns ramp with 501 evaluation points: V_SET extracted from discrete grid points",
            "initial_status": "CONTRADICTED",
            "notes": "28.0 mV is exactly the time-step grid resolution (7.0 V / 250 half-ramp steps = 28.0 mV). Numerical artifact."
        },
        {
            "claim_id": "C07",
            "claim_description": "Without graphene, AlScN depolarization field explodes to 19.47 MV/cm, exceeding dielectric breakdown",
            "reported_value": "19.4726 MV/cm",
            "source_file": "comsol/Run_Ferroelectric_Graphene_Comparison_3D.java, csv_exports/FE_3D_COMSOL_Graphene_Comparison_Electrostatics.csv",
            "calculation_method": "COMSOL 3D solve with sigma_gr = 0 and linear uncharged dielectric VO2 (eps_r=40)",
            "initial_status": "CONTRADICTED",
            "notes": "19.47 MV/cm is an artifact of treating VO2 as a pure lossless dielectric without free carrier screening at 9.7 V drop."
        },
        {
            "claim_id": "C08",
            "claim_description": "Graphene reduces device thermal resistance by ~3.18x in HfO2/HZO and 2.08x in AlScN",
            "reported_value": "R_th: 5.44e5 vs 1.70e6 K/W (HZO), 4.90e5 vs 1.02e6 K/W (AlScN)",
            "source_file": "csv_exports/FE_3D_COMSOL_Graphene_Comparison_Thermal.csv",
            "calculation_method": "3D COMSOL Fourier heat transfer with and without HighlyConductiveLayer (ks=201 W/mK)",
            "initial_status": "VERIFIED",
            "notes": "Authentic COMSOL thermal simulation confirms in-plane heat spreading significantly lowers lumped thermal resistance."
        },
        {
            "claim_id": "C09",
            "claim_description": "Device achieves sub-fJ programming energy and > 10^10 cycle endurance",
            "reported_value": "< 1 fJ, > 10^10 cycles",
            "source_file": "FULL_3D_COMSOL_FERROELECTRIC_RESEARCH_REPORT.md Section 7",
            "calculation_method": "Order-of-magnitude extrapolation based on capacitive displacement Q*V without full circuit dissipation modeling",
            "initial_status": "NOT VERIFIED",
            "notes": "No dynamic write energy integration or experimental endurance testing was modeled."
        }
    ]

    df = pd.DataFrame(claims)
    out_csv = os.path.join(audit_dir, "provenance", "claim_to_evidence_map.csv")
    df.to_csv(out_csv, index=False)
    print(f"[CLAIM AUDIT MATRIX CREATED] {len(df)} claims documented -> {out_csv}")

if __name__ == "__main__":
    main()
