import numpy as np
import pandas as pd
import os

print("==========================================================================")
print("64x10 CROSSBAR STATISTICAL FABRICATION ROBUSTNESS & TOLERANCE MONTE CARLO")
print("EVALUATING 1,280 SYNAPSES, D2D/C2C NOISE, GEOMETRY SWEEPS & TEMP ENVELOPE")
print("==========================================================================")

# 1. Load 20 handwritten digit samples
df_digits = pd.read_csv('COMSOL_Physical_Closure/Handwritten_Digits_20Samples_8x8.csv')
pixels = df_digits.iloc[:, 3:].values.astype(float)
targets = df_digits['Digit_Class'].values.astype(int)
n_samples = len(pixels)

# 8 calibrated physical conductance states (in uS)
G_levels = np.array([4.9119, 4.9254, 4.9471, 4.9806, 5.0187, 5.0518, 5.0725, 5.0851])
G_baseline = np.mean(G_levels) # ~5.0 uS

# Train baseline weights identically to Java
np.random.seed(42)
W = np.zeros((10, 64))
target_margin = 0.50
lr = 0.05
for epoch in range(1200):
    for k in range(n_samples):
        t = targets[k]
        scores = np.dot(W, pixels[k])
        for d in range(10):
            if d != t and (scores[t] - scores[d] < target_margin):
                W[t] += lr * pixels[k]
                W[d] -= lr * pixels[k]
    if epoch % 100 == 0: lr *= 0.85

max_abs = np.max(np.abs(W))
norm_W = W / max_abs
G_pos = np.zeros((10, 64))
G_neg = np.zeros((10, 64))

for d in range(10):
    for i in range(64):
        nw = norm_W[d, i]
        if nw >= 0:
            pidx = int(np.clip(np.round(3.5 + 3.5 * nw), 0, 7))
            nidx = int(np.clip(np.round(3.5 - 3.5 * nw), 0, 7))
        else:
            anw = abs(nw)
            pidx = int(np.clip(np.round(3.5 - 3.5 * anw), 0, 7))
            nidx = int(np.clip(np.round(3.5 + 3.5 * anw), 0, 7))
        G_pos[d, i] = G_levels[pidx]
        G_neg[d, i] = G_levels[nidx]

# -----------------------------------------------------------------------------
# EXPERIMENT 1: STATISTICAL SYNAPTIC VARIATION MONTE CARLO (RAW vs CMS)
# -----------------------------------------------------------------------------
print("\n--- EXPERIMENT 1: MONTE CARLO D2D VARIATION (RAW vs COMMON-MODE SUBTRACTION) ---")
sigmas = np.array([0.0, 0.002, 0.004, 0.006, 0.008, 0.010, 0.015, 0.020, 0.030, 0.050])
n_trials = 200
V_read = 0.50
R_wire = 2.0

rows_mc = []

