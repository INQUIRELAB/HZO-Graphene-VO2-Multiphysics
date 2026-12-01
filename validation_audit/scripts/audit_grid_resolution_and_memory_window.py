#!/usr/bin/env python3
"""
validation_audit/scripts/audit_grid_resolution_and_memory_window.py
=============================================================================
Audits the claimed 28.0 mV memory window.
Tests whether the reported Delta_V_SET is an artifact of the 501-point discrete
evaluation grid (7.0 V / 250 half-ramp steps = 28.0 mV).

Evaluates across grid resolutions:
- N = 251 (grid step = 56.0 mV)
- N = 501 (grid step = 28.0 mV, original)
- N = 1001 (grid step = 14.0 mV)
- N = 2001 (grid step = 7.0 mV)
- Exact interpolated root-finding (sub-millivolt accuracy)
=============================================================================
"""

import os
import sys
import numpy as np
import pandas as pd
from scipy.interpolate import interp1d

# Add scripts directory
script_dir = os.path.dirname(os.path.abspath(__file__))
audit_dir = os.path.dirname(script_dir)
base_dir = os.path.dirname(audit_dir)
sys.path.insert(0, os.path.join(base_dir, "scripts"))

import giv_pts_model as gpm

def test_switching_thresholds(n_points, v_eff_pos=0.470, v_eff_neg=0.0, r_th=543800.0, c_th=7.8e-17):
    cfg = gpm.get_config()
    cfg.R_th_on = r_th
    cfg.R_th_off = r_th * 1.5
    cfg.C_th_on = c_th
    cfg.C_th_off = c_th

    ramp_period = 100.0e-9
    max_voltage = 7.0

    def v_ramp_fn(t):
        return gpm.ramp_waveform(t, max_voltage=max_voltage, ramp_period=ramp_period)

    t_eval = np.linspace(0.0, ramp_period, n_points)
    delta_t = ramp_period / (n_points - 1)
    half_points = (n_points - 1) // 2
    delta_v_grid = (max_voltage / half_points) * 1000.0 # mV

    # Solve for +Pr state
    sol_p = gpm.solve_transient(vg=v_eff_pos, v_app_func=v_ramp_fn, t_span=(0.0, ramp_period),
                                cfg=cfg, is_graphene=True, t_eval=t_eval, include_latent_heat=True)
    tr_p = gpm.compute_derived_trace(t_arr=sol_p.t, fm_arr=sol_p.y[0], T_arr=sol_p.y[1],
                                     vg=v_eff_pos, v_app_func=v_ramp_fn, cfg=cfg)

    # Solve for -Pr state
    sol_n = gpm.solve_transient(vg=v_eff_neg, v_app_func=v_ramp_fn, t_span=(0.0, ramp_period),
                                cfg=cfg, is_graphene=True, t_eval=t_eval, include_latent_heat=True)
    tr_n = gpm.compute_derived_trace(t_arr=sol_n.t, fm_arr=sol_n.y[0], T_arr=sol_n.y[1],
                                     vg=v_eff_neg, v_app_func=v_ramp_fn, cfg=cfg)

    # Method 1: Discrete grid point extraction (as used in original code)
    idx_p = np.where(tr_p["fm"] >= cfg.fm_crit)[0]
    v_set_p_discrete = float(tr_p["V_app"][idx_p[0]]) if len(idx_p) > 0 else None

    idx_n = np.where(tr_n["fm"] >= cfg.fm_crit)[0]
    v_set_n_discrete = float(tr_n["V_app"][idx_n[0]]) if len(idx_n) > 0 else None

    mw_discrete = (v_set_n_discrete - v_set_p_discrete) * 1000.0 if (v_set_n_discrete and v_set_p_discrete) else 0.0

    # Method 2: Continuous interpolation root-finding
    # Find exact time where fm(t) == cfg.fm_crit
    t_interp_p = interp1d(tr_p["fm"][:half_points], sol_p.t[:half_points], kind="cubic", bounds_error=False)
    t_set_p_exact = float(t_interp_p(cfg.fm_crit))
    v_set_p_exact = v_ramp_fn(t_set_p_exact)

    t_interp_n = interp1d(tr_n["fm"][:half_points], sol_n.t[:half_points], kind="cubic", bounds_error=False)
    t_set_n_exact = float(t_interp_n(cfg.fm_crit))
    v_set_n_exact = v_ramp_fn(t_set_n_exact)

    mw_exact = (v_set_n_exact - v_set_p_exact) * 1000.0

    return {
        "N_Points": n_points,
        "Delta_V_Grid_mV": delta_v_grid,
        "V_SET_pos_Discrete_V": v_set_p_discrete,
        "V_SET_neg_Discrete_V": v_set_n_discrete,
        "MW_Discrete_mV": mw_discrete,
        "V_SET_pos_Exact_V": v_set_p_exact,
        "V_SET_neg_Exact_V": v_set_n_exact,
        "MW_Exact_mV": mw_exact,
        "Is_Grid_Artifact": abs(mw_discrete - delta_v_grid) < 1e-4
    }

def main():
    print("=" * 80)
    print("  PHASE VI: GRID RESOLUTION AUDIT OF THE 28.0 mV MEMORY WINDOW")
    print("=" * 80)

    grid_sizes = [251, 501, 1001, 2001, 4001]
    rows = []

    for n in grid_sizes:
        res = test_switching_thresholds(n)
        rows.append(res)
        print(f"Grid N = {res['N_Points']:4d} | Grid Step = {res['Delta_V_Grid_mV']:5.1f} mV | "
              f"Discrete MW = {res['MW_Discrete_mV']:5.1f} mV | Exact MW = {res['MW_Exact_mV']:6.2f} mV | "
              f"Grid Artifact: {res['Is_Grid_Artifact']}")

    df = pd.DataFrame(rows)
    csv_out = os.path.join(audit_dir, "csv", "Memory_Window_Grid_Convergence_Audit.csv")
    df.to_csv(csv_out, index=False)
    print(f"\n[AUDIT RESULTS SAVED] -> {csv_out}")

if __name__ == "__main__":
    main()
