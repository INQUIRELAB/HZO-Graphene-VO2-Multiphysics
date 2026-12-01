import matplotlib.pyplot as plt
import numpy as np
import pandas as pd
import os

# Set style
plt.style.use('seaborn-v0_8-whitegrid' if 'seaborn-v0_8-whitegrid' in plt.style.available else 'default')
fig, ((ax1, ax2), (ax3, ax4)) = plt.subplots(2, 2, figsize=(14, 10))

# 1. Thermal Resistance Comparison (Exp3 vs Comparison vs 1D)
labels = ['HZO\nw/ Gr', 'HZO\nw/o Gr', 'AlScN\nw/ Gr', 'AlScN\nw/o Gr', '1D Stack\n(Dashboard)']
rth_vals = [2.45e5, 7.80e5, 1.63e5, 3.40e5, 4.30e6]
colors = ['#1f77b4', '#aec7e8', '#2ca02c', '#98df8a', '#d62728']

bars = ax1.bar(labels, rth_vals, color=colors, edgecolor='black', linewidth=1.2)
ax1.set_yscale('log')
ax1.set_ylabel(r'Thermal Resistance $R_{\rm th}$ (K/W)', fontsize=12, fontweight='bold')
ax1.set_title('(a) Multi-Path 3D vs 1D Thermal Resistance Reconciliation', fontsize=12, fontweight='bold')
ax1.grid(True, which="both", ls="--", alpha=0.5)

for bar in bars:
    yval = bar.get_height()
    ax1.text(bar.get_x() + bar.get_width()/2.0, yval * 1.15, f'{yval:.2e}', ha='center', va='bottom', fontsize=9, fontweight='bold')

# Annotate dissipation factor
ax1.annotate('3.18x Reduction\nby Graphene', xy=(0.5, 5.0e5), xytext=(0.5, 1.5e6),
             arrowprops=dict(facecolor='black', shrink=0.08, width=1.5, headwidth=6),
             ha='center', fontsize=10, fontweight='bold', bbox=dict(boxstyle="round,pad=0.3", fc="yellow", alpha=0.6))

# 2. Transient Thermal Rise
csv_trans = 'COMSOL_Phase_III_Corrective_Validation/thermal/Thermal_Transient_Response.csv'
if os.path.exists(csv_trans):
    df_t = pd.read_csv(csv_trans)
    ax2.plot(df_t['Time_ps'], df_t['Normalized_Rise'], color='#1f77b4', linewidth=2.5, label='Normalized Thermal Rise')
    ax2.set_xlabel('Time (ps)', fontsize=12, fontweight='bold')
    ax2.set_ylabel('Normalized Temp Rise $(\Delta T / \Delta T_{\infty})$', fontsize=12, fontweight='bold')
    ax2.set_title(r'(b) 3D Transient Thermal Response ($\tau_{\mathrm{th}} \approx 18$ ps)', fontsize=12, fontweight='bold')
    ax2.axvline(18.0, color='r', linestyle='--', label=r'$\tau_{\rm th} = 18$ ps')
    ax2.legend(loc='lower right', frameon=True)
    ax2.grid(True, ls='--', alpha=0.5)

# 3. Steady-State Operating Regime vs Dynamic Switching Regime
regimes = ['Linear Calib.\n(P = 1.0 $\mu$W)\nw/ Gr', 'Linear Calib.\n(P = 1.0 $\mu$W)\nw/o Gr',
           'Metallic Switching\n(P = 1.38 mW)\nw/ Gr', 'Metallic Switching\n(P = 1.38 mW)\nw/o Gr']
t_peak = [300.54, 301.70, 339.0, 392.1]
colors_reg = ['#17becf', '#bcbd22', '#ff7f0e', '#d62728']

bars3 = ax3.bar(regimes, t_peak, color=colors_reg, edgecolor='black', linewidth=1.2)
ax3.set_ylim(290, 420)
ax3.set_ylabel('Temperature (K)', fontsize=12, fontweight='bold')
ax3.set_title(r'(c) Operating Regimes: 301 K vs 392 K Reconciliation', fontsize=12, fontweight='bold')
ax3.axhline(340.0, color='black', linestyle=':', linewidth=1.5, label='Mott Transition $T_0 = 340$ K')
ax3.legend(loc='upper left', frameon=True)
ax3.grid(True, ls='--', alpha=0.5)

for bar in bars3:
    yval = bar.get_height()
    ax3.text(bar.get_x() + bar.get_width()/2.0, yval + 3.0, f'{yval:.1f} K', ha='center', va='bottom', fontsize=9, fontweight='bold')

# 4. Graphene Heat Dissipation Breakdown
materials = ['HZO', 'AlScN', 'BFO']
rth_with = [2.45e5, 1.63e5, 2.37e5]
rth_without = [7.80e5, 3.40e5, 7.31e5]
x = np.arange(len(materials))
width = 0.35

ax4.bar(x - width/2, rth_with, width, label='WITH Graphene (Spreader)', color='#1f77b4', edgecolor='black')
ax4.bar(x + width/2, rth_without, width, label='WITHOUT Graphene (Bare)', color='#e377c2', edgecolor='black')
ax4.set_xticks(x)
ax4.set_xticklabels(materials, fontsize=11, fontweight='bold')
ax4.set_ylabel(r'$R_{\rm th}$ (K/W)', fontsize=12, fontweight='bold')
ax4.set_title('(d) Graphene Dissipation Improvement Across Ferroelectrics', fontsize=12, fontweight='bold')
ax4.set_yscale('log')
ax4.legend(loc='upper right', frameon=True)
ax4.grid(True, which="both", ls='--', alpha=0.5)

# Improvement factors text
ax4.text(0, 1.0e6, '3.18x', ha='center', va='bottom', fontsize=10, fontweight='bold', color='darkblue')
ax4.text(1, 4.5e5, '2.08x', ha='center', va='bottom', fontsize=10, fontweight='bold', color='darkblue')
ax4.text(2, 9.5e5, '3.08x', ha='center', va='bottom', fontsize=10, fontweight='bold', color='darkblue')

plt.tight_layout()
fig_path = 'COMSOL_Phase_III_Corrective_Validation/figures/Thermal/Thermal_Dissipation_Audit.png'
plt.savefig(fig_path, dpi=300)
print(f"Successfully generated figure: {fig_path}")
