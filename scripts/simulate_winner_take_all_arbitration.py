import numpy as np
import pandas as pd
import os

print("==========================================================================")
print("10-NEURON WINNER-TAKE-ALL COMPETITIVE FIRING CIRCUIT SIMULATION")
print("PASSIVE SHARED-RAIL RACE CONDITION vs ACTIVE CMOS CROSS-INHIBITION")
print("==========================================================================")

# Device & Thermal Parameters (calibrated from 3D COMSOL FEA)
T_amb = 293.15      # K
T_mit = 341.15      # K
dT_mit = 3.0        # K transition width
C_mem = 10.0e-15    # 10 fF membrane capacitance
C_th = 3.74e-17     # J/K heat capacity
G_th = 0.291e-6     # W/K thermal conductance (tau_th = 129 ps)
R_ins = 200.0e3     # 200 kohm insulating state
R_met = 2357.0      # 2.36 kohm metallic state
R_L = 50.0e3        # 50 kohm load resistance
R_tail = 2000.0     # 2.0 kohm shared rail resistor
V_dd = 2.05         # V supply bias

# Input Current Profiles:
# 1. Digit 0: Wide Margin (Winner = 0.6067 uA, Runner-up = 0.1165 uA, Margin = 80.8%)
I_digit0 = np.array([0.6067e-6, 0.1165e-6, 0.05e-6, 0.02e-6, 0.04e-6, 0.08e-6, 0.07e-6, 0.03e-6, 0.09e-6, 0.01e-6])

# 2. Digit 9: Narrow Margin (Winner = 0.4335 uA, Runner-up = 0.4106 uA, Margin = 5.28%, Delta_I = 22.9 nA)
I_digit9 = np.array([0.05e-6, 0.02e-6, 0.08e-6, 0.10e-6, 0.25e-6, 0.04e-6, 0.06e-6, 0.12e-6, 0.4106e-6, 0.4335e-6])

# 3. Ultra-Narrow Stress Margin (Winner = 0.4335 uA, Runner-up = 0.4330 uA, Margin = 0.016%, Delta_I = 0.5 nA)
I_ultranarrow = np.array([0.05e-6, 0.02e-6, 0.08e-6, 0.10e-6, 0.25e-6, 0.04e-6, 0.06e-6, 0.12e-6, 0.4330e-6, 0.4335e-6])

# Simulation parameters
dt = 0.1e-12        # 0.1 ps time step for sub-picosecond temporal resolution
t_max = 3.5e-9      # 3.5 ns total window
n_steps = int(t_max / dt)
time_vec = np.linspace(0, t_max, n_steps)

# Active CMOS cross-inhibition parameters
t_prop_cmos = 3.5e-12   # 3.5 ps propagation delay through dynamic NOR gate
R_clamp_on = 50.0       # 50 ohm active NMOS pull-down clamp resistance
I_thresh_sense = 15.0e-6 # 15 uA threshold current to trigger dynamic latch