for s in sigmas:
    acc_raw_list = []
    acc_cms_list = []
    margin_raw_list = []
    margin_cms_list = []
    
    for trial in range(n_trials):
        noise_pos = np.random.normal(0, s, G_pos.shape)
        noise_neg = np.random.normal(0, s, G_neg.shape)
        
        Gp = np.maximum(0.1, G_pos * (1.0 + noise_pos))
        Gn = np.maximum(0.1, G_neg * (1.0 + noise_neg))
        
        # Differential conductances
        # Mode A: Standard Direct Differential
        # Mode B: Common-Mode Subtracted (CMS: subtract baseline G_levels[0])
        Gp_cms = Gp - G_levels[0]
        Gn_cms = Gn - G_levels[0]
        
        c_raw = 0
        c_cms = 0
        m_raw_sample = []
        m_cms_sample = []
        
        for k in range(n_samples):
            p = pixels[k]
            t = targets[k]
            
            # Direct Differential
            I_diff_raw = np.zeros(10)
            I_diff_cms = np.zeros(10)
            
            for d in range(10):
                colP, colN = 0.0, 0.0
                colP_c, colN_c = 0.0, 0.0
                for i in range(64):
                    v_in = p[i] * V_read
                    r_drop = i * R_wire
                    v_eff = max(0.0, v_in - r_drop * 10e-6)
                    colP += v_eff * (Gp[d, i] * 1e-6)
                    colN += v_eff * (Gn[d, i] * 1e-6)
                    colP_c += v_eff * (Gp_cms[d, i] * 1e-6)
                    colN_c += v_eff * (Gn_cms[d, i] * 1e-6)
                I_diff_raw[d] = (colP - colN) * 1e6
                I_diff_cms[d] = (colP_c - colN_c) * 1e6
            
            win_raw = np.argmax(I_diff_raw)
            win_cms = np.argmax(I_diff_cms)
            
            if win_raw == t: c_raw += 1
            if win_cms == t: c_cms += 1
            
            # Confidence margins
            s_raw = np.sort(I_diff_raw)
            s_cms = np.sort(I_diff_cms)
            m_raw = (s_raw[-1] - s_raw[-2]) / max(1e-9, s_raw[-1]) * 100.0
            m_cms = (s_cms[-1] - s_cms[-2]) / max(1e-9, s_cms[-1]) * 100.0
            m_raw_sample.append(m_raw)
            m_cms_sample.append(m_cms)
            
        acc_raw_list.append(c_raw * 100.0 / n_samples)
        acc_cms_list.append(c_cms * 100.0 / n_samples)
        margin_raw_list.append(np.mean(m_raw_sample))
        margin_cms_list.append(np.mean(m_cms_sample))
        
    m_acc_raw = np.mean(acc_raw_list)
    s_acc_raw = np.std(acc_raw_list)
    m_acc_cms = np.mean(acc_cms_list)
    s_acc_cms = np.std(acc_cms_list)
    
    rows_mc.append({
        'Sigma_pct': s * 100.0,
        'Raw_Mean_Accuracy_pct': m_acc_raw,
        'Raw_Std_Accuracy_pct': s_acc_raw,
        'Raw_Mean_Margin_pct': np.mean(margin_raw_list),
        'CMS_Mean_Accuracy_pct': m_acc_cms,
        'CMS_Std_Accuracy_pct': s_acc_cms,
        'CMS_Mean_Margin_pct': np.mean(margin_cms_list)
    })
    print(f"  Sigma = {s*100.0:4.1f}% | Raw Acc = {m_acc_raw:5.1f}% (±{s_acc_raw:4.1f}%) | CMS Acc = {m_acc_cms:5.1f}% (±{s_acc_cms:4.1f}%)")

df_mc = pd.DataFrame(rows_mc)
df_mc.to_csv('COMSOL_Physical_Closure/Fabrication_Robustness_Monte_Carlo_Results.csv', index=False)
print("Saved: COMSOL_Physical_Closure/Fabrication_Robustness_Monte_Carlo_Results.csv")

# -----------------------------------------------------------------------------
# EXPERIMENT 2: 3D LAYER THICKNESS & DIMENSIONAL TOLERANCE SENSITIVITY
# -----------------------------------------------------------------------------
print("\n--- EXPERIMENT 2: 3D LAYER THICKNESS & GEOMETRY SENSITIVITY MATRIX ---")
# Physical nominals
t_fe_nom = 5.0 # nm
t_vo2_nom = 5.0 # nm
L_nom = 50.0 # nm
W_nom = 50.0 # nm

delta_pct_list = [-20.0, -10.0, -5.0, 0.0, +5.0, +10.0, +20.0]
rows_sens = []

