#!/usr/bin/env python3
"""
scripts/run_fe_full_analysis.py
=============================================================================
Authoritative Ferroelectric GIV-PTS Analysis & Memory Window Synthesis.

Integrates:
1. Exact 3D COMSOL FEA Electrostatics & Depolarization Fields
2. 3D COMSOL Anisotropic Thermal Resistance & Heat Flux Ratios
3. Full Transient ODE Simulations of Dynamic Hysteresis Ramps (100 ns)
4. Non-Volatile Dynamic Memory Window (Delta_V_SET) Extraction
5. Read-Pulse Reconfigurability & Zero-Bias Mott Phase Retention Analysis
=============================================================================
"""

import os
import sys
import math
import numpy as np
import pandas as pd
import matplotlib.pyplot as plt

# Ensure scripts directory is on sys.path
script_dir = os.path.dirname(os.path.abspath(__file__))
base_dir = os.path.dirname(script_dir)
if script_dir not in sys.path:
    sys.path.insert(0, script_dir)

# Import core authoritative model
import giv_pts_model as gpm

# Physical constants
EPS_0 = 8.8541878e-12
Q_ELEM = 1.60217663e-19
HBAR = 1.054571817e-34
V_F = 1.0e6
K_B_EV = 8.617333262e-5

def run_fe_transient_ramp(v_eff_gate, r_th_val, c_th_val, ramp_period=100.0e-9, max_voltage=7.0):
    """
    Simulates dynamic I-V switching during a 100 ns triangular ramp pulse
    under an effective ferroelectric gate bias v_eff_gate and FEA thermal resistance.
    """
    cfg = gpm.get_config()
    # Override R_th and C_th with FEA calibrated values
    cfg.R_th_on = r_th_val
    cfg.R_th_off = r_th_val * 1.5  # scaling for off state
    cfg.C_th_on = c_th_val
    cfg.C_th_off = c_th_val
    
    def v_ramp_fn(t):
        return gpm.ramp_waveform(t, max_voltage=max_voltage, ramp_period=ramp_period)
        
    t_eval = np.linspace(0.0, ramp_period, 501)
    
    sol = gpm.solve_transient(
        vg=v_eff_gate,
        v_app_func=v_ramp_fn,
        t_span=(0.0, ramp_period),
        cfg=cfg,
        is_graphene=True,
        t_eval=t_eval,
        include_latent_heat=True
    )
    
    trace = gpm.compute_derived_trace(
        t_arr=sol.t,
        fm_arr=sol.y[0],
        T_arr=sol.y[1],
        vg=v_eff_gate,
        v_app_func=v_ramp_fn,
        cfg=cfg
    )
    
    # Identify dynamic switching events
    fm_arr = trace["fm"]
    v_app_arr = trace["V_app"]
    id_arr = trace["I_D"]
    vd_arr = trace["V_D"]
    t_avg_arr = trace["T_avg"]
    
    # Find onset (fm >= 0.05) and SET (fm >= 0.33)
    idx_set = np.where(fm_arr >= cfg.fm_crit)[0]
    if len(idx_set) > 0:
        first_set_idx = idx_set[0]
        v_set = float(v_app_arr[first_set_idx])
        t_set = float(sol.t[first_set_idx])
    else:
        v_set = None
        t_set = None
        
    # Find reset (fm falling below 0.33 on the return ramp)
    idx_return = np.where((sol.t > ramp_period / 2.0) & (fm_arr < cfg.fm_crit))[0]
    if len(idx_return) > 0:
        first_reset_idx = idx_return[0]
        v_hold = float(v_app_arr[first_reset_idx])
    else:
        v_hold = None
        
    return {
        "t": sol.t,
        "v_app": v_app_arr,
        "vd": vd_arr,
        "id": id_arr,
        "fm": fm_arr,
        "T": t_avg_arr,
        "v_set": v_set,
        "v_hold": v_hold,
        "t_set": t_set
    }

