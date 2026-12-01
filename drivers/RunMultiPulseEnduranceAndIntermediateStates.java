import com.comsol.model.*;
import com.comsol.model.util.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * RunMultiPulseEnduranceAndIntermediateStates
 * 
 * Directly resolves Reviewer Critiques 1.2 and 1.3:
 * 1. Multi-Pulse Endurance & Cumulative Disturbance:
 *    Applies a train of 3 consecutive 1 GHz switching spikes (0.8 ns pulse width, 0.4 ns quench)
 *    to evaluate whether polarization degradation accumulates or stabilizes into a closed minor loop.
 * 2. Intermediate Synaptic State Coexistence:
 *    Evaluates representative intermediate analog levels (P2 = +10.07 uC/cm2, P6 = -6.04 uC/cm2)
 *    alongside endpoints (P1 = +14.09 uC/cm2, P8 = -14.09 uC/cm2) through switching spikes.
 * 
 * Both feedback pathways active: Drain voltage feedback + dynamic T-dependent Landau-Devonshire.
 */
public class RunMultiPulseEnduranceAndIntermediateStates {

    public static void main(String[] args) {
        long tStart = System.currentTimeMillis();
        System.out.println("==========================================================================");
        System.out.println("COMSOL 6.3: MULTI-PULSE SPIKE TRAIN ENDURANCE & INTERMEDIATE STATE AUDIT");
        System.out.println("TESTING 3 CONSECUTIVE SPIKES (1 GHz) ACROSS ENDPOINTS & INTERMEDIATE STATES");
        System.out.println("==========================================================================");

        try {
            Model model = ModelUtil.load("ModelMultiPulse", "COMSOL_Phase_IV_Physical_Validation/01_geometry/Geometry_Audited.mph");
            ModelNode comp1 = model.component("comp1");

            // Reset
            for (String tag : model.physics().tags()) model.physics().remove(tag);
            for (String tag : model.study().tags()) model.study().remove(tag);
            for (String tag : model.sol().tags()) model.sol().remove(tag);
            for (String tag : comp1.material().tags()) comp1.material().remove(tag);
            for (String tag : model.variable().tags()) model.variable().remove(tag);
            for (String tag : comp1.variable().tags()) comp1.variable().remove(tag);

            // Calibrated Parameters
            model.param().set("T_amb", "293.15[K]");
            model.param().set("eps_sub", "3.9");
            model.param().set("eps_vo2", "36.0");
            model.param().set("eps_fe", "28.0");
            model.param().set("k_sub", "1.4[W/(m*K)]");
            model.param().set("rho_sub", "2200[kg/m^3]");
            model.param().set("Cp_sub", "700[J/(kg*K)]");

            model.param().set("k_vo2", "6.0[W/(m*K)]");
            model.param().set("rho_vo2", "4340[kg/m^3]");
            model.param().set("Cp_vo2", "690[J/(kg*K)]");
            model.param().set("sigma_vo2_ins", "1000.0[S/m]");
            model.param().set("sigma_vo2_met", "1.0e5[S/m]");
            model.param().set("T_mit", "341.15[K]");
            model.param().set("dT_mit", "3.0[K]");
            model.param().set("mu_e", "0.2e-4[m^2/(V*s)]");
            model.param().set("t_vo2", "5.0e-9[m]");

            model.param().set("k_fe", "2.5[W/(m*K)]");
            model.param().set("rho_fe", "8400[kg/m^3]");
            model.param().set("Cp_fe", "280[J/(kg*K)]");

            model.param().set("k_metal", "20.0[W/(m*K)]");
            model.param().set("rho_metal", "5220[kg/m^3]");
            model.param().set("Cp_metal", "540[J/(kg*K)]");

            model.param().set("alpha_gr", "0.117714[C/(V^2*m^2)]");
            model.param().set("V_ref", "0.0[V]");
            model.param().set("delta_V", "1.0e-4[V]");

            // Temperature-Dependent Landau-Devonshire Parameters
            model.param().set("T_C", "673.15[K]");
            model.param().set("alpha_0", "1.3674084e6[V*m/(C*K)]");
            model.param().set("P_scale", "1.0[C/m^2]");
            model.param().set("beta_fe", "+1.299038e10[V*m^5/C^3]");
            model.param().set("gamma_LK", "0.312[V*m*s/C]");
            model.param().set("E_pin", "1.5e8[V/m]");
            model.param().set("dE_pin", "0.1e8[V/m]");
            model.param().set("u_init", "0.1409224");

            // Operating Conditions
            model.param().set("R_load", "50[kohm]");
            model.param().set("V_read", "0.50[V]");
            model.param().set("V_peak", "2.40[V]");

            // 3-Spike Multi-Pulse Waveform Definition:
            // Pre-read:  0 to 0.4 ns
            // Spike 1:   0.6 to 1.4 ns (plateau 0.7 to 1.3 ns)
            // Spike 2:   1.8 to 2.6 ns (plateau 1.9 to 2.5 ns)
            // Spike 3:   3.0 to 3.8 ns (plateau 3.1 to 3.7 ns)
            // Post-read: 4.4 to 5.0 ns (plateau 4.55 to 4.95 ns)
            comp1.variable().create("var1");
            comp1.variable("var1").set("p_read_pre", "flc2hs(t, 0.05e-9) - flc2hs(t - 0.4e-9, 0.05e-9)");
            comp1.variable("var1").set("p_spike_1",  "flc2hs(t - 0.6e-9, 0.05e-9) - flc2hs(t - 1.4e-9, 0.05e-9)");
            comp1.variable("var1").set("p_spike_2",  "flc2hs(t - 1.8e-9, 0.05e-9) - flc2hs(t - 2.6e-9, 0.05e-9)");
            comp1.variable("var1").set("p_spike_3",  "flc2hs(t - 3.0e-9, 0.05e-9) - flc2hs(t - 3.8e-9, 0.05e-9)");
            comp1.variable("var1").set("p_read_post", "flc2hs(t - 4.4e-9, 0.05e-9) - flc2hs(t - 5.0e-9, 0.05e-9)");

            comp1.variable("var1").set("V_src_t", 
                "V_read * p_read_pre + V_peak * (p_spike_1 + p_spike_2 + p_spike_3) + V_read * p_read_post");

            comp1.variable("var1").set("P_z_dyn", "P_scale * u");
            comp1.variable("var1").set("sigma_gr", "-alpha_gr * (V - V_ref) * sqrt((V - V_ref)^2 + delta_V^2)");
            comp1.variable("var1").set("delta_sigma_carrier", "mu_e * es.Dz / t_vo2");
            comp1.variable("var1").set("sigma_vo2_active", 
                "max(10.0[S/m], sigma_vo2_ins + delta_sigma_carrier) + (sigma_vo2_met - sigma_vo2_ins) * flc2hs(T - T_mit, dT_mit)");

            // Dynamic Temperature-Dependent Landau-Devonshire Coupling
            comp1.variable("var1").set("alpha_fe_T", "alpha_0 * (T - T_C)");
            comp1.variable("var1").set("E_eff", "es.Ez - (alpha_fe_T * (P_scale*u) + beta_fe * ((P_scale*u)^3))");
            comp1.variable("var1").set("E_pin_T", "E_pin * max(0.1, (T_C - T) / (T_C - T_amb))^1.5");
            comp1.variable("var1").set("pin_factor", "flc2hs(abs(E_eff) - E_pin_T, dE_pin)");

            // Materials
            comp1.material().create("mat_sub", "Common");
            comp1.material("mat_sub").selection().set(new int[]{1});
            comp1.material("mat_sub").propertyGroup("def").set("relpermittivity", "eps_sub");
            comp1.material("mat_sub").propertyGroup("def").set("thermalconductivity", "k_sub");
            comp1.material("mat_sub").propertyGroup("def").set("density", "rho_sub");
            comp1.material("mat_sub").propertyGroup("def").set("heatcapacity", "Cp_sub");

            comp1.material().create("mat_vo2", "Common");
            comp1.material("mat_vo2").selection().set(new int[]{3});
            comp1.material("mat_vo2").propertyGroup("def").set("relpermittivity", "eps_vo2");
            comp1.material("mat_vo2").propertyGroup("def").set("electricconductivity", "comp1.sigma_vo2_active");
            comp1.material("mat_vo2").propertyGroup("def").set("thermalconductivity", "k_vo2");
            comp1.material("mat_vo2").propertyGroup("def").set("density", "rho_vo2");
            comp1.material("mat_vo2").propertyGroup("def").set("heatcapacity", "Cp_vo2");

            comp1.material().create("mat_fe", "Common");
            comp1.material("mat_fe").selection().set(new int[]{4});
            comp1.material("mat_fe").propertyGroup("def").set("relpermittivity", "eps_fe");
            comp1.material("mat_fe").propertyGroup("def").set("thermalconductivity", "k_fe");
            comp1.material("mat_fe").propertyGroup("def").set("density", "rho_fe");
            comp1.material("mat_fe").propertyGroup("def").set("heatcapacity", "Cp_fe");

            comp1.material().create("mat_metal", "Common");
            comp1.material("mat_metal").selection().set(new int[]{2, 5, 6});
            comp1.material("mat_metal").propertyGroup("def").set("thermalconductivity", "k_metal");
            comp1.material("mat_metal").propertyGroup("def").set("density", "rho_metal");
            comp1.material("mat_metal").propertyGroup("def").set("heatcapacity", "Cp_metal");

            // Physics 1: dode
            model.physics().create("dode", "DomainODE", "geom1");
            model.physics("dode").selection().set(new int[]{4});
            model.physics("dode").field("dimensionless").field("u");
            model.physics("dode").field("dimensionless").component(new String[]{"u"});
            model.physics("dode").feature("dode1").set("da", "gamma_LK * P_scale");
            model.physics("dode").feature("dode1").set("f", "comp1.E_eff * comp1.pin_factor");
            model.physics("dode").feature("init1").set("u", "u_init");

            // Physics 2: es
            model.physics().create("es", "Electrostatics", "geom1");
            model.physics("es").selection().set(new int[]{1, 3, 4});

            model.physics("es").create("cc_sub", "ChargeConservation", 3);
            model.physics("es").feature("cc_sub").selection().set(new int[]{1});
            model.physics("es").feature("cc_sub").set("epsilonr_mat", "userdef");
            model.physics("es").feature("cc_sub").set("epsilonr", "eps_sub");

            model.physics("es").create("cc_vo2", "ChargeConservation", 3);
            model.physics("es").feature("cc_vo2").selection().set(new int[]{3});
            model.physics("es").feature("cc_vo2").set("epsilonr_mat", "userdef");
            model.physics("es").feature("cc_vo2").set("epsilonr", "eps_vo2");

            model.physics("es").create("cc_fe", "ChargeConservation", 3);
            model.physics("es").feature("cc_fe").selection().set(new int[]{4});
            model.physics("es").feature("cc_fe").set("ConstitutiveRelationDE", "RemanentDisplacement");
            model.physics("es").feature("cc_fe").set("epsilonr_mat", "userdef");
            model.physics("es").feature("cc_fe").set("epsilonr", "eps_fe");
            model.physics("es").feature("cc_fe").set("Dr", new String[]{"0", "0", "comp1.P_z_dyn"});

            model.physics("es").create("pot_gate", "ElectricPotential", 2);
            model.physics("es").feature("pot_gate").selection().set(new int[]{19});
            model.physics("es").feature("pot_gate").set("V0", "0[V]");

            model.physics("es").create("gnd_sub", "Ground", 2);
            model.physics("es").feature("gnd_sub").selection().set(new int[]{3});

            model.physics("es").create("gnd_src_es", "Ground", 2);
            model.physics("es").feature("gnd_src_es").selection().set(new int[]{11});

            model.physics("es").create("pot_drn_es", "ElectricPotential", 2);
            model.physics("es").feature("pot_drn_es").selection().set(new int[]{24});
            model.physics("es").feature("pot_drn_es").set("V0", "cir.v_1");

            model.physics("es").create("surf_gr", "SurfaceChargeDensity", 2);
            model.physics("es").feature("surf_gr").selection().set(new int[]{16});
            model.physics("es").feature("surf_gr").set("rhoqs", "comp1.sigma_gr");

            // Physics 3: ec
            model.physics().create("ec", "ConductiveMedia", "geom1");
            model.physics("ec").selection().set(new int[]{3});

            model.physics("ec").create("term_drn", "Terminal", 2);
            model.physics("ec").feature("term_drn").selection().set(new int[]{24});
            model.physics("ec").feature("term_drn").set("TerminalType", "Circuit");
            model.physics("ec").feature("term_drn").set("TerminalName", "1");

            model.physics("ec").create("gnd_src", "Ground", 2);
            model.physics("ec").feature("gnd_src").selection().set(new int[]{11});

            // Physics 4: cir
            model.physics().create("cir", "Circuit", "geom1");
            model.physics("cir").feature("gnd1").set("Connections", new String[]{"0"});

            model.physics("cir").create("V1", "VoltageSource");
            model.physics("cir").feature("V1").set("sourceType", "DC");
            model.physics("cir").feature("V1").set("value", "comp1.V_src_t");
            model.physics("cir").feature("V1").set("Connections", new String[]{"3", "0"});

            model.physics("cir").create("Rload", "Resistor");
            model.physics("cir").feature("Rload").set("R", "R_load");
            model.physics("cir").feature("Rload").set("Connections", new String[]{"3", "1"});

            model.physics("cir").create("termI_drn", "ModelTerminalIV");
            model.physics("cir").feature("termI_drn").set("V_src", "root.comp1.ec.V0_1");
            model.physics("cir").feature("termI_drn").set("Connections", new String[]{"1"});

            // Physics 5: ht
            model.physics().create("ht", "HeatTransfer", "geom1");
            model.physics("ht").selection().set(new int[]{1, 2, 3, 4, 5, 6});

            model.physics("ht").create("hs_joule", "HeatSource", 3);
            model.physics("ht").feature("hs_joule").selection().set(new int[]{3});
            model.physics("ht").feature("hs_joule").set("Q0", "ec.Qh");

            model.physics("ht").create("temp_sink", "TemperatureBoundary", 2);
            model.physics("ht").feature("temp_sink").selection().set(new int[]{3});
            model.physics("ht").feature("temp_sink").set("T0", "T_amb");

            // Mesh
            model.mesh("mesh1").autoMeshSize(4);
            model.mesh("mesh1").run();

            // Prepare CSV Output
            String outCsv = "manuscript_data/06_reviewer_weaknesses_resolved/MultiPulse_Endurance_And_Intermediate_States.csv";
            PrintWriter pw = new PrintWriter(new FileWriter(outCsv));
            pw.println("State_Label,State_Class,P_z_init_uC_cm2,Pre_Read_G_uS,P_z_post_Pulse1_uC_cm2,Delta_Pz_Pulse1,P_z_post_Pulse2_uC_cm2,Delta_Pz_Pulse2,P_z_post_Pulse3_uC_cm2,Delta_Pz_Pulse3,Final_P_z_uC_cm2,Post_Read_G_uS,Delta_G_uS,Pulse3_to_Pulse2_Drift_pct,Verdict");

            // Evaluated States:
            // S0: P1 (Endpoint +14.09 uC/cm2)
            // S1: P2 (Intermediate Accumulation +10.07 uC/cm2)
            // S2: P6 (Intermediate Depletion -6.04 uC/cm2)
            // S3: P8 (Endpoint -14.09 uC/cm2)
            double[] uInits = new double[]{+0.1409224, +0.1006589, -0.0603953, -0.1409224};
            String[] stateLabels = new String[]{"P1_Endpoint_Accum", "P2_Intermediate_Accum", "P6_Intermediate_Deplet", "P8_Endpoint_Deplet"};
            String[] stateClasses = new String[]{"Saturated_Endpoint", "Intermediate_Analog", "Intermediate_Analog", "Saturated_Endpoint"};

            for (int s = 0; s < uInits.length; s++) {
                String sLabel = stateLabels[s];
                String sClass = stateClasses[s];
                double u0 = uInits[s];
                double pInit = u0 * 100.0;

                System.out.printf(Locale.US, "%n======================================================================%n");
                System.out.printf(Locale.US, "EXECUTING MULTI-PULSE 3-SPIKE TRAIN: %s (%s, P0 = %+.4f uC/cm2)%n", sLabel, sClass, pInit);
                System.out.printf(Locale.US, "======================================================================%n");

                model.param().set("u_init", String.format(Locale.US, "%.7e", u0));

                String stdTag = "std_mp_" + s;
                String solTag = "sol_mp_" + s;
                Study std = model.study().create(stdTag);
                std.create("time", "Transient");
                std.feature("time").set("tlist", "range(0, 0.05e-9, 5.0e-9)"); // 101 steps
                std.feature("time").set("rtol", "1.0e-3");
                std.feature("time").set("activate", new String[]{"dode", "on", "es", "on", "ec", "on", "cir", "on", "ht", "on"});

                SolverSequence sol = model.sol().create(solTag);
                sol.study(stdTag);
                sol.createAutoSequence(stdTag);

                sol.feature("t1").feature("se1").feature("ss1").set("segvar", new String[]{"comp1_currents", "comp1_V2", "comp1_ec_term_drn_V0_ode", "comp1_V"});
                sol.feature("t1").feature("se1").feature().remove("ss3");
                sol.feature("t1").feature("se1").feature("ss1").set("linsolver", "dDef");
                sol.feature("t1").feature("dDef").set("linsolver", "mumps");

                long tRunStart = System.currentTimeMillis();
                sol.runAll();
                System.out.printf(Locale.US, "  Solved in %.2f s%n", (System.currentTimeMillis() - tRunStart) * 1e-3);

                String dsetTag = "dset_mp_" + s;
                model.result().dataset().create(dsetTag, "Solution");
                model.result().dataset(dsetTag).set("solution", solTag);

                NumericalFeature evV1 = model.result().numerical().create("evV1_mp_" + s, "EvalGlobal");
                evV1.set("data", dsetTag);
                evV1.set("expr", new String[]{"cir.v_1"});
                double[][][] v1Arr = evV1.computeResult();

                NumericalFeature evI = model.result().numerical().create("evI_mp_" + s, "EvalGlobal");
                evI.set("data", dsetTag);
                evI.set("expr", new String[]{"abs(ec.I0_1)"});
                double[][][] iArr = evI.computeResult();

                NumericalFeature avPz = model.result().numerical().create("avPz_mp_" + s, "AvVolume");
                avPz.set("data", dsetTag);
                avPz.selection().set(new int[]{4});
                avPz.set("expr", "comp1.P_z_dyn");
                double[][][] pzArr = avPz.computeResult();

                int nSteps = v1Arr[0].length;
                double gPre = 0, gPost = 0;
                double pPre = 0, pPulse1 = 0, pPulse2 = 0, pPulse3 = 0, pFinal = 0;

                for (int i = 0; i < nSteps; i++) {
                    double t_ns = i * 0.05;
                    double v1 = v1Arr[0][i][0];
                    double i_uA = Math.abs(iArr[0][i][0]) * 1e6;
                    double pz_uC = pzArr[0][i][0] * 100.0;
                    double r_ch = (i_uA > 1e-4) ? (v1 / (i_uA * 1e-6)) * 1e-3 : 200.0;

                    // Pre-read plateau (t = 0.20 ns)
                    if (Math.abs(t_ns - 0.20) < 1e-4) {
                        gPre = (r_ch > 0) ? (1.0 / (r_ch * 1e3)) * 1e6 : 0;
                        pPre = pz_uC;
                    }
                    // Quench after Pulse 1 (t = 1.70 ns)
                    if (Math.abs(t_ns - 1.70) < 1e-4) {
                        pPulse1 = pz_uC;
                    }
                    // Quench after Pulse 2 (t = 2.90 ns)
                    if (Math.abs(t_ns - 2.90) < 1e-4) {
                        pPulse2 = pz_uC;
                    }
                    // Quench after Pulse 3 (t = 4.10 ns)
                    if (Math.abs(t_ns - 4.10) < 1e-4) {
                        pPulse3 = pz_uC;
                    }
                    // Post-read plateau (t = 4.80 ns)
                    if (Math.abs(t_ns - 4.80) < 1e-4) {
                        gPost = (r_ch > 0) ? (1.0 / (r_ch * 1e3)) * 1e6 : 0;
                        pFinal = pz_uC;
                    }
                }

                double dPz1 = pPulse1 - pPre;
                double dPz2 = pPulse2 - pPulse1;
                double dPz3 = pPulse3 - pPulse2;
                double dG = gPost - gPre;
                double minorLoopDriftPct = (Math.abs(pPulse2) > 1e-4) ? Math.abs((pPulse3 - pPulse2) / pPulse2) * 100.0 : 0.0;
                String verdict = (minorLoopDriftPct < 0.50) ? "STABILIZED_MINOR_LOOP" : "RUNAWAY_DRIFT";

                pw.printf(Locale.US, "%s,%s,%+.4f,%.4f,%+.4f,%+.6f,%+.4f,%+.6f,%+.4f,%+.6f,%+.4f,%.4f,%+.6f,%.4f%%,%s%n",
                    sLabel, sClass, pInit, gPre, pPulse1, dPz1, pPulse2, dPz2, pPulse3, dPz3, pFinal, gPost, dG, minorLoopDriftPct, verdict);
                pw.flush();

                System.out.printf(Locale.US, "  [INIT]      P_z = %+.4f uC/cm2 | Pre G  = %.4f uS%n", pInit, gPre);
                System.out.printf(Locale.US, "  [PULSE 1]   P_z = %+.4f uC/cm2 | Delta1 = %+.6f uC/cm2%n", pPulse1, dPz1);
                System.out.printf(Locale.US, "  [PULSE 2]   P_z = %+.4f uC/cm2 | Delta2 = %+.6f uC/cm2%n", pPulse2, dPz2);
                System.out.printf(Locale.US, "  [PULSE 3]   P_z = %+.4f uC/cm2 | Delta3 = %+.6f uC/cm2 (Drift: %.4f%%)%n", pPulse3, dPz3, minorLoopDriftPct);
                System.out.printf(Locale.US, "  [POST-READ] P_z = %+.4f uC/cm2 | Post G = %.4f uS | Delta G = %+.6f uS [%s]%n", pFinal, gPost, dG, verdict);
            }

            pw.close();

            System.out.printf(Locale.US, "%nMULTI-PULSE & INTERMEDIATE AUDIT COMPLETED in %.2f s%n", (System.currentTimeMillis() - tStart) * 1e-3);
            System.out.println("==========================================================================");

        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}
