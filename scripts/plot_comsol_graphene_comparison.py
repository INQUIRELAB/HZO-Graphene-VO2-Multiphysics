import os, sys
import pandas as pd
import numpy as np
import matplotlib.pyplot as plt

base_dir = r"."
es_csv = os.path.join(base_dir, "csv_exports", "FE_3D_COMSOL_Graphene_Comparison_Electrostatics.csv")
th_csv = os.path.join(base_dir, "csv_exports", "FE_3D_COMSOL_Graphene_Comparison_Thermal.csv")

df_es = pd.read_csv(es_csv)
df_th = pd.read_csv(th_csv)

fig, axes = plt.subplots(1, 2, figsize=(14, 5.5), dpi=300)
plt.style.use("seaborn-v0_8-whitegrid" if "seaborn-v0_8-whitegrid" in plt.style.available else "default")

# Panel 1: 3D COMSOL Depolarization Field vs Coercive Field
ax1 = axes[0]
mats = ["HZO (+Pr)", "AlScN (+Pr)", "BFO (+Pr)"]
edep_with = [
    df_es[(df_es["Material"]=="HZO") & (df_es["Pol_State"].str.contains(r"\+P")) & (df_es["Graphene"]=="WITH_GRAPHENE")]["E_dep_MV_cm"].values[0],
    df_es[(df_es["Material"]=="AlScN") & (df_es["Pol_State"].str.contains(r"\+P")) & (df_es["Graphene"]=="WITH_GRAPHENE")]["E_dep_MV_cm"].values[0],
    df_es[(df_es["Material"]=="BFO") & (df_es["Pol_State"].str.contains(r"\+P")) & (df_es["Graphene"]=="WITH_GRAPHENE")]["E_dep_MV_cm"].values[0]
]
edep_without = [
    df_es[(df_es["Material"]=="HZO") & (df_es["Pol_State"].str.contains(r"\+P")) & (df_es["Graphene"]=="WITHOUT_GRAPHENE")]["E_dep_MV_cm"].values[0],
    df_es[(df_es["Material"]=="AlScN") & (df_es["Pol_State"].str.contains(r"\+P")) & (df_es["Graphene"]=="WITHOUT_GRAPHENE")]["E_dep_MV_cm"].values[0],
    df_es[(df_es["Material"]=="BFO") & (df_es["Pol_State"].str.contains(r"\+P")) & (df_es["Graphene"]=="WITHOUT_GRAPHENE")]["E_dep_MV_cm"].values[0]
]
ec_vals = [1.20, 4.00, 0.40]

x = np.arange(len(mats))
w = 0.35

b1 = ax1.bar(x - w/2, edep_with, width=w, color="#2ca02c", alpha=0.9, label="WITH Graphene ($E_{dep}$)")
b2 = ax1.bar(x + w/2, edep_without, width=w, color="#d62728", alpha=0.9, label="WITHOUT Graphene ($E_{dep}$)")

# Plot Coercive fields as scatter points
ax1.scatter(x - w/2, ec_vals, color="black", s=90, zorder=5, marker="D", label="Coercive Field $E_c$")
ax1.scatter(x + w/2, ec_vals, color="black", s=90, zorder=5, marker="D")

for i, bar in enumerate(b1):
    ax1.text(bar.get_x() + bar.get_width()/2, bar.get_height() + 0.3, f"{edep_with[i]:.2f}", ha="center", va="bottom", fontweight="bold", fontsize=9)
for i, bar in enumerate(b2):
    ax1.text(bar.get_x() + bar.get_width()/2, bar.get_height() + 0.3, f"{edep_without[i]:.2f}", ha="center", va="bottom", fontweight="bold", fontsize=9)