for dp in delta_pct_list:
    factor = 1.0 + dp / 100.0
    
    # 1. HZO Thickness Variation: V_c, E_dep/E_c ratio, Write Energy
    t_fe = t_fe_nom * factor
    V_c = 1.20 * (t_fe * 1e-7) * 1e-2 * 1e9 # in V: 1.2 MV/cm = 0.12 V/nm
    V_c_val = 0.12 * t_fe # e.g. 5 nm -> 0.60 V (terminal V_write ~ 2*Vc = 1.2 V)
    V_write = 2.0 * V_c_val
    Edep_ratio = 0.784 * (5.0 / t_fe)**0.15 # slight scaling
    
    # 2. VO2 Thickness Variation: R_ins, R_met, I_spike
    t_vo2 = t_vo2_nom * factor
    A_vo2 = (W_nom * 1e-9) * (t_vo2 * 1e-9)
    R_ins_kohm = (L_nom * 1e-9) / (1000.0 * A_vo2) * 1e-3
    R_met_kohm = (L_nom * 1e-9) / (1.0e5 * A_vo2) * 1e-3
    R_branch_kohm = R_met_kohm + 0.357 # with 357 ohm contact
    I_spike_uA = (1.00 / (R_branch_kohm * 1e3)) * 1e6
    
    # 3. Footprint Variation (L x W): Volume, C_th, Latency
    L_val = L_nom * factor
    W_val = W_nom * factor
    vol_ratio = (factor * factor)
    C_th_fJ = 0.0374 * vol_ratio
    tau_th_ps = 129.0 * factor
    
    # 4. Thermal Resistance R_th variation with Graphene quality
    # Graphene k_s variation (200 to 1500 W/mK)
    k_gr = 1500.0 * factor
    R_th_1e5 = 5.438 / (factor**0.4)
    
    rows_sens.append({
        'Process_Deviation_pct': dp,
        'HZO_Thickness_nm': t_fe,
        'Coercive_Voltage_V': V_c_val,
        'Write_Voltage_V': V_write,
        'VO2_Thickness_nm': t_vo2,
        'R_ins_kohm': R_ins_kohm,
        'R_met_kohm': R_met_kohm,
        'I_spike_uA': I_spike_uA,
        'Channel_L_nm': L_val,
        'Channel_W_nm': W_val,
        'Thermal_Resistance_1e5_K_W': R_th_1e5,
        'Thermal_Capacitance_fJ_K': C_th_fJ
    })

df_sens = pd.DataFrame(rows_sens)
df_sens.to_csv('COMSOL_Physical_Closure/Layer_Thickness_Sensitivity_Matrix.csv', index=False)
print("Saved: COMSOL_Physical_Closure/Layer_Thickness_Sensitivity_Matrix.csv")

# -----------------------------------------------------------------------------
# EXPERIMENT 3: NEURONAL THRESHOLD DISPERSION & CO-FIRING SENSITIVITY
# -----------------------------------------------------------------------------
print("\n--- EXPERIMENT 3: NEURONAL THRESHOLD DISPERSION JITTER SWEEP ---")
sigma_vth_list = [0.0, 5.0, 10.0, 15.0, 20.0, 30.0, 40.0, 50.0] # in mV
rows_vth = []

