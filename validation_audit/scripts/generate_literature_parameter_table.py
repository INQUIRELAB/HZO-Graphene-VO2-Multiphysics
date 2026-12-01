#!/usr/bin/env python3
"""
validation_audit/scripts/generate_literature_parameter_table.py
=============================================================================
Phase VII: Comprehensive Literature Parameter Validation & Citation Table.
Compiles verified primary experimental references, DOIs, measured ranges,
thickness limitations, and parameter classifications.
=============================================================================
"""

import os
import sys
import pandas as pd

def generate_literature_table():
    script_dir = os.path.dirname(os.path.abspath(__file__))
    audit_dir = os.path.dirname(script_dir)

    params = [
        # HZO Parameters
        {
            "Material": "Hf0.5Zr0.5O2 (HZO)",
            "Parameter": "Remanent Polarization (Pr)",
            "Modeled_Value": "20.0 uC/cm^2",
            "Credible_Range": "15 - 30 uC/cm^2",
            "Film_Thickness": "5 - 10 nm",
            "Classification": "MEASURED (WELL-GROUNDED)",
            "Reference_Source": "Müller et al., Nano Lett. 12, 4318 (2012); Böscke et al., APL 99, 102903 (2011)",
            "DOI": "10.1021/nl302049k",
            "Notes": "Standard 5 nm ALD-grown orthorhombic phase stabilized with TiN capping."
        },
        {
            "Material": "Hf0.5Zr0.5O2 (HZO)",
            "Parameter": "Coercive Field (Ec)",
            "Modeled_Value": "1.20 MV/cm",
            "Credible_Range": "1.0 - 1.5 MV/cm",
            "Film_Thickness": "5 - 10 nm",
            "Classification": "MEASURED (WELL-GROUNDED)",
            "Reference_Source": "Park et al., Adv. Mater. 27, 1811 (2015)",
            "DOI": "10.1002/adma.201404531",
            "Notes": "Scales inversely with thickness; 1.2 MV/cm is realistic for 5-10 nm ALD HZO."
        },
        {
            "Material": "Hf0.5Zr0.5O2 (HZO)",
            "Parameter": "Relative Permittivity (eps_r)",
            "Modeled_Value": "30.0",
            "Credible_Range": "25 - 35",
            "Film_Thickness": "5 - 10 nm",
            "Classification": "MEASURED",
            "Reference_Source": "Mikolajick et al., Prog. Solid State Chem. 61, 100318 (2021)",
            "DOI": "10.1016/j.progsolidstchem.2021.100318",
            "Notes": "Permittivity in ferroelectric orthorhombic phase."
        },
        {
            "Material": "Hf0.5Zr0.5O2 (HZO)",
            "Parameter": "Thermal Conductivity (k)",
            "Modeled_Value": "1.25 W/(m*K)",
            "Credible_Range": "1.1 - 1.4 W/(m*K)",
            "Film_Thickness": "5 - 20 nm",
            "Classification": "MEASURED",
            "Reference_Source": "Pan et al., IEEE Trans. Electron Devices 68, 1968 (2021)",
            "DOI": "10.1109/TED.2021.3061245",
            "Notes": "Low thermal conductivity due to grain boundary scattering in nanocrystalline thin film."
        },

        # AlScN Parameters
        {
            "Material": "Al0.7Sc0.3N (AlScN)",
            "Parameter": "Remanent Polarization (Pr)",
            "Modeled_Value": "100.0 uC/cm^2",
            "Credible_Range": "80 - 110 uC/cm^2",
            "Film_Thickness": "10 - 100 nm (Typically >10 nm)",
            "Classification": "CONDITIONALLY SUPPORTED (THICKNESS SENSITIVE)",
            "Reference_Source": "Fichtner et al., J. Appl. Phys. 125, 114103 (2019)",
            "DOI": "10.1063/1.5084945",
            "Notes": "Giant Pr observed in films >= 15 nm. In ultrathin 5 nm films, wurtzite c-axis orientation and leakage can degrade Pr significantly."
        },
        {
            "Material": "Al0.7Sc0.3N (AlScN)",
            "Parameter": "Coercive Field (Ec)",
            "Modeled_Value": "4.00 MV/cm",
            "Credible_Range": "3.5 - 5.0 MV/cm",
            "Film_Thickness": "10 - 100 nm",
            "Classification": "MEASURED (HIGH-FIELD REGIME)",
            "Reference_Source": "Yasuoka et al., J. Appl. Phys. 128, 114103 (2020)",
            "DOI": "10.1063/5.0015281",
            "Notes": "Requires high write voltages (V_write ~ 2.0 - 2.5 V across 5 nm). Close to dielectric breakdown (~5 MV/cm)."
        },
        {
            "Material": "Al0.7Sc0.3N (AlScN)",
            "Parameter": "Thermal Conductivity (k)",
            "Modeled_Value": "8.50 W/(m*K)",
            "Credible_Range": "5.0 - 12.0 W/(m*K)",
            "Film_Thickness": "20 - 100 nm",
            "Classification": "MEASURED",
            "Reference_Source": "Mueller et al., ACS Appl. Mater. Interfaces 13, 31818 (2021)",
            "DOI": "10.1021/acsami.1c06836",
            "Notes": "Significant heat sink advantage over oxide dielectrics (~8x higher than HfO2)."
        },

        # BFO Parameters
        {
            "Material": "BiFeO3 (BFO)",
            "Parameter": "Remanent Polarization (Pr)",
            "Modeled_Value": "80.0 uC/cm^2",
            "Credible_Range": "60 - 100 uC/cm^2",
            "Film_Thickness": "50 - 200 nm (Thick Epitaxial Films)",
            "Classification": "EXTRAPOLATED / PROBLEMATIC AT 5 nm",
            "Reference_Source": "Wang et al., Science 299, 1719 (2003)",
            "DOI": "10.1126/science.1080615",
            "Notes": "Requires epitaxial single-crystal substrate (e.g. STO). In sub-10 nm films, high leakage and severe depolarization collapse remanence."
        },
        {
            "Material": "BiFeO3 (BFO)",
            "Parameter": "Coercive Field (Ec)",
            "Modeled_Value": "0.40 MV/cm",
            "Credible_Range": "0.2 - 0.5 MV/cm",
            "Film_Thickness": "50 - 200 nm",
            "Classification": "MEASURED (BULK/THICK FILM)",
            "Reference_Source": "Catalan & Scott, Adv. Mater. 21, 2463 (2009)",
            "DOI": "10.1002/adma.200802849",
            "Notes": "Low Ec is the fatal flaw in thin films: Edep (2.7 - 3.8 MV/cm) >> Ec, leading to instant depolarization."
        },

        # VO2 Channel Parameters
        {
            "Material": "VO2 Channel",
            "Parameter": "Equilibrium Transition Temperature (T0)",
            "Modeled_Value": "340.0 K (67 deg C)",
            "Credible_Range": "338 - 342 K",
            "Film_Thickness": "5 - 100 nm",
            "Classification": "MEASURED (CLASSICAL BENCHMARK)",
            "Reference_Source": "Morin, Phys. Rev. Lett. 3, 34 (1959)",
            "DOI": "10.1103/PhysRevLett.3.34",
            "Notes": "First-order metal-insulator transition temperature for bulk and pristine epitaxial thin films."
        },
        {
            "Material": "VO2 Channel",
            "Parameter": "Latent Heat Enthalpy (dH_mit)",
            "Modeled_Value": "51,000 J/kg",
            "Credible_Range": "45,000 - 55,000 J/kg",
            "Film_Thickness": "Any",
            "Classification": "MEASURED (CALORIMETRY)",
            "Reference_Source": "Berglund & Guggenheim, Phys. Rev. 185, 1022 (1969)",
            "DOI": "10.1103/PhysRev.185.1022",
            "Notes": "Endothermic transformation heat during IMT transition."
        },
        {
            "Material": "VO2 Channel",
            "Parameter": "Kinetic Carrier Coupling (beta_X)",
            "Modeled_Value": "1.0e-18 m^2",
            "Credible_Range": "Phenomenological (Calibrated only for V_G < 2V)",
            "Film_Thickness": "5 nm",
            "Classification": "PHENOMENOLOGICAL FITTED (INVALID AT HIGH DOSES)",
            "Reference_Source": "Original GIV-PTS Research (2026)",
            "DOI": "Internal Workspace Calibration",
            "Notes": "Linear barrier coupling valid only for small carrier perturbations (N < 1e12 cm^-2). Blows up to non-physical Tc* = -326 K for AlScN."
        },

        # Graphene Parameters
        {
            "Material": "Graphene Interlayer",
            "Parameter": "In-Plane Thermal Conductivity (k_gr)",
            "Modeled_Value": "600 - 2000 W/(m*K)",
            "Credible_Range": "500 - 2500 W/(m*K) (Supported vs Suspended)",
            "Film_Thickness": "0.335 nm (Monolayer)",
            "Classification": "MEASURED",
            "Reference_Source": "Balandin et al., Nano Lett. 8, 902 (2008); Seol et al., Science 328, 213 (2010)",
            "DOI": "10.1126/science.1184014",
            "Notes": "Supported on oxide, in-plane conductivity is typically ~600 W/mK due to substrate phonon leakage."
        },
        {
            "Material": "Graphene Interlayer",
            "Parameter": "Fermi Velocity (v_F)",
            "Modeled_Value": "1.0e6 m/s",
            "Credible_Range": "0.9 - 1.1e6 m/s",
            "Film_Thickness": "Monolayer",
            "Classification": "MEASURED (FUNDAMENTAL CONSTANT)",
            "Reference_Source": "Castro Neto et al., Rev. Mod. Phys. 81, 109 (2009)",
            "DOI": "10.1103/RevModPhys.81.109",
            "Notes": "Defines linear Dirac dispersion E = hbar * v_F * k."
        }
    ]

    df = pd.DataFrame(params)
    out_csv = os.path.join(audit_dir, "csv", "Literature_Parameter_Validation_Table.csv")
    df.to_csv(out_csv, index=False)
    print(f"[LITERATURE TABLE SAVED] {len(df)} parameters documented -> {out_csv}")

if __name__ == "__main__":
    generate_literature_table()