ax1.set_xticks(x)
ax1.set_xticklabels(mats, fontsize=11, fontweight="bold")
ax1.set_ylabel("Depolarization Field $E_{dep}$ (MV/cm)", fontsize=11, fontweight="bold")
ax1.set_title("(a) 3D COMSOL FEA: Depolarization Field Explosion Without Graphene", fontsize=12, fontweight="bold")
ax1.set_ylim(0, 22)
ax1.legend(loc="upper right", fontsize=9)

# Panel 2: 3D COMSOL Thermal Resistance Comparison
ax2 = axes[1]
th_mats = ["HfO2", "HZO", "AlScN", "BFO"]
rth_with = [
    df_th[(df_th["Material"].str.contains("HfO2")) & (df_th["Graphene"]=="WITH_GRAPHENE")]["R_th_avg_K_W"].values[0] * 1e-5,
    df_th[(df_th["Material"].str.contains(r"HZO_\+P")) & (df_th["Graphene"]=="WITH_GRAPHENE")]["R_th_avg_K_W"].values[0] * 1e-5,
    df_th[(df_th["Material"].str.contains(r"AlScN_\+P")) & (df_th["Graphene"]=="WITH_GRAPHENE")]["R_th_avg_K_W"].values[0] * 1e-5,
    df_th[(df_th["Material"].str.contains(r"BFO_\+P")) & (df_th["Graphene"]=="WITH_GRAPHENE")]["R_th_avg_K_W"].values[0] * 1e-5
]
rth_without = [
    df_th[(df_th["Material"].str.contains("HfO2")) & (df_th["Graphene"]=="WITHOUT_GRAPHENE")]["R_th_avg_K_W"].values[0] * 1e-5,
    df_th[(df_th["Material"].str.contains(r"HZO_\+P")) & (df_th["Graphene"]=="WITHOUT_GRAPHENE")]["R_th_avg_K_W"].values[0] * 1e-5,
    df_th[(df_th["Material"].str.contains(r"AlScN_\+P")) & (df_th["Graphene"]=="WITHOUT_GRAPHENE")]["R_th_avg_K_W"].values[0] * 1e-5,
    df_th[(df_th["Material"].str.contains(r"BFO_\+P")) & (df_th["Graphene"]=="WITHOUT_GRAPHENE")]["R_th_avg_K_W"].values[0] * 1e-5
]

x2 = np.arange(len(th_mats))
b_th1 = ax2.bar(x2 - w/2, rth_with, width=w, color="#1f77b4", alpha=0.9, label="WITH Graphene ($R_{th}$)")
b_th2 = ax2.bar(x2 + w/2, rth_without, width=w, color="#ff7f0e", alpha=0.9, label="WITHOUT Graphene ($R_{th}$)")

for i, bar in enumerate(b_th1):
    ax2.text(bar.get_x() + bar.get_width()/2, bar.get_height() + 0.3, f"{rth_with[i]:.2f}", ha="center", va="bottom", fontweight="bold", fontsize=9)
for i, bar in enumerate(b_th2):
    ax2.text(bar.get_x() + bar.get_width()/2, bar.get_height() + 0.3, f"{rth_without[i]:.2f}", ha="center", va="bottom", fontweight="bold", fontsize=9)

ax2.set_xticks(x2)
ax2.set_xticklabels(th_mats, fontsize=11, fontweight="bold")
ax2.set_ylabel("Thermal Resistance $R_{th}$ ($10^5$ K/W)", fontsize=11, fontweight="bold")
ax2.set_title("(b) 3D COMSOL FEA: Channel Thermal Resistance Tripling", fontsize=12, fontweight="bold")
ax2.set_ylim(0, 20)
ax2.legend(loc="upper right", fontsize=9)

plt.tight_layout()
figures_dir = os.path.join(base_dir, "figures")
os.makedirs(figures_dir, exist_ok=True)
fig_out = os.path.join(figures_dir, "Fig_FE_3D_COMSOL_Graphene_Comparison_FEA.png")
fig.savefig(fig_out, dpi=300)
plt.close(fig)
print("Saved figure to:", fig_out)
