import numpy as np
import pandas as pd
import os

print("==========================================================================")
print("1,000-TRIAL MONTE CARLO NEUROMORPHIC CROSSBAR NOISE AUDIT (CORRECTED)")
print("EVALUATING IMPOSED CONDUCTANCE VARIATION ON 64x10 CLASSIFIER")
print("==========================================================================")

# 1. Load handwritten digit dataset (64 input pixels per sample, 10 digit classes)
csv_digits = 'COMSOL_Physical_Closure/Handwritten_Digits_20Samples_8x8.csv'
if not os.path.exists(csv_digits):
    raise FileNotFoundError(f"Digit dataset not found at {csv_digits}")

df_digits = pd.read_csv(csv_digits)
pixels = df_digits.iloc[:, 3:].values.astype(float)
targets = df_digits['Digit_Class'].values.astype(int)
n_samples = len(pixels)

# Baseline 8 levels (3.47% window, t_vo2 = 5 nm, Pr = 14.1 uC/cm2)
G_base_levels = np.array([4.9119, 4.9254, 4.9471, 4.9806, 5.0187, 5.0518, 5.0725, 5.0851])

# Scaled 8 levels (13.53% window, t_vo2 = 2 nm, Pr = 30 uC/cm2)
# Extracted from 3D_Conductance_Window_Scaling_Matrix.csv: G_min = 4.6351, G_max = 5.3077 uS
G_scaled_levels = np.linspace(4.6351, 5.3077, 8)

# Train weights using perceptron margin learning on digit vectors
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
    if epoch % 100 == 0:
        lr *= 0.85

max_abs = np.max(np.abs(W))
norm_W = W / max_abs

# Map weights to differential pairs for both windows
def map_weights(G_levels, norm_W):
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
    return G_pos, G_neg

G_pos_base, G_neg_base = map_weights(G_base_levels, norm_W)
G_pos_scaled, G_neg_scaled = map_weights(G_scaled_levels, norm_W)

# Monte Carlo simulation configuration
n_trials = 1000
sigmas = np.array([0.0, 0.002, 0.004, 0.006, 0.008, 0.010, 0.015, 0.020, 0.030])
V_read = 0.50 # V
R_wire = 2.0  # Ohm per segment wire resistance

summary_rows = []
trial_rows = []

print(f"Executing {n_trials} Monte Carlo trials per noise level across {len(sigmas)} sigma values...")
np.random.seed(12345)

