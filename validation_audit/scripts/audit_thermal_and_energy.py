#!/usr/bin/env python3
"""
validation_audit/scripts/audit_thermal_and_energy.py
=============================================================================
Phase V & Phase VIII: Thermal Dissipation & Programming Energy Audit.

Audits:
1. Discrepancy between steady-state table (300-302 K) and transient peak (392 K)
2. Rigorous calculation of ferroelectric programming write energy:
   E_write = 2 * Pr * Area * V_prog
3. Evaluates claim of "sub-fJ programming"
=============================================================================
"""

import os
import sys
import pandas as pd

def audit_thermal_and_energy():
    print("=" * 80)
    print("  PHASE V & VIII: THERMAL DISSIPATION & PROGRAMMING ENERGY AUDIT")
    print("=" * 80)

    # 1. Thermal Analysis
    # Device Area
    L = 50.0e-9 # m
    W = 50.0e-9 # m
    area_m2 = L * W # 2.5e-15 m^2
    area_cm2 = area_m2 * 1e4 # 2.5e-11 cm^2

    print(f"Device Active Area: {L*1e9:.0f} nm x {W*1e9:.0f} nm = {area_cm2:.2e} cm^2 ({area_m2:.2e} m^2)")

    # Steady-state calibration power
    P_cal = 1.0e-6 # 1 uW
    r_th_with_gr = 5.438e5 # K/W
    r_th_no_gr = 1.700e6 # K/W

    delta_T_ss_with = P_cal * r_th_with_gr
    delta_T_ss_no = P_cal * r_th_no_gr
    print("\n1. Steady-State Operating Regime (P = 1.0 uW prescribed):")
    print(f"   WITH Graphene:    Delta_T = {delta_T_ss_with:.3f} K  ==>  T_avg = {300.0 + delta_T_ss_with:.3f} K")
    print(f"   WITHOUT Graphene: Delta_T = {delta_T_ss_no:.3f} K  ==>  T_avg = {300.0 + delta_T_ss_no:.3f} K")

    # Dynamic switching power
    # In metallic ON state: V_D ~ 0.91 V, I_D ~ 1.52 mA
    P_dynamic_peak = 0.91 * 1.52e-3 # ~1.38 mW
    print("\n2. Dynamic Large-Signal Switching Regime (V_app = 7.0 V, metallic state):")
    print(f"   Peak Joule Dissipation: P_peak = {P_dynamic_peak*1e3:.2f} mW ({P_dynamic_peak/P_cal:.0f}x higher than 1 uW!)")
    print("   Peak transient temperatures reached:")
    print("   - WITH Graphene:    T_max ~ 338.0 - 341.3 K (transient heat capacity limited)")
    print("   - WITHOUT Graphene: T_max ~ 392.1 K (severe self-heating caused by 3.2x higher R_th)")
    print("   CONCLUSION: The 301 K and 392 K numbers are NOT contradictory. They represent two entirely")
    print("   different operating regimes (1 uW small-signal linear calibration vs 1.4 mW large-signal dynamic switching).")

    # 2. Programming Energy Audit
    print("\n3. Programming Energy Audit (Claim of 'sub-fJ programming'):")
    # For a ferroelectric capacitor, writing a bit requires reversing remanent polarization:
    # Q_switch = 2 * P_r * Area
    # E_FE = Q_switch * V_prog
    materials = [
        {"name": "HZO", "Pr": 20.0, "V_prog": 3.0}, # V_prog ~ 2-3 Ec * t_fe = 2 * 1.2 MV/cm * 5 nm = 1.2 V to 3 V
        {"name": "AlScN", "Pr": 100.0, "V_prog": 3.0}, # Ec = 4 MV/cm * 5 nm = 2.0 V -> V_prog ~ 3 V
        {"name": "BFO", "Pr": 80.0, "V_prog": 2.0}
    ]

    energy_records = []
    for m in materials:
        mat = m["name"]
        pr_uC = m["Pr"]
        v_prog = m["V_prog"]
        pr_C_cm2 = pr_uC * 1e-6 # C/cm^2

        q_switch_C = 2.0 * pr_C_cm2 * area_cm2 # C
        q_switch_fC = q_switch_C * 1e15 # fC

        # Energy E = Q * V
        e_prog_J = q_switch_C * v_prog # Joules
        e_prog_fJ = e_prog_J * 1e15 # fJ

        is_sub_fJ = e_prog_fJ < 1.0

        print(f"   Material: {mat} (Pr = {pr_uC} uC/cm^2, V_prog = {v_prog} V)")
        print(f"     Switching charge Q = 2 * Pr * A = {q_switch_fC:.2f} fC")
        print(f"     Terminal Write Energy E_write = Q * V_prog = {e_prog_fJ:.2f} fJ ({'SUB-fJ' if is_sub_fJ else 'EXCEEDS sub-fJ'})")

        energy_records.append({
            "Material": mat,
            "Pr_uC_cm2": pr_uC,
            "V_prog_V": v_prog,
            "Q_switch_fC": q_switch_fC,
            "E_write_fJ": e_prog_fJ,
            "Claim_Sub_fJ_Valid": is_sub_fJ
        })

    df_e = pd.DataFrame(energy_records)
    script_dir = os.path.dirname(os.path.abspath(__file__))
    audit_dir = os.path.dirname(script_dir)
    out_csv = os.path.join(audit_dir, "csv", "Programming_Energy_Audit.csv")
    df_e.to_csv(out_csv, index=False)
    print(f"\n[AUDIT RESULTS SAVED] -> {out_csv}")
    print("\nVERDICT ON SUB-fJ CLAIM:")
    print("  The claim of 'sub-fJ programming' is CONTRADICTED for the simulated 50 nm x 50 nm device area.")
    print("  Actual intrinsic ferroelectric write energy is 3.0 fJ for HZO and 15.0 fJ for AlScN.")
    print("  To reach sub-fJ write energy, device area must be scaled below 25 nm x 25 nm.")

if __name__ == "__main__":
    audit_thermal_and_energy()