def simulate_wta(I_diff, mode="passive", win_idx=9, run_idx=8):
    V = np.zeros(10)
    T = np.full(10, T_amb)
    fired = np.zeros(10, dtype=bool)
    fire_time = np.full(10, -1.0)
    max_T = np.full(10, T_amb)
    peak_I = np.zeros(10)

    # Active inhibition state
    latch_triggered = False
    t_latch_trigger = -1.0
    active_clamp_on = False
    winner_identified = -1

    # Record waveforms for winner and runner-up
    wave_t = []
    wave_V_win = []
    wave_V_run = []
    wave_T_win = []
    wave_T_run = []
    wave_I_win = []
    wave_I_run = []
    wave_V_rail = []

    for step in range(n_steps):
        t = step * dt

        # VO2 channel resistance via sigmoidal Mott phase transition
        s = 1.0 / (1.0 + np.exp(-(T - T_mit) / dT_mit))
        R_vo2 = R_ins - (R_ins - R_met) * s

        # Rail voltage calculation
        sum_V_RL = np.sum(V / R_L)
        V_rail = (V_dd / R_tail + sum_V_RL) / (1.0 / R_tail + 10.0 / R_L)

        # Active arbitration check
        if mode == "active":
            if not latch_triggered:
                for k in range(10):
                    I_k = V[k] / R_vo2[k]
                    if I_k >= I_thresh_sense:
                        latch_triggered = True
                        t_latch_trigger = t
                        winner_identified = k
                        break
            elif not active_clamp_on:
                if (t - t_latch_trigger) >= t_prop_cmos:
                    active_clamp_on = True

        # Neuron state update
        for k in range(10):
            I_vo2 = V[k] / R_vo2[k]
            if I_vo2 > peak_I[k]:
                peak_I[k] = I_vo2

            # Input current into membrane node
            I_in = (V_rail - V[k]) / R_L + I_diff[k]

            # In active mode: if clamp is active and neuron is NOT the winner, clamp through NMOS
            if mode == "active" and active_clamp_on and k != winner_identified:
                I_clamp = V[k] / R_clamp_on
                dVdt = (I_in - I_vo2 - I_clamp) / C_mem
            else:
                dVdt = (I_in - I_vo2) / C_mem

            V[k] += dVdt * dt
            if V[k] < 0.0:
                V[k] = 0.0

            # Thermal equation: C_th * dT/dt = Joule - Cool
            P_joule = V[k] * V[k] / R_vo2[k]
            P_cool = G_th * (T[k] - T_amb)
            dTdt = (P_joule - P_cool) / C_th
            T[k] += dTdt * dt

            if T[k] > max_T[k]:
                max_T[k] = T[k]

            if not fired[k] and T[k] >= T_mit:
                fired[k] = True
                fire_time[k] = t

        # Sub-sample waveforms every 50 steps (5 ps)
        if step % 50 == 0:
            wave_t.append(t * 1e9)
            wave_V_win.append(V[win_idx])
            wave_V_run.append(V[run_idx])
            wave_T_win.append(T[win_idx])
            wave_T_run.append(T[run_idx])
            wave_I_win.append((V[win_idx] / R_vo2[win_idx]) * 1e6)
            wave_I_run.append((V[run_idx] / R_vo2[run_idx]) * 1e6)
            wave_V_rail.append(V_rail)

    n_fired = np.sum(fired)
    t_win = fire_time[win_idx] * 1e9 if fired[win_idx] else -1.0
    t_run = fire_time[run_idx] * 1e9 if fired[run_idx] else -1.0
    delta_t_ps = (t_run - t_win) * 1e3 if (fired[win_idx] and fired[run_idx]) else -1.0

    return {
        'n_fired': n_fired,
        'win_fired': fired[win_idx],
        'run_fired': fired[run_idx],
        't_win_ns': t_win,
        't_run_ns': t_run,
        'delta_t_ps': delta_t_ps,
        'T_max_win_K': max_T[win_idx],
        'T_max_run_K': max_T[run_idx],
        'I_peak_win_uA': peak_I[win_idx] * 1e6,
        'I_peak_run_uA': peak_I[run_idx] * 1e6,
        'wave': pd.DataFrame({
            'Time_ns': wave_t,
            'V_winner_V': wave_V_win,
            'V_runner_V': wave_V_run,
            'T_winner_K': wave_T_win,
            'T_runner_K': wave_T_run,
            'I_winner_uA': wave_I_win,
            'I_runner_uA': wave_I_run,
            'V_rail_V': wave_V_rail
        })
    }

# Run evaluations across test matrix
test_cases = [
    ("Digit 0 (Wide 80.8% Margin)", I_digit0, 0, 1),
    ("Digit 9 (Narrow 5.28% Margin)", I_digit9, 9, 8),
    ("Stress Case (Ultra-Narrow 0.016% Margin)", I_ultranarrow, 9, 8)
]

summary_rows = []
wave_dfs = []

