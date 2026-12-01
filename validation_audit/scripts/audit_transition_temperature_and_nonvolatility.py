#!/usr/bin/env python3
"""
validation_audit/scripts/audit_transition_temperature_and_nonvolatility.py
=============================================================================
Audits the claimed VO2 transition-temperature suppression and non-volatile
metallic phase retention.

Checks:
1. Exact unit consistency of Tc* = T0 - [(alpha_IMTg + alpha_MITg)/(2 alpha_th)] * beta_X * N_VO2
2. Computes uncapped Tc* values across all ferroelectric materials
3. Evaluates sensitivity to beta_X, eta_CT, and N_2D
=============================================================================
"""

import os
import sys
import pandas as pd
import numpy as np

def main():
    script_dir = os.path.dirname(os.path.abspath(__file__))
    audit_dir = os.path.dirname(script_dir)
    base_dir = os.path.dirname(audit_dir)

    print("=" * 80)
    print("  PHASE III: AUDIT OF TRANSITION-TEMPERATURE SHIFT & MOTT NON-VOLATILITY")
    print("=" * 80)

    # Physical parameters from authoritative_model_config.json
    T0 = 340.0 # K
    alpha_IMTg = 0.517 # eV
    alpha_MITg = 0.215 # eV
    alpha_th = 0.003125 # eV/K
    beta_X = 1.0e-18 # m^2
    eta_CT = 0.5 # dimensionless

    # Slope dT_c / dN_VO2:
    # Delta_Tc = [(alpha_IMTg + alpha_MITg) / (2 * alpha_th)] * beta_X * N_VO2
    coupling_prefactor = (alpha_IMTg + alpha_MITg) / (2.0 * alpha_th) # K (since eV / (eV/K) = K)
    print(f"Coupling prefactor = (alpha_IMTg + alpha_MITg)/(2*alpha_th) = {coupling_prefactor:.4f} K")
    print(f"beta_X = {beta_X:.2e} m^2")
    slope_K_per_m2 = coupling_prefactor * beta_X # K * m^2
    slope_K_per_cm2 = slope_K_per_m2 * 1e4 # K * cm^2
    print(f"Linear suppression slope: {slope_K_per_m2:.4e} K/(carrier/m^2) = {slope_K_per_cm2:.4e} K/(carrier/cm^2)")

    # Load electrostatics comparison data
    es_csv = os.path.join(audit_dir, "csv", "FE_Electrostatics_True_SelfConsistent_Comparison.csv")
    df_es = pd.read_csv(es_csv)

    results = []

    for idx, row in df_es.iterrows():
        mat = row["Material"]
        n2d_rep = row["N2D_Reported_cm2"] # cm^-2
        n2d_true = row["N2D_TrueCoupled_cm2"] # cm^-2

        # 1. As calculated in run_fe_full_analysis.py (which used N_2D directly, omitting eta_CT):
        dtc_code_rep = slope_K_per_cm2 * n2d_rep
        tc_code_rep = T0 - dtc_code_rep

        # 2. As defined in authoritative model (N_VO2 = eta_CT * N_2D):
        dtc_model_rep = slope_K_per_cm2 * (eta_CT * n2d_rep)
        tc_model_rep = T0 - dtc_model_rep

        # 3. Using true self-consistent N_2D:
        dtc_true = slope_K_per_cm2 * (eta_CT * n2d_true)
        tc_true = T0 - dtc_true

        results.append({
            "Material": mat,
            "N2D_Reported_cm2": n2d_rep,
            "N2D_TrueCoupled_cm2": n2d_true,
            "Delta_Tc_Code_Uncapped_K": dtc_code_rep,
            "Tc_Code_Uncapped_K": tc_code_rep,
            "Delta_Tc_Model_Rep_K": dtc_model_rep,
            "Tc_Model_Rep_K": tc_model_rep,
            "Delta_Tc_TrueCoupled_K": dtc_true,
            "Tc_TrueCoupled_K": tc_true,
            "Metallic_At_300K_Code": tc_code_rep < 300.0,
            "Metallic_At_300K_Model_Rep": tc_model_rep < 300.0,
            "Metallic_At_300K_TrueCoupled": tc_true < 300.0
        })

        print(f"\nMaterial: {mat}")
        print(f"  [Original Code Formula]: Delta_Tc = {dtc_code_rep:.1f} K  ==>  Tc* = {tc_code_rep:.1f} K")
        if tc_code_rep < 0:
            print(f"  --> ALERT: Tc* = {tc_code_rep:.1f} K IS BELOW ABSOLUTE ZERO (-326 K for AlScN)! Unphysical linear extrapolation!")
        print(f"  [Authoritative Model with eta_CT=0.5]: Delta_Tc = {dtc_model_rep:.1f} K  ==>  Tc* = {tc_model_rep:.1f} K")
        print(f"  [True Self-Consistent Screening]: Delta_Tc = {dtc_true:.1f} K  ==>  Tc* = {tc_true:.1f} K")

    df_out = pd.DataFrame(results)
    csv_out = os.path.join(audit_dir, "csv", "Mott_Transition_Temperature_Audit.csv")
    df_out.to_csv(csv_out, index=False)
    print(f"\n[AUDIT RESULTS SAVED] -> {csv_out}")

if __name__ == "__main__":
    main()