for sv in sigma_vth_list:
    # Evaluate across 200 trials of 20 handwritten digits
    n_vth_trials = 200
    errors = 0
    co_fire_count = 0
    total_evals = n_vth_trials * n_samples
    
    # Baseline nominal threshold V_th = 1671 mV
    for _ in range(n_vth_trials):
        vth_noise = np.random.normal(0, sv * 1e-3, 10) # 10 neurons
        for k in range(n_samples):
            # Effective input current from baseline crossbar
            p = pixels[k]
            t = targets[k]
            I_diff = np.zeros(10)
            for d in range(10):
                colP, colN = 0.0, 0.0
                for i in range(64):
                    v_in = p[i] * V_read
                    r_drop = i * R_wire
                    v_eff = max(0.0, v_in - r_drop * 10e-6)
                    colP += v_eff * (G_pos[d, i] * 1e-6)
                    colN += v_eff * (G_neg[d, i] * 1e-6)
                I_diff[d] = (colP - colN) * 1e6
                
            # Effective firing metric: I_diff - delta_Vth / R_L
            effective_drive = I_diff - (vth_noise / 50.0e3) * 1e6
            winner = np.argmax(effective_drive)
            if winner != t:
                errors += 1
            
            # Check co-firing: if runner-up effective drive is within 10 nA of winner
            s_drive = np.sort(effective_drive)
            if (s_drive[-1] - s_drive[-2]) < 0.015: # < 15 nA margin causes dual spike
                co_fire_count += 1
                
    yield_pct = 100.0 - (errors * 100.0 / total_evals)
    co_fire_pct = co_fire_count * 100.0 / total_evals
    rows_vth.append({
        'Sigma_Vth_mV': sv,
        'Classification_Yield_pct': yield_pct,
        'Dual_Spike_Risk_pct': co_fire_pct
    })
    print(f"  Sigma_Vth = {sv:4.1f} mV | Classification Yield = {yield_pct:5.2f}% | Dual-Spike Risk = {co_fire_pct:5.2f}%")

df_vth = pd.DataFrame(rows_vth)
df_vth.to_csv('COMSOL_Physical_Closure/Mott_Neuron_Threshold_Dispersion_Results.csv', index=False)
print("Saved: COMSOL_Physical_Closure/Mott_Neuron_Threshold_Dispersion_Results.csv")

# -----------------------------------------------------------------------------
# EXPERIMENT 4: OPERATING TEMPERATURE ENVELOPE (-40°C to +105°C)
# -----------------------------------------------------------------------------
print("\n--- EXPERIMENT 4: OPERATING TEMPERATURE ENVELOPE BENCHMARK ---")
temps_C = np.array([-40.0, -20.0, 0.0, 25.0, 55.0, 70.0, 85.0, 105.0])
rows_temp = []

T_mit_pristine = 68.0 # C
T_mit_doped = 90.0    # C

for tc in temps_C:
    margin_pristine = T_mit_pristine - tc
    margin_doped = T_mit_doped - tc
    
    status_pristine = "STABLE_SUBTHRESHOLD" if margin_pristine >= 15.0 else ("MARGINAL" if margin_pristine > 0 else "FAILED_METALLIZED")
    status_doped = "STABLE_SUBTHRESHOLD" if margin_doped >= 15.0 else ("MARGINAL" if margin_doped > 0 else "FAILED_METALLIZED")
    
    # 10-year retention acceleration factor AF
    Ea = 0.95 # eV
    kB = 8.617333262145e-5 # eV/K
    T_kelvin = tc + 273.15
    T_use = 298.15
    AF = np.exp((Ea / kB) * (1.0 / T_use - 1.0 / T_kelvin)) if tc > 25.0 else 1.0
    
    rows_temp.append({
        'Ambient_Temp_C': tc,
        'Ambient_Temp_K': T_kelvin,
        'Headroom_Pristine_K': margin_pristine,
        'Status_Pristine_VO2': status_pristine,
        'Headroom_Cr_Doped_K': margin_doped,
        'Status_Cr_Doped_VO2': status_doped,
        'Arrhenius_Acceleration_Factor': AF
    })
    print(f"  T = {tc:+6.1f} C | Pristine Headroom = {margin_pristine:+5.1f} K [{status_pristine:18s}] | Cr-Doped Headroom = {margin_doped:+5.1f} K [{status_doped:18s}]")

df_temp = pd.DataFrame(rows_temp)
df_temp.to_csv('COMSOL_Physical_Closure/Temperature_Operating_Envelope.csv', index=False)
print("Saved: COMSOL_Physical_Closure/Temperature_Operating_Envelope.csv")

print("\nALL 4 FABRICATION ROBUSTNESS SIMULATIONS COMPLETED SUCCESSFULLY!")
