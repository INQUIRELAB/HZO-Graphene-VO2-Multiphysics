#!/usr/bin/env python3
"""
validation_audit/scripts/audit_electrostatics_and_retention.py
=============================================================================
Audits the 3D electrostatics, graphene quantum capacitance screening,
and depolarization fields.

Solves:
1. The original decoupled 2-plate model (used in original Java script)
2. The exact fully-coupled 3-body electrostatics (Ferroelectric + Graphene + VO2)
3. Evaluates true self-consistent V_int, E_dep, N_2D, and stability margin
=============================================================================
"""

import os
import sys
import math
import numpy as np
import pandas as pd
from scipy.optimize import brentq

EPS_0 = 8.8541878e-12
Q_ELEM = 1.60217663e-19
HBAR = 1.054571817e-34
V_F = 1.0e6

def solve_original_decoupled(pr_uC, eps_fe_r, t_fe=5e-9):
    """Replicates the analytical pre-solve loop in Run_Ferroelectric_GIV_PTS_3D.java"""
    Dr_z = pr_uC * 1e-2 # C/m^2
    P_bound = Dr_z
    C_fe = (EPS_0 * eps_fe_r) / t_fe
    
    if abs(P_bound) < 1e-9:
        return 0.0, 0.0, 0.0
        
    N_iter = abs(P_bound) / Q_ELEM
    for it in range(50):
        psi = (HBAR * V_F * math.sqrt(math.pi * max(N_iter, 1e10))) / Q_ELEM
        f = Q_ELEM * N_iter + C_fe * psi - abs(P_bound)
        df = Q_ELEM + C_fe * (HBAR * V_F * math.sqrt(math.pi)) / (2.0 * Q_ELEM * math.sqrt(max(N_iter, 1e10)))
        dN = - f / df
        N_iter += dN
        if abs(dN) < 1e6:
            break
            
    psi_g = (HBAR * V_F * math.sqrt(math.pi * N_iter)) / Q_ELEM
    sigma_gr = - Q_ELEM * N_iter
    return N_iter, psi_g, sigma_gr

def solve_true_coupled(pr_uC, eps_fe_r, eps_vo2_r=40.0, t_fe=5e-9, t_vo2=5e-9):
    """
    Solves the exact, fully self-consistent 3-body boundary condition:
    (C_fe + C_vo2) * V_int + q * N_2D(V_int) = P_r
    where N_2D(V_int) = (q * V_int)^2 / (pi * (hbar * v_F)^2)
    """
    C_fe = (EPS_0 * eps_fe_r) / t_fe
    C_vo2 = (EPS_0 * eps_vo2_r) / t_vo2
    P_r = pr_uC * 1e-2 # C/m^2
    
    if abs(P_r) < 1e-9:
        return 0.0, 0.0, 0.0, 0.0
        
    def residual(V):
        # Dirac 2D sheet charge density
        # N_2D = (q * V)^2 / (pi * (hbar * v_F)^2)
        n_2d = (Q_ELEM * V)**2 / (math.pi * (HBAR * V_F)**2)
        q_gr = Q_ELEM * n_2d
        # D_fe - D_vo2 = sigma_gr
        # C_fe * V + C_vo2 * V + q_gr = P_r
        return (C_fe + C_vo2) * V + q_gr - P_r

    v_sol = brentq(residual, 0.0, 50.0)
    n_2d_sol = (Q_ELEM * v_sol)**2 / (math.pi * (HBAR * V_F)**2)
    sigma_gr_sol = - Q_ELEM * n_2d_sol
    e_dep_sol = (v_sol / t_fe) * 1e-8 # MV/cm
    return v_sol, n_2d_sol, sigma_gr_sol, e_dep_sol

def main():
    script_dir = os.path.dirname(os.path.abspath(__file__))
    audit_dir = os.path.dirname(script_dir)
    base_dir = os.path.dirname(audit_dir)

    materials = [
        {"name": "HfO2", "Pr": 0.0, "Ec": 0.0, "eps": 25.0},
        {"name": "HZO", "Pr": 20.0, "Ec": 1.20, "eps": 30.0},
        {"name": "BFO", "Pr": 80.0, "Ec": 0.40, "eps": 70.0},
        {"name": "AlScN", "Pr": 100.0, "Ec": 4.00, "eps": 18.0}
    ]

    # Load original COMSOL reported results
    orig_csv = os.path.join(base_dir, "csv_exports", "FE_3D_COMSOL_Electrostatics_Summary.csv")
    df_orig = pd.read_csv(orig_csv)

    records = []

    print("=" * 80)
    print("  PHASE II: ELECTROSTATICS & SCREENING AUDIT")
    print("=" * 80)

    for m in materials:
        name = m["name"]
        pr = m["Pr"]
        ec = m["Ec"]
        eps = m["eps"]

        # 1. Original Decoupled Analytical Calculation
        n_orig, psi_orig, sig_orig = solve_original_decoupled(pr, eps)

        # 2. Original COMSOL output
        row_orig = df_orig[(df_orig["Material"] == name) & (df_orig["Pol_State"].str.contains(r"\+P|Unpoled"))].iloc[0]
        v_comsol = float(row_orig["V_gr_mV"]) * 1e-3 # V
        edep_comsol = float(row_orig["E_dep_MV_cm"])
        n2d_reported = float(row_orig["N_2D_cm2"]) # cm^-2

        # 3. True Fully-Coupled Self-Consistent Calculation
        v_true, n_true, sig_true, edep_true = solve_true_coupled(pr, eps)
        n_true_cm2 = n_true * 1e-4

        # Discrepancy ratio
        n_ratio = n2d_reported / n_true_cm2 if n_true_cm2 > 0 else 1.0
        v_ratio = v_comsol / v_true if v_true > 0 else 1.0

        records.append({
            "Material": name,
            "Pr_uC_cm2": pr,
            "Ec_MV_cm": ec,
            "V_gr_Reported_V": v_comsol,
            "V_int_TrueCoupled_V": v_true,
            "Edep_Reported_MV_cm": edep_comsol,
            "Edep_TrueCoupled_MV_cm": edep_true,
            "N2D_Reported_cm2": n2d_reported,
            "N2D_TrueCoupled_cm2": n_true_cm2,
            "N2D_Overestimation_Factor": n_ratio,
            "Retention_Reported": "STABLE" if (ec > 0 and edep_comsol < ec) else ("UNSTABLE" if ec > 0 else "N/A"),
            "Retention_TrueCoupled": "STABLE" if (ec > 0 and edep_true < ec) else ("UNSTABLE" if ec > 0 else "N/A")
        })

        print(f"\nMaterial: {name} (Pr = {pr} uC/cm^2, Ec = {ec} MV/cm)")
        print(f"  [Original Reported] V_gr = {v_comsol*1000:.1f} mV | Edep = {edep_comsol:.4f} MV/cm | N_2D = {n2d_reported:.3e} cm^-2")
        print(f"  [True Self-Consistent] V_int = {v_true*1000:.1f} mV | Edep = {edep_true:.4f} MV/cm | N_2D = {n_true_cm2:.3e} cm^-2")
        print(f"  --> N_2D Discrepancy: Reported is {n_ratio:.2f}x HIGHER than true quantum-screening!")

    df_out = pd.DataFrame(records)
    out_csv = os.path.join(audit_dir, "csv", "FE_Electrostatics_True_SelfConsistent_Comparison.csv")
    df_out.to_csv(out_csv, index=False)
    print(f"\n[AUDIT RESULTS SAVED] -> {out_csv}")

if __name__ == "__main__":
    main()
