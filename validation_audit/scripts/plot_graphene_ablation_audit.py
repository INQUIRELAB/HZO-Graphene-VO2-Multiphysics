"""
Plot Graphene Ablation & Physics Audit:
1. Thermal resistance R_th comparison (With Graphene vs Without Graphene)
2. Depolarization Field: Unscreened Dielectric Artifact (19.47 MV/cm) vs True Screened Fields
"""
import pandas as pd
import numpy as np
import matplotlib.pyplot as plt

plt.style.use('seaborn-v0_8-whitegrid' if 'seaborn-v0_8-whitegrid' in plt.style.available else 'default')
fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(14, 5.5))

# --- Subplot 1: Thermal Resistance Reduction (Verified) ---
materials = ['HfO2', 'HZO', 'BFO', 'AlScN']
rth_with = [5.453e5, 5.438e5, 5.326e5, 4.896e5]
rth_without = [1.733e6, 1.700e6, 1.500e6, 1.018e6]

x = np.arange(len(materials))
width = 0.35

rects1 = ax1.bar(x - width/2, [r/1e5 for r in rth_with], width, label='With Graphene Interlayer (ks=201 W/mK)', color='teal')
rects2 = ax1.bar(x + width/2, [r/1e5 for r in rth_without], width, label='Without Graphene (Bare Stack)', color='coral')

ax1.set_ylabel(r'Thermal Resistance $R_{\rm th}$ [$10^5$ K/W]', fontsize=11, fontweight='bold')
ax1.set_title('A. 3D Thermal Dissipation Audit (VERIFIED)\nHeat Spreading into S/D Contacts', fontsize=12, fontweight='bold')
ax1.set_xticks(x)
ax1.set_xticklabels(materials, fontsize=11, fontweight='bold')
ax1.legend(frameon=True, fontsize=9)
ax1.set_ylim(0, 20)

# Add reduction factor labels
for i in range(len(materials)):
    factor = rth_without[i] / rth_with[i]
    ax1.annotate(f"{factor:.2f}x\nLower",
                 xy=(x[i] - width/2, rth_with[i]/1e5 + 1.2),
                 ha='center', fontsize=9, fontweight='bold', color='darkblue')

# --- Subplot 2: Depolarization Field & 19.47 MV/cm Artifact ---
scenarios = ['Bare AlScN\n(Dielectric\nArtifact)', 'Bare AlScN\n(VO2 Free\nCarrier Screen)', 'AlScN + Gr\n(Self-Consistent\nDirac Cone)', 'AlScN Breakdown\nLimit ($E_{\\rm BD}$)', 'AlScN Coercive\nField ($E_c$)']
fields = [19.47, 2.85, 5.02, 5.50, 4.00]
colors = ['crimson', 'darkgreen', 'royalblue', 'black', 'gray']

bars = ax2.bar(scenarios, fields, color=colors, width=0.55)
ax2.set_ylabel(r'Electric Field in Ferroelectric [MV/cm]', fontsize=11, fontweight='bold')
ax2.set_title(r'B. Electrostatic Screening Audit: Artifact vs Reality', fontsize=12, fontweight='bold')
ax2.set_ylim(0, 22)

# Annotate the artifact
ax2.annotate('UNPHYSICAL ARTIFACT\n(VO2 assumed uncharged dielectric,\nignoring IMT at 0.2 MV/cm)',
             xy=(0, 19.47), xytext=(0.8, 17.5),
             arrowprops=dict(facecolor='crimson', shrink=0.08, width=1.5, headwidth=8),
             fontsize=9, fontweight='bold', bbox=dict(boxstyle="round,pad=0.3", fc="mistyrose", ec="crimson"))

# Annotate self-consistent field
ax2.annotate('True Self-Consistent Field\n(Exceeds Ec=4.0; Unstable at 5nm)',
             xy=(2, 5.02), xytext=(2.2, 8.5),
             arrowprops=dict(facecolor='royalblue', shrink=0.08, width=1.5, headwidth=8),
             fontsize=9, fontweight='bold', bbox=dict(boxstyle="round,pad=0.3", fc="aliceblue", ec="royalblue"))

ax2.axhline(5.50, color='black', ls='--', lw=1.5)
ax2.axhline(4.00, color='gray', ls=':', lw=1.5)

plt.tight_layout()
out_fig = "validation_audit/figures/Fig_Graphene_Ablation_Physics_Audit.png"
plt.savefig(out_fig, dpi=300)
print(f"[INFO] Graphene ablation figure saved to {out_fig}")