for case_name, I_vec, w_idx, r_idx in test_cases:
    # 1. Passive Shared-Rail
    res_pass = simulate_wta(I_vec, mode="passive", win_idx=w_idx, run_idx=r_idx)
    # 2. Active CMOS Dynamic Arbitration
    res_act = simulate_wta(I_vec, mode="active", win_idx=w_idx, run_idx=r_idx)

    # Save summary
    summary_rows.append({
        'Test_Case': case_name,
        'Inhibition_Scheme': 'Passive Shared-Rail (Baseline)',
        'Input_Margin_pct': 80.8 if "Digit 0" in case_name else (5.28 if "Digit 9" in case_name else 0.016),
        'Winner_Fired': res_pass['win_fired'],
        'RunnerUp_Fired': res_pass['run_fired'],
        'Total_Fired_Count': res_pass['n_fired'],
        'Winner_Latency_ns': round(res_pass['t_win_ns'], 4),
        'RunnerUp_Latency_ns': round(res_pass['t_run_ns'], 4) if res_pass['run_fired'] else "None (Quenched)",
        'Race_Window_delta_tau_ps': round(res_pass['delta_t_ps'], 1) if res_pass['run_fired'] else 0.0,
        'Winner_Peak_Temp_K': round(res_pass['T_max_win_K'], 1),
        'RunnerUp_Peak_Temp_K': round(res_pass['T_max_run_K'], 1),
        'Winner_Peak_Current_uA': round(res_pass['I_peak_win_uA'], 1),
        'RunnerUp_Peak_Current_uA': round(res_pass['I_peak_run_uA'], 1),
        'Arbitration_Verdict': 'SUCCESS (Single Winner)' if res_pass['n_fired'] == 1 else 'FAIL (Dual Firing Race Condition)'
    })

    summary_rows.append({
        'Test_Case': case_name,
        'Inhibition_Scheme': 'Active CMOS Cross-Inhibition (Proposed)',
        'Input_Margin_pct': 80.8 if "Digit 0" in case_name else (5.28 if "Digit 9" in case_name else 0.016),
        'Winner_Fired': res_act['win_fired'],
        'RunnerUp_Fired': res_act['run_fired'],
        'Total_Fired_Count': res_act['n_fired'],
        'Winner_Latency_ns': round(res_act['t_win_ns'], 4),
        'RunnerUp_Latency_ns': round(res_act['t_run_ns'], 4) if res_act['run_fired'] else "None (Quenched)",
        'Race_Window_delta_tau_ps': round(res_act['delta_t_ps'], 1) if res_act['run_fired'] else 0.0,
        'Winner_Peak_Temp_K': round(res_act['T_max_win_K'], 1),
        'RunnerUp_Peak_Temp_K': round(res_act['T_max_run_K'], 1),
        'Winner_Peak_Current_uA': round(res_act['I_peak_win_uA'], 1),
        'RunnerUp_Peak_Current_uA': round(res_act['I_peak_run_uA'], 1),
        'Arbitration_Verdict': 'SUCCESS (Single Winner)' if res_act['n_fired'] == 1 else 'FAIL (Dual Firing Race Condition)'
    })

    # Save waveform for Digit 9
    if "Digit 9" in case_name:
        df_w_pass = res_pass['wave'].copy()
        df_w_pass['Scheme'] = 'Passive_Shared_Rail'
        df_w_act = res_act['wave'].copy()
        df_w_act['Scheme'] = 'Active_CMOS_Arbitration'
        df_w_comb = pd.concat([df_w_pass, df_w_act], ignore_index=True)
        wave_dfs.append(df_w_comb)

# Export Summary CSV
df_sum = pd.DataFrame(summary_rows)
out_sum_csv = 'manuscript_data/06_reviewer_weaknesses_resolved/Winner_Take_All_Active_Arbitration_Comparison.csv'
df_sum.to_csv(out_sum_csv, index=False)
print(f"\nSaved WTA arbitration summary to: {out_sum_csv}")

# Export Waveforms CSV
if wave_dfs:
    df_waves = wave_dfs[0]
    out_wave_csv = 'manuscript_data/06_reviewer_weaknesses_resolved/Winner_Take_All_Active_Arbitration_Waveforms.csv'
    df_waves.to_csv(out_wave_csv, index=False)
    print(f"Saved WTA arbitration waveforms to: {out_wave_csv}")

print("\n--- RESULTS PREVIEW ---")
print(df_sum[['Test_Case', 'Inhibition_Scheme', 'Total_Fired_Count', 'Winner_Peak_Temp_K', 'RunnerUp_Peak_Temp_K', 'Arbitration_Verdict']].to_string())