for s in sigmas:
    acc_base_trials = []
    acc_scaled_trials = []
    margin_uA_base_trials = []
    margin_uA_scaled_trials = []
    rel_margin_base_trials = []
    rel_margin_scaled_trials = []

    for trial in range(n_trials):
        # Baseline window with noise
        noise_p_b = np.random.normal(0, s, G_pos_base.shape)
        noise_n_b = np.random.normal(0, s, G_neg_base.shape)
        Gp_b = np.maximum(0.1, G_pos_base * (1.0 + noise_p_b))
        Gn_b = np.maximum(0.1, G_neg_base * (1.0 + noise_n_b))

        # Scaled window with noise
        noise_p_s = np.random.normal(0, s, G_pos_scaled.shape)
        noise_n_s = np.random.normal(0, s, G_neg_scaled.shape)
        Gp_s = np.maximum(0.1, G_pos_scaled * (1.0 + noise_p_s))
        Gn_s = np.maximum(0.1, G_neg_scaled * (1.0 + noise_n_s))

        c_base, c_scaled = 0, 0
        m_uA_b_sample, m_uA_s_sample = [], []
        m_rel_b_sample, m_rel_s_sample = [], []

        for k in range(n_samples):
            p = pixels[k]
            t = targets[k]

            I_diff_b = np.zeros(10)
            I_diff_s = np.zeros(10)

            for d in range(10):
                colP_b, colN_b = 0.0, 0.0
                colP_s, colN_s = 0.0, 0.0
                for i in range(64):
                    v_in = p[i] * V_read
                    r_drop = i * R_wire
                    v_eff = max(0.0, v_in - r_drop * 10e-6)
                    colP_b += v_eff * (Gp_b[d, i] * 1e-6)
                    colN_b += v_eff * (Gn_b[d, i] * 1e-6)
                    colP_s += v_eff * (Gp_s[d, i] * 1e-6)
                    colN_s += v_eff * (Gn_s[d, i] * 1e-6)
                I_diff_b[d] = (colP_b - colN_b) * 1e6 # in uA
                I_diff_s[d] = (colP_s - colN_s) * 1e6 # in uA

            if np.argmax(I_diff_b) == t:
                c_base += 1
            if np.argmax(I_diff_s) == t:
                c_scaled += 1

            s_b = np.sort(I_diff_b)
            s_s = np.sort(I_diff_s)

            # Absolute current margin between winner and runner-up in uA
            dm_b = max(0.0, s_b[-1] - s_b[-2])
            dm_s = max(0.0, s_s[-1] - s_s[-2])
            m_uA_b_sample.append(dm_b)
            m_uA_s_sample.append(dm_s)

            # Relative confidence margin: normalized to full differential dynamic span
            span_b = max(1e-4, s_b[-1] - s_b[0])
            span_s = max(1e-4, s_s[-1] - s_s[0])
            m_rel_b_sample.append(min(100.0, (dm_b / span_b) * 100.0))
            m_rel_s_sample.append(min(100.0, (dm_s / span_s) * 100.0))

        acc_b = c_base * 100.0 / n_samples
        acc_s = c_scaled * 100.0 / n_samples
        acc_base_trials.append(acc_b)
        acc_scaled_trials.append(acc_s)

        mean_muA_b = np.mean(m_uA_b_sample)
        mean_muA_s = np.mean(m_uA_s_sample)
        margin_uA_base_trials.append(mean_muA_b)
        margin_uA_scaled_trials.append(mean_muA_s)

        mean_mrel_b = np.mean(m_rel_b_sample)
        mean_mrel_s = np.mean(m_rel_s_sample)
        rel_margin_base_trials.append(mean_mrel_b)
        rel_margin_scaled_trials.append(mean_mrel_s)

        # Record trial row (sub-sampled: first 50 trials per sigma for detailed export)
        if trial < 50:
            trial_rows.append({
                'Conductance_Variation_Sigma_pct': s * 100.0,
                'Trial_Index': trial,
                'Baseline_Accuracy_pct': acc_b,
                'Scaled_Accuracy_pct': acc_s,
                'Baseline_Margin_uA': round(mean_muA_b, 4),
                'Scaled_Margin_uA': round(mean_muA_s, 4),
                'Baseline_Relative_Margin_pct': round(mean_mrel_b, 2),
                'Scaled_Relative_Margin_pct': round(mean_mrel_s, 2)
            })

    acc_base_arr = np.array(acc_base_trials)
    acc_scaled_arr = np.array(acc_scaled_trials)

    mean_acc_b = np.mean(acc_base_arr)
    std_acc_b = np.std(acc_base_arr)
    yield_95_b = np.mean(acc_base_arr >= 95.0) * 100.0

    mean_acc_s = np.mean(acc_scaled_arr)
    std_acc_s = np.std(acc_scaled_arr)
    yield_95_s = np.mean(acc_scaled_arr >= 95.0) * 100.0

    mean_margin_uA_b = np.mean(margin_uA_base_trials)
    mean_margin_uA_s = np.mean(margin_uA_scaled_trials)
    mean_margin_rel_b = np.mean(rel_margin_base_trials)
    mean_margin_rel_s = np.mean(rel_margin_scaled_trials)

    print(f"Sigma = {s*100.0:4.1f}% | Base Acc = {mean_acc_b:5.2f}% (Yield {yield_95_b:5.1f}%, Margin {mean_margin_uA_b:.4f} uA / {mean_margin_rel_b:.1f}%) | Scaled Acc = {mean_acc_s:5.2f}% (Yield {yield_95_s:5.1f}%, Margin {mean_margin_uA_s:.4f} uA / {mean_margin_rel_s:.1f}%)")

    summary_rows.append({
        'Conductance_Variation_Sigma_pct': s * 100.0,
        'Num_Monte_Carlo_Trials': n_trials,
        'Baseline_Mean_Accuracy_pct': round(mean_acc_b, 2),
        'Baseline_Std_Accuracy_pct': round(std_acc_b, 2),
        'Baseline_Yield_Ge_95_pct': round(yield_95_b, 1),
        'Baseline_Mean_Current_Margin_uA': round(mean_margin_uA_b, 4),
        'Baseline_Mean_Relative_Margin_pct': round(mean_margin_rel_b, 2),
        'Scaled_Mean_Accuracy_pct': round(mean_acc_s, 2),
        'Scaled_Std_Accuracy_pct': round(std_acc_s, 2),
        'Scaled_Yield_Ge_95_pct': round(yield_95_s, 1),
        'Scaled_Mean_Current_Margin_uA': round(mean_margin_uA_s, 4),
        'Scaled_Mean_Relative_Margin_pct': round(mean_margin_rel_s, 2),
        'Yield_Improvement_Delta_pct': round(yield_95_s - yield_95_b, 1)
    })

# Export Summary CSV
df_sum = pd.DataFrame(summary_rows)
out_sum_csv = 'manuscript_data/06_reviewer_weaknesses_resolved/Crossbar_Array_Noise_Monte_Carlo_Audit.csv'
df_sum.to_csv(out_sum_csv, index=False)
print(f"\nSaved summary audit results to: {out_sum_csv}")

# Export Trial-Level Outputs CSV
df_trials = pd.DataFrame(trial_rows)
out_trial_csv = 'manuscript_data/06_reviewer_weaknesses_resolved/Crossbar_Array_Noise_Monte_Carlo_Trial_Outputs.csv'
df_trials.to_csv(out_trial_csv, index=False)
print(f"Saved trial-level outputs to: {out_trial_csv}")

# Also save the script into manuscript_data/06_reviewer_weaknesses_resolved/
with open(__file__, 'r') as f_src:
    src_code = f_src.read()
with open('manuscript_data/06_reviewer_weaknesses_resolved/run_monte_carlo_noise_audit.py', 'w') as f_dest:
    f_dest.write(src_code)
print("Saved script to: manuscript_data/06_reviewer_weaknesses_resolved/run_monte_carlo_noise_audit.py")
