"""
Plot Numerical Convergence Audits:
1. COMSOL 3D Mesh Convergence (Elements: 12k -> 23k -> 70k)
2. Time-Grid Memory Window Discretization Artifact (28 mV -> 2.7 mV)
"""
import pandas as pd
import numpy as np
import matplotlib.pyplot as plt

plt.style.use('seaborn-v0_8-whitegrid' if 'seaborn-v0_8-whitegrid' in plt.style.available else 'default')
fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(14, 5.5))

# --- Subplot 1: COMSOL 3D Mesh Convergence ---
df_mesh = pd.read_csv("validation_audit/csv/COMSOL_3D_Mesh_Convergence_Audit.csv")
elements = df_mesh['Total_Elements']
rth = df_mesh['R_th_avg_K_W'] / 1e5
v_gr = df_mesh['V_gr_mV']

color = 'tab:red'
ax1.set_xlabel('Total 3D Finite Elements', fontsize=11, fontweight='bold')
ax1.set_ylabel(r'Thermal Resistance $R_{\rm th}$ [$10^5$ K/W]', color=color, fontsize=11, fontweight='bold')
line1 = ax1.plot(elements, rth, 'o-', color=color, lw=2.2, markersize=8, label=r'$R_{\rm th}$ (Heat Transfer)')
ax1.tick_params(axis='y', labelcolor=color)
ax1.set_ylim(5.3, 5.6)

# Annotate convergence
for i, txt in enumerate(df_mesh['Mesh_Level']):
    ax1.annotate(f"{txt}\n({df_mesh['Delta_Rth_RelPct'].iloc[i]} rel)",
                 (elements.iloc[i], rth.iloc[i]),
                 textcoords="offset points", xytext=(0, 10), ha='center', fontsize=9, fontweight='semibold')

ax1_twin = ax1.twinx()
color2 = 'tab:blue'
ax1_twin.set_ylabel(r'Interface Potential $V_{\rm gr}$ [mV]', color=color2, fontsize=11, fontweight='bold')
line2 = ax1_twin.plot(elements, v_gr, 's--', color=color2, lw=2.2, markersize=8, label=r'$V_{\rm gr}$ (Electrostatics)')
ax1_twin.tick_params(axis='y', labelcolor=color2)
ax1_twin.set_ylim(-3000, -2500)

ax1.set_title('A. 3D COMSOL Spatial Mesh Convergence\n(Levels 5, 4, 3: Asymptotic Error < 0.25%)', fontsize=12, fontweight='bold')

# --- Subplot 2: Time-Grid Discretization Artifact Audit ---
df_grid = pd.read_csv("validation_audit/csv/Memory_Window_Grid_Convergence_Audit.csv")

pts = df_grid['N_Points']
grid_res = df_grid['Delta_V_Grid_mV']
mw_discrete = df_grid['MW_Discrete_mV']
mw_exact = np.abs(df_grid['MW_Exact_mV'])

ax2.plot(pts, grid_res, 'k:', lw=1.8, label=r'Grid Spacing $\Delta V_{\rm grid}$')
ax2.plot(pts, mw_discrete, 'o-', color='purple', lw=2.2, markersize=8, label=r'Discrete $\Delta V_{\rm SET}$ (Grid Steps)')
ax2.plot(pts, mw_exact, 's--', color='green', lw=1.8, markersize=7, label=r'Continuous Spline $\Delta V_{\rm SET}$')
ax2.axhline(2.7, color='crimson', ls='--', lw=2.0, label=r'Converged Shift ($\approx 2.7$ mV at 4001 pts)')

# Highlight the 28 mV artifact point
ax2.annotate('ORIGINAL REPORT CLAIM\n"28.0 mV Memory Window"\n(= Exactly 1 Grid Step!)',
             xy=(501, 28.0), xytext=(1200, 24.0),
             arrowprops=dict(facecolor='black', shrink=0.08, width=1.5, headwidth=8),
             fontsize=9, fontweight='bold', bbox=dict(boxstyle="round,pad=0.3", fc="yellow", alpha=0.7))

ax2.set_xlabel(r'Time-Discretization Steps ($N_{\rm pts}$)', fontsize=11, fontweight='bold')
ax2.set_ylabel('Memory Window / Threshold Shift [mV]', fontsize=11, fontweight='bold')
ax2.set_title('B. Temporal Discretization Audit:\nCollapse of the "28 mV" Grid Artifact', fontsize=12, fontweight='bold')
ax2.set_xscale('log')
ax2.set_ylim(0, 32)
ax2.legend(loc='upper right', frameon=True, fontsize=9)

plt.tight_layout()
out_fig = "validation_audit/figures/Fig_Numerical_Convergence_Audit.png"
plt.savefig(out_fig, dpi=300)
print(f"[INFO] Numerical convergence audit figure saved to {out_fig}")