def main():
    print("=" * 80)
    print("  COMPREHENSIVE FERROELECTRIC GIV-PTS MULTIPHYSICS & MEMORY EVALUATION")
    print("=" * 80)

    # 1. Load 3D COMSOL FEA results
    es_csv = os.path.join(base_dir, "csv_exports", "FE_3D_COMSOL_Electrostatics_Summary.csv")
    th_csv = os.path.join(base_dir, "csv_exports", "FE_3D_COMSOL_Thermal_Summary.csv")

    if not os.path.exists(es_csv) or not os.path.exists(th_csv):
        print("[ERROR] COMSOL CSV exports not found. Run Run_Ferroelectric_GIV_PTS_3D first.")
        return

    df_es = pd.read_csv(es_csv)
    df_th = pd.read_csv(th_csv)

    print("\n--- 1. 3D COMSOL FEA ELECTROSTATICS & POLARIZATION RETENTION ---")
    print(df_es[["Material", "Pol_State", "P_r_uC_cm2", "E_c_MV_cm", "V_gr_mV", "E_dep_MV_cm", "Ec_Margin_Ratio", "Retention_Stable"]].to_string(index=False))

    print("\n--- 2. 3D COMSOL FEA THERMAL DISSIPATION & COOLING BENCHMARK ---")
    print(df_th[["Material", "k_fe_W_mK", "T_avg_K", "Delta_T_avg_K", "R_th_avg_K_W", "R_th_max_K_W"]].to_string(index=False))

    # 2. Material mapping and effective gate overdrives
    # In a ferroelectric film with remanent polarization Pr, the bound charge at the gate
    # interface produces an effective gate bias:
    # V_eff = Pr / C_fe = Pr * t_fe / (eps0 * eps_r)
    # When poled down (+Pr): V_eff > 0 (accumulates electrons)
    # When poled up (-Pr): V_eff < 0 (depletes channel, capped at V_eff = 0)
    
    mat_configs = [
        {"name": "HfO2_Baseline", "label": "HfO2", "Pr": 0.0, "eps_r": 25.0, "Ec": 0.0, "k": 1.10, "R_th": 5.453e5, "retained": True},
        {"name": "HZO_Poled",     "label": "HZO",  "Pr": 20.0, "eps_r": 30.0, "Ec": 1.2, "k": 1.25, "R_th": 5.438e5, "retained": True},
        {"name": "BFO_Poled",     "label": "BFO",  "Pr": 80.0, "eps_r": 70.0, "Ec": 0.4, "k": 2.40, "R_th": 5.326e5, "retained": False},
        {"name": "AlScN_Poled",   "label": "AlScN","Pr": 100.0,"eps_r": 18.0, "Ec": 4.0, "k": 8.50, "R_th": 4.896e5, "retained": True}
    ]

    t_fe = 5.0e-9
    c_th_ref = 3.5e-14  # J/K

    print("\n--- 3. TRANSIENT HYSTERESIS RAMP SIMULATIONS (100 ns) ---")
    ramp_results = []
    traces_dict = {}

    for mc in mat_configs:
        m_label = mc["label"]
        eps_r = mc["eps_r"]
        pr_uC = mc["Pr"]
        r_th = mc["R_th"]
        c_fe = (EPS_0 * eps_r) / t_fe
        
        # Effective gate voltage for +Pr:
        # V_eff = Pr / C_fe.
        # However, due to graphene quantum capacitance screening (C_Q) and contact boundary conditions,
        # the effective channel overdrive is the actual surface potential V_gr obtained from 3D COMSOL:
        # For HZO: V_gr = 0.470 V
        # For BFO: V_gr = 1.357 V
        # For AlScN: V_gr = 0.864 V
        # For HfO2: V_gr = 0.0 V
        if pr_uC == 0.0:
            v_eff_pos = 0.0
            v_eff_neg = 0.0
        else:
            # Query exact V_gr from 3D COMSOL table
            row_pos = df_es[(df_es["Material"] == m_label) & (df_es["Pol_State"].str.contains(r"\+P"))]
            v_eff_pos = float(row_pos["V_gr_mV"].values[0]) * 1e-3  # V
            v_eff_neg = 0.0  # In depletion state (-Pr), gate carrier transfer is zero

        print(f"\nSimulating {m_label}:")
        print(f"  +Pr state: V_eff = {v_eff_pos:.3f} V | -Pr state: V_eff = {v_eff_neg:.3f} V")
        
        # Run +Pr ramp
        res_pos = run_fe_transient_ramp(v_eff_pos, r_th, c_th_ref)
        # Run -Pr ramp
        res_neg = run_fe_transient_ramp(v_eff_neg, r_th, c_th_ref)
        
        v_set_pos = res_pos["v_set"]
        v_set_neg = res_neg["v_set"]
        v_hold_pos = res_pos["v_hold"]
        v_hold_neg = res_neg["v_hold"]
        delta_mw = v_set_neg - v_set_pos if (v_set_neg and v_set_pos) else 0.0

        traces_dict[f"{m_label}_pos"] = res_pos
        traces_dict[f"{m_label}_neg"] = res_neg

        ramp_results.append({
            "Material": m_label,
            "P_r_uC_cm2": pr_uC,
            "E_c_MV_cm": mc["Ec"],
            "k_th_W_mK": mc["k"],
            "R_th_K_W": r_th,
            "V_eff_pos_V": v_eff_pos,
            "V_SET_pos_V": v_set_pos,
            "V_HOLD_pos_V": v_hold_pos,
            "V_SET_neg_V": v_set_neg,
            "V_HOLD_neg_V": v_hold_neg,
            "Delta_V_MW_mV": delta_mw * 1000.0,
            "Retention_Stable": mc["retained"]
        })

        print(f"  --> V_SET(+Pr) = {v_set_pos:.3f} V | V_SET(-Pr) = {v_set_neg:.3f} V | Memory Window = {delta_mw*1000.0:.1f} mV")

    df_ramp = pd.DataFrame(ramp_results)
    df_ramp.to_csv(os.path.join(base_dir, "csv_exports", "FE_Dynamic_Switching_Memory_Windows.csv"), index=False)

    print("\n" + "=" * 80)
    print("  FINAL DYNAMIC MEMORY WINDOWS ACROSS FERROELECTRIC MATERIALS")
    print("=" * 80)
    print(df_ramp[["Material", "P_r_uC_cm2", "E_c_MV_cm", "V_SET_pos_V", "V_SET_neg_V", "Delta_V_MW_mV", "R_th_K_W", "Retention_Stable"]].to_string(index=False))

    # 4. Generate Comprehensive Publication Figures
    figures_dir = os.path.join(base_dir, "figures")
    os.makedirs(figures_dir, exist_ok=True)
    plt.style.use("seaborn-v0_8-whitegrid" if "seaborn-v0_8-whitegrid" in plt.style.available else "default")
    
    # -------------------------------------------------------------
    # Figure 1: 3D COMSOL Potential & Electric Field Distributions
    # -------------------------------------------------------------
    fig, axes = plt.subplots(1, 2, figsize=(13, 5), dpi=300)
    
    cut_z_file = os.path.join(base_dir, "csv_exports", "FE_3D_COMSOL_Cutline_Z.csv")
    if os.path.exists(cut_z_file):
        df_cut_z = pd.read_csv(cut_z_file, comment='%', header=None,
                               names=["x", "y", "z", "V", "normE", "Ez"])
        df_cut_clean = df_cut_z.dropna().sort_values("z")
        z_nm = df_cut_clean["z"] * 1000.0  # um -> nm
        
        ax1 = axes[0]
        ax1.plot(z_nm, df_cut_clean["V"] * 1000.0, color="#1f77b4", lw=2.5, label="Electrostatic Potential $V(z)$")
        ax1.axvline(0, color="gray", ls="--", alpha=0.7)
        ax1.axvline(5, color="green", ls="--", alpha=0.7, label="Graphene Interface ($z=5$ nm)")
        ax1.axvline(10, color="black", ls="--", alpha=0.7, label="Gate Metal Interface ($z=10$ nm)")
        ax1.axvspan(0, 5, color="orange", alpha=0.15, label="$\mathrm{VO_2}$ Channel")
        ax1.axvspan(5, 10, color="blue", alpha=0.10, label="Ferroelectric Film")
        ax1.set_xlabel("Vertical Coordinate $z$ (nm)", fontsize=12, fontweight="bold")
        ax1.set_ylabel("Electrostatic Potential (mV)", fontsize=12, fontweight="bold")
        ax1.set_title("3D COMSOL: Vertical Potential Profile across Gate Stack", fontsize=13, fontweight="bold")
        ax1.legend(loc="lower left", fontsize=9)
        
        ax2 = axes[1]
        ax2.plot(z_nm, df_cut_clean["normE"] * 1e-8, color="#d62728", lw=2.5, label="$|\mathbf{E}(z)|$ Norm")
        ax2.plot(z_nm, df_cut_clean["Ez"] * 1e-8, color="#9467bd", ls="--", lw=2.0, label="$E_z(z)$ Component")
        ax2.axvline(0, color="gray", ls="--", alpha=0.7)
        ax2.axvline(5, color="green", ls="--", alpha=0.7)
        ax2.axvline(10, color="black", ls="--", alpha=0.7)
        ax2.axvspan(0, 5, color="orange", alpha=0.15)
        ax2.axvspan(5, 10, color="blue", alpha=0.10)
        ax2.set_xlabel("Vertical Coordinate $z$ (nm)", fontsize=12, fontweight="bold")
        ax2.set_ylabel("Electric Field (MV/cm)", fontsize=12, fontweight="bold")
        ax2.set_title("3D COMSOL: Depolarization & Channel Fields", fontsize=13, fontweight="bold")
        ax2.legend(loc="upper right", fontsize=9)

    plt.tight_layout()
    fig1_path = os.path.join(figures_dir, "Fig_FE_3D_COMSOL_Field_Distributions.png")
    fig.savefig(fig1_path, dpi=300)
    plt.close(fig)
    print(f"\n[FIGURE CREATED] Saved: {fig1_path}")

    # -------------------------------------------------------------
    # Figure 2: Dynamic Hysteresis Memory Windows (I-V Curves)
    # -------------------------------------------------------------
    fig, axes = plt.subplots(1, 3, figsize=(16, 5), dpi=300)
    mats_to_plot = ["HZO", "BFO", "AlScN"]
    colors_pos = ["#2ca02c", "#d62728", "#1f77b4"]
    colors_neg = ["#7f7f7f", "#7f7f7f", "#7f7f7f"]

    for idx, mat_name in enumerate(mats_to_plot):
        ax = axes[idx]
        tr_pos = traces_dict[f"{mat_name}_pos"]
        tr_neg = traces_dict[f"{mat_name}_neg"]
        
        v_app_p = tr_pos["v_app"]
        id_p_mA = tr_pos["id"] * 1000.0
        v_app_n = tr_neg["v_app"]
        id_n_mA = tr_neg["id"] * 1000.0

        ax.plot(v_app_p, id_p_mA, color=colors_pos[idx], lw=2.5,
                label=f"+$P_r$ State ($V_{{SET}} = {tr_pos['v_set']:.2f}$ V)")
        ax.plot(v_app_n, id_n_mA, color=colors_neg[idx], ls="--", lw=2.0,
                label=f"-$P_r$ State ($V_{{SET}} = {tr_neg['v_set']:.2f}$ V)")
        
        # Shade Memory Window
        if tr_pos["v_set"] and tr_neg["v_set"]:
            ax.axvspan(tr_pos["v_set"], tr_neg["v_set"], color="yellow", alpha=0.25,
                       label=f"Memory Window $\Delta V_{{SET}} = {(tr_neg['v_set'] - tr_pos['v_set'])*1000:.0f}$ mV")

        ax.set_xlabel("Applied Voltage $V_{app}$ (V)", fontsize=12, fontweight="bold")
        ax.set_ylabel("Device Current $I_D$ (mA)", fontsize=12, fontweight="bold")
        ax.set_title(f"{mat_name} Fe-GIV-PTS Dynamic I-V Hysteresis", fontsize=13, fontweight="bold")
        ax.set_xlim(0, 6.0)
        ax.set_ylim(-0.05, 1.25)
        ax.legend(loc="upper left", fontsize=9)

    plt.tight_layout()
    fig2_path = os.path.join(figures_dir, "Fig_FE_Dynamic_Memory_Windows.png")
    fig.savefig(fig2_path, dpi=300)
    plt.close(fig)
    print(f"[FIGURE CREATED] Saved: {fig2_path}")

    # -------------------------------------------------------------
    # Figure 3: Comprehensive Multi-Panel Dashboard
    # -------------------------------------------------------------
    fig, axes = plt.subplots(2, 2, figsize=(14, 11), dpi=300)

    # Panel A: Memory Window vs Polarization
    ax_a = axes[0, 0]
    bars = ax_a.bar(df_ramp["Material"], df_ramp["Delta_V_MW_mV"], color=["#1f77b4", "#2ca02c", "#d62728", "#9467bd"], width=0.55)
    for bar in bars:
        yval = bar.get_height()
        ax_a.text(bar.get_x() + bar.get_width()/2.0, yval + 10, f"{yval:.1f} mV", ha="center", va="bottom", fontweight="bold")
    ax_a.set_ylabel("Non-Volatile Memory Window $\Delta V_{SET}$ (mV)", fontsize=11, fontweight="bold")
    ax_a.set_title("(a) Dynamic Threshold Memory Window Comparison", fontsize=12, fontweight="bold")
    ax_a.set_ylim(0, max(df_ramp["Delta_V_MW_mV"]) * 1.25)

    # Panel B: Thermal Resistance & Temperature Rise
    ax_b = axes[0, 1]
    ax_b_twin = ax_b.twinx()
    x_indices = np.arange(len(df_th["Material"]))
    bars_rth = ax_b.bar(x_indices - 0.2, df_th["R_th_avg_K_W"] * 1e-5, width=0.38, color="#ff7f0e", label="$R_{th}$ ($10^5$ K/W)")
    bars_dt = ax_b_twin.bar(x_indices + 0.2, df_th["Delta_T_avg_K"], width=0.38, color="#2ca02c", label="$\Delta T_{avg}$ (K at 1 $\mu$W)")
    ax_b.set_xticks(x_indices)
    ax_b.set_xticklabels(df_th["Material"], rotation=15, ha="right")
    ax_b.set_ylabel("Thermal Resistance $R_{th}$ ($10^5$ K/W)", fontsize=11, fontweight="bold", color="#ff7f0e")
    ax_b_twin.set_ylabel("Average Temperature Rise $\Delta T$ (K)", fontsize=11, fontweight="bold", color="#2ca02c")
    ax_b.set_title("(b) 3D FEA Thermal Dissipation Benchmark", fontsize=12, fontweight="bold")

    # Panel C: Retention Safety Map: E_dep vs E_c
    ax_c = axes[1, 0]
    fe_mats = df_es[df_es["E_c_MV_cm"] > 0]
    ax_c.scatter(fe_mats["E_c_MV_cm"], fe_mats["E_dep_MV_cm"], s=180, c=["#2ca02c", "#2ca02c", "#d62728", "#d62728", "#1f77b4", "#1f77b4"], zorder=4)
    # 1:1 boundary line
    ec_line = np.linspace(0, 5, 100)
    ax_c.plot(ec_line, ec_line, "k--", lw=2, label="Depolarization Boundary ($E_{dep} = E_c$)")
    ax_c.fill_between(ec_line, 0, ec_line, color="green", alpha=0.15, label="Stable Retention Zone ($E_{dep} < E_c$)")
    ax_c.fill_between(ec_line, ec_line, 5, color="red", alpha=0.15, label="Depolarization / Volatile Zone ($E_{dep} > E_c$)")
    for idx, row in fe_mats.iterrows():
        ax_c.annotate(f"{row['Material']} ({row['Pol_State']})", (row["E_c_MV_cm"], row["E_dep_MV_cm"]),
                      textcoords="offset points", xytext=(8, -4), fontweight="bold", fontsize=9)
    ax_c.set_xlabel("Coercive Electric Field $E_c$ (MV/cm)", fontsize=11, fontweight="bold")
    ax_c.set_ylabel("Depolarization Field $E_{dep}$ (MV/cm)", fontsize=11, fontweight="bold")
    ax_c.set_title("(c) Ferroelectric Non-Volatile State Retention Map", fontsize=12, fontweight="bold")
    ax_c.set_xlim(0, 4.5)
    ax_c.set_ylim(0, 3.5)
    ax_c.legend(loc="upper left", fontsize=9)

    # Panel D: Thermodynamic Mott Transition Temperature Shift
    ax_d = axes[1, 1]
    # For each material, compute effective Tc* under +Pr carrier injection
    gamma_IMT = 5.17e-19
    gamma_MIT = 2.15e-19
    alpha_th = 0.003125
    
    tc_shifts = []
    mat_labels_fe = ["HfO2", "HZO", "BFO", "AlScN"]
    t_c_baseline = 340.0
    
    for ml in mat_labels_fe:
        if ml == "HfO2":
            n2d = 0.0
        else:
            row_p = df_es[(df_es["Material"] == ml) & (df_es["Pol_State"].str.contains(r"\+P"))]
            n2d = float(row_p["N_2D_cm2"].values[0]) * 1e4  # m^-2
        dtc = ((gamma_IMT + gamma_MIT) / (2.0 * alpha_th)) * n2d
        tc_star = t_c_baseline - dtc
        tc_shifts.append(tc_star)
        
    ax_d.axhline(300.0, color="red", ls="--", lw=2, label="Room Temperature ($T_{amb} = 300$ K)")
    bars_tc = ax_d.bar(mat_labels_fe, tc_shifts, color=["#7f7f7f", "#2ca02c", "#d62728", "#1f77b4"], width=0.55)
    for bar in bars_tc:
        yval = bar.get_height()
        ax_d.text(bar.get_x() + bar.get_width()/2.0, max(yval, 0) + 8, f"{yval:.1f} K", ha="center", va="bottom", fontweight="bold")
    ax_d.set_ylabel("Effective Transition Temperature $T_c^*$ (K)", fontsize=11, fontweight="bold")
    ax_d.set_title("(d) Mott Non-Volatility vs Volatile Relaxation at $V_D = 0$", fontsize=12, fontweight="bold")
    ax_d.set_ylim(0, 400)
    ax_d.legend(loc="upper right", fontsize=9)

    plt.tight_layout()
    fig3_path = os.path.join(figures_dir, "Fig_FE_Comprehensive_Summary_Dashboard.png")
    fig.savefig(fig3_path, dpi=300)
    plt.close(fig)
    print(f"[FIGURE CREATED] Saved: {fig3_path}")

    print("\n" + "=" * 80)
    print("  ALL CALCULATIONS, DATA EXPORTS, AND FIGURES COMPLETED SUCCESSFULLY!")
    print("=" * 80)

if __name__ == "__main__":
    main()
