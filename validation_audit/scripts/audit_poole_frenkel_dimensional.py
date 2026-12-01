#!/usr/bin/env python3
"""
validation_audit/scripts/audit_poole_frenkel_dimensional.py
=============================================================================
Performs a rigorous dimensional and mathematical audit of the Poole-Frenkel
conductivity equation as implemented in giv_pts_model.py vs authoritative literature.
=============================================================================
"""

import os
import sys
import math

EPS_0 = 8.8541878e-12
Q_ELEM = 1.60217663e-19
K_B_EV = 8.617333262e-5
K_B_JOULES = 1.380649e-23

def audit_poole_frenkel():
    print("=" * 80)
    print("  PHASE VI: POOLE-FRENKEL CONDUCTIVITY DIMENSIONAL AUDIT")
    print("=" * 80)

    # From authoritative_model_config.json
    beta_E = 3.65e-24 # J * m^(1/2) * V^(-1/2)
    E_field = 1.0e7 # V/m (typical high field in VO2)
    T = 300.0 # K

    print(f"Inputs: beta_E = {beta_E:.2e} J*m^(1/2)*V^(-1/2), E = {E_field:.2e} V/m, T = {T} K")

    # 1. Physics definition:
    # Delta_phi = beta_E * sqrt(E)
    # Unit check: J * m^(1/2) * V^(-1/2) * (V/m)^(1/2) = J * m^(1/2) * V^(-1/2) * V^(1/2) * m^(-1/2) = Joules!
    delta_phi_Joules = beta_E * math.sqrt(E_field)
    print(f"  Delta_phi (Joules) = {delta_phi_Joules:.4e} J")
    print(f"  Delta_phi (eV)     = {delta_phi_Joules / Q_ELEM:.4f} eV")

    # 2. Exponent in standard physics:
    # arg = Delta_phi_Joules / (k_B_Joules * T)
    arg_physics = delta_phi_Joules / (K_B_JOULES * T)
    print(f"  Physics exponent: Delta_phi / (k_B * T) = {arg_physics:.4f}")

    # 3. As implemented in giv_pts_model.py line 191:
    # pf_arg = (cfg.beta_E * math.sqrt(E_reg) / E_Q) / (K_B_EV * T)
    # Here: numerator = (beta_E * sqrt(E)) / E_Q  --> converted to eV!
    # denominator = K_B_EV * T  --> in eV!
    arg_code = (beta_E * math.sqrt(E_field) / Q_ELEM) / (K_B_EV * T)
    print(f"  Code exponent: (beta_E * sqrt(E) / E_Q) / (K_B_EV * T) = {arg_code:.4f}")

    # Difference
    rel_diff = abs(arg_code - arg_physics) / arg_physics
    print(f"  Relative difference: {rel_diff:.2e}")

    # 4. As documented in report equation 3.E.2:
    # "exp(min[beta_E * sqrt(E) / (e * k_B_eV * T), clamp])"
    # If read literally as: beta_E * sqrt(E) / (Q_ELEM * K_B_EV * T) where Q_ELEM = 1.6e-19 and K_B_EV = 8.6e-5:
    # That denominator is: (1.602e-19 C) * (8.617e-5 eV/K) * 300 K = 4.14e-21 C*eV!
    # And numerator is 1.15e-20 J!
    # Ratio = 1.15e-20 / 4.14e-21 = 2.78 (dimensionally nonsensical unit: J / (C * eV))!
    print("\nDocumentation vs Implementation Audit:")
    print("  - Code Implementation in giv_pts_model.py: CORRECT.")
    print("    It correctly computes: [Delta_phi in eV] / [k_B*T in eV]. Both numerator and denominator are in eV.")
    print("  - Report Documentation in FULL_3D_COMSOL_FERROELECTRIC_RESEARCH_REPORT.md:")
    print("    The notation 'e * k_B_eV * T' in the denominator is an ambiguous typographic notation.")
    print("    It was intended to mean: (e * k_B_eV) which is k_B in Joules, but writing 'e' and 'k_B_eV' separately creates an apparent double-charge ambiguity.")
    print("    VERDICT: The code math is dimensionally sound; the documentation string contains an ambiguous notation that must be corrected to k_B_SI * T or Delta_phi_eV / (k_B_eV * T).")

if __name__ == "__main__":
    audit_poole_frenkel()
