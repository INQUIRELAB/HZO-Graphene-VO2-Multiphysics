import com.comsol.model.*;
import com.comsol.model.util.*;
import java.io.*;
import java.util.*;

/**
 * RunP004CorrectedL0L7Pair
 *
 * Step 3 (P-004 Paired L0/L7 Pulsed & Control Re-Run with -mu_e * es.Dz / t_vo2):
 *   Uses corrected n-type electron modulation:
 *     delta_sigma_carrier = -mu_e * es.Dz / t_vo2
 *   Solves authentic 3D write-hold (0..4.0 ns) + 5.0 ns coupled dode+es+ec+cir+ht
 *   for both endpoints ordered by n-type conductance:
 *     - L0 (LCS_Electron_Depletion, V_write = -1.80 V, Pz > 0, V_int < 0)
 *     - L7 (HCS_Electron_Accumulation, V_write = +1.80 V, Pz < 0, V_int > 0)
 *   across both Pulsed_Spike (V_peak = 2.40 V) and Matched_Control (0.00 V),
 *   plus coupled stationary withsol readbacks at Pre (0.200 ns) and Post (4.800 ns).
 *   Saves P004_L0L7_Model.mph for downstream P-045 frozen-field readback sensitivity.
 */
public class RunP004CorrectedL0L7Pair {

    public static void main(String[] args) {
        long tStart = System.currentTimeMillis();
        System.out.println("==========================================================================");
        System.out.println("COMSOL 6.3: P-004 CORRECTED (-mu_e*es.Dz/t_vo2) L0/L7 PAIRED 5.0ns RUN");
        System.out.println("==========================================================================");

        String outDir = "manuscript_data/06_reviewer_weaknesses_resolved";
        new File(outDir).mkdirs();

        try {
            ModelUtil.initStandalone(false);
            Model model = ModelUtil.load(
                "ModelP004Pair",
                "COMSOL_Phase_IV_Physical_Validation/01_geometry/Geometry_Audited.mph"
            );
            ModelNode comp1 = model.component("comp1");

            for (String tag : model.physics().tags()) model.physics().remove(tag);
            for (String tag : model.study().tags()) model.study().remove(tag);
            for (String tag : model.sol().tags()) model.sol().remove(tag);
            for (String tag : comp1.material().tags()) comp1.material().remove(tag);
            for (String tag : model.variable().tags()) model.variable().remove(tag);
            for (String tag : comp1.variable().tags()) comp1.variable().remove(tag);

            // Baseline Physical Parameters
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

            model.param().set("T_C", "673.15[K]");
            model.param().set("alpha_0", "1.3674084e6[V*m/(C*K)]");
            model.param().set("P_scale", "1.0[C/m^2]");
            model.param().set("beta_fe", "+1.299038e10[V*m^5/C^3]");
            model.param().set("gamma_LK", "0.312[V*m*s/C]");
            model.param().set("E_pin", "1.5e8[V/m]");
            model.param().set("dE_pin", "0.1e8[V/m]");

            model.param().set("V_write", "-1.80[V]");
            model.param().set("R_load", "50[kohm]");
            model.param().set("V_read", "0.50[V]");
            model.param().set("V_peak", "2.40[V]");
            model.param().set("is_pulse_run", "1");
            model.param().set("probe_t", "0.20e-9");

            comp1.variable().create("var1");
            comp1.variable("var1").set("T_eff", "T_amb");
            comp1.variable("var1").set("p_gate_pulse", "flc2hs(t - 0.2e-9, 0.1e-9) - flc2hs(t - 1.2e-9, 0.1e-9)");
            comp1.variable("var1").set("V_gate", "V_write * p_gate_pulse");

            comp1.variable("var1").set("p_read_pre", "flc2hs(t, 0.05e-9) - flc2hs(t - 0.4e-9, 0.05e-9)");
            comp1.variable("var1").set("p_spike", "flc2hs(t - 0.6e-9, 0.1e-9) - flc2hs(t - 2.8e-9, 0.1e-9)");
            comp1.variable("var1").set("p_read_post", "flc2hs(t - 4.4e-9, 0.05e-9) - flc2hs(t - 5.0e-9, 0.05e-9)");
            comp1.variable("var1").set("V_src_t", "V_read * p_read_pre + is_pulse_run * V_peak * p_spike + V_read * p_read_post");

            comp1.variable("var1").set("P_z_dyn", "P_scale * u");
            comp1.variable("var1").set("sigma_gr", "-alpha_gr * (V - V_ref) * sqrt((V - V_ref)^2 + delta_V^2)");
            // P-004 CORRECTED SIGN: Bnd 16 outward normal from VO2 is +z -> inward displacement is -es.Dz
            comp1.variable("var1").set("delta_sigma_carrier", "-mu_e * es.Dz / t_vo2");
            comp1.variable("var1").set("sigma_vo2_active",
                "max(10.0[S/m], sigma_vo2_ins + delta_sigma_carrier) + (sigma_vo2_met - sigma_vo2_ins) * flc2hs(T_eff - T_mit, dT_mit)");

            comp1.variable("var1").set("alpha_fe_T", "alpha_0 * (T_eff - T_C)");
            comp1.variable("var1").set("E_eff", "es.Ez - (alpha_fe_T * (P_scale*u) + beta_fe * ((P_scale*u)^3))");
            comp1.variable("var1").set("E_pin_T", "E_pin * max(0.1, (T_C - T_eff) / (T_C - T_amb))^1.5");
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

            // Physics
            model.physics().create("dode", "DomainODE", "geom1");
            model.physics("dode").selection().set(new int[]{4});
            model.physics("dode").field("dimensionless").field("u");
            model.physics("dode").field("dimensionless").component(new String[]{"u"});
            model.physics("dode").feature("dode1").set("da", "gamma_LK * P_scale");
            model.physics("dode").feature("dode1").set("f", "comp1.E_eff * comp1.pin_factor");
            model.physics("dode").feature("init1").set("u", "0");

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
            model.physics("es").feature("pot_gate").set("V0", "comp1.V_gate");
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

            model.physics().create("ec", "ConductiveMedia", "geom1");
            model.physics("ec").selection().set(new int[]{3});
            model.physics("ec").create("term_drn", "Terminal", 2);
            model.physics("ec").feature("term_drn").selection().set(new int[]{24});
            model.physics("ec").feature("term_drn").set("TerminalType", "Circuit");
            model.physics("ec").feature("term_drn").set("TerminalName", "1");
            model.physics("ec").create("gnd_src", "Ground", 2);
            model.physics("ec").feature("gnd_src").selection().set(new int[]{11});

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

            model.physics().create("ht", "HeatTransfer", "geom1");
            model.physics("ht").selection().set(new int[]{1, 2, 3, 4, 5, 6});
            model.physics("ht").create("hs_joule", "HeatSource", 3);
            model.physics("ht").feature("hs_joule").selection().set(new int[]{3});
            model.physics("ht").feature("hs_joule").set("Q0", "ec.Qh");
            model.physics("ht").create("temp_sink", "TemperatureBoundary", 2);
            model.physics("ht").feature("temp_sink").selection().set(new int[]{3});
            model.physics("ht").feature("temp_sink").set("T0", "T_amb");

            model.mesh("mesh1").autoMeshSize(4);
            model.mesh("mesh1").run();
            int nTet = model.mesh("mesh1").getNumElem("tet");
            System.out.println("Mesh built: Size 4 (" + nTet + " tets)");

            // Ordered by physical n-type conductance: L0 (LCS Depletion, -1.80 V) & L7 (HCS Accumulation, +1.80 V)
            int[] condRanks = new int[]{0, 7};
            int[] legacyIdx = new int[]{7, 0};
            double[] vWrites = new double[]{-1.80, +1.80};
            String[] labels = new String[]{"P004_L0_LCS_Depletion", "P004_L7_HCS_Accumulation"};

            // PHASE 1: Write-Hold
            System.out.println("\nPHASE 1: 3D WRITE-HOLD ENDPOINTS (0..4.0 ns)");
            model.physics("es").feature("pot_drn_es").active(false);
            model.physics("es").feature("pot_gate").set("V0", "comp1.V_gate");
            model.physics("dode").feature("init1").set("u", "0");

            double[] wh40 = new double[2];
            double[] whDrn = new double[2];
            double volHzoDrn = 0;
            boolean hzoVolDone = false;

            for (int idx = 0; idx < 2; idx++) {
                int rank = condRanks[idx];
                model.param().set("V_write", String.format(Locale.US, "%.2f[V]", vWrites[idx]));
                String stdTag = "std_wh_L" + rank;
                String solTag = "sol_wh_L" + rank;
                String dsetTag = "dset_wh_L" + rank;

                Study std = model.study().create(stdTag);
                std.create("time", "Transient");
                std.feature("time").set("tlist", "range(0, 0.1e-9, 4.0e-9)");
                std.feature("time").set("rtol", "1.0e-3");
                std.feature("time").set("activate", new String[]{"dode", "on", "es", "on", "ec", "off", "cir", "off", "ht", "off"});

                SolverSequence sol = model.sol().create(solTag);
                sol.study(stdTag);
                sol.createAutoSequence(stdTag);
                sol.feature("t1").feature().remove("se1");
                sol.feature("t1").create("fc1", "FullyCoupled");
                sol.feature("t1").feature("fc1").set("linsolver", "dDef");
                sol.feature("t1").feature("dDef").set("linsolver", "mumps");

                long t0 = System.currentTimeMillis();
                sol.runAll();
                double sec = (System.currentTimeMillis() - t0) * 1e-3;

                model.result().dataset().create(dsetTag, "Solution");
                model.result().dataset(dsetTag).set("solution", solTag);

                NumericalFeature avPz = model.result().numerical().create("wh_av_" + rank, "AvVolume");
                avPz.selection().set(new int[]{4}); avPz.set("data", dsetTag); avPz.set("expr", "comp1.P_z_dyn");
                wh40[idx] = avPz.computeResult()[0][40][0] * 100.0;

                if (!hzoVolDone) {
                    NumericalFeature vD = model.result().numerical().create("hzo_vd", "IntVolume");
                    vD.selection().set(new int[]{4}); vD.set("data", dsetTag); vD.set("expr", "1.0*(x>45e-9)");
                    volHzoDrn = vD.computeResult()[0][40][0];
                    hzoVolDone = true;
                }
                NumericalFeature nD = model.result().numerical().create("wh_d_" + rank, "IntVolume");
                nD.selection().set(new int[]{4}); nD.set("data", dsetTag); nD.set("expr", "comp1.P_z_dyn*(x>45e-9)");
                whDrn[idx] = (nD.computeResult()[0][40][0] / volHzoDrn) * 100.0;

                System.out.printf(Locale.US, "  WH %s (%+.2fV, %.1fs): Avg=%+10.5f | Drn=%+10.5f uC/cm2%n",
                    labels[idx], vWrites[idx], sec, wh40[idx], whDrn[idx]);
            }

            // PHASE 2: Coupled 5.0 ns switching & readback (dt_max = 10 ps, rtol = 1e-3)
            System.out.println("\nPHASE 2: COUPLED 5.0 ns SWITCHING & READBACK (P-004 -mu_e*es.Dz/t_vo2)");
            comp1.variable("var1").set("T_eff", "T");
            model.physics("es").feature("pot_drn_es").active(true);
            model.physics("es").feature("pot_gate").set("V0", "0[V]");

            PrintWriter pwRes = new PrintWriter(new FileWriter(outDir + "/P004_L0L7_Coupled_Switching_Readback_Results.csv"));
            pwRes.println("Conductance_Rank,Legacy_WriteIndex,State_Label,Write_Amplitude_V,Run_Type,Solve_Time_s,Mesh_Tet," +
                "WH_4p0ns_Pz_Avg_uC_cm2,WH_4p0ns_Pz_Drn_gt45nm_uC_cm2,Phase2_t0_Pz_Avg_uC_cm2,Handoff_Diff_uC_cm2," +
                "Pre_V_ch_V,Pre_I_d_uA,Pre_R_kohm,Pre_G_uS,Pre_Stat_G_uS,Pre_Ballast_Residual_mV," +
                "Spike_I_peak_uA,Spike_T_peak_VO2_K,Spike_T_peak_VO2_Time_ns,Spike_T_peak_HZO_K,Spike_R_min_kohm,Spike_Sigma_Max_S_m,Collapse_Factor,Switched_MIT," +
                "Recovery_4p1ns_R_kohm,Recovery_4p1ns_T_VO2_K," +
                "Post_V_ch_V,Post_I_d_uA,Post_R_kohm,Post_G_uS,Post_Stat_V_ch_V,Post_Stat_I_d_uA,Post_Stat_G_uS,Post_Ballast_Residual_mV,Max_Wf_Ballast_Residual_mV," +
                "Post_Pz_Avg_uC_cm2,Post_Pz_Drn_gt45nm_uC_cm2,Post_Sig_Drn_gt45nm_S_m,Post_T_max_VO2_4p8ns_K," +
                "Delta_Pz_uC_cm2,Delta_G_uS,Spike_Minus_Control_Delta_Pz_uC_cm2,Spike_Minus_Control_Delta_G_uS," +
                "Solver_Tag,Study_Tag,Dataset_Tag,Solver_maxstepconstraintbdf,Solver_maxstepbdf_s");

            PrintWriter pwWave = new PrintWriter(new FileWriter(outDir + "/P004_L0L7_Waveforms.csv"));
            pwWave.println("Conductance_Rank,Legacy_WriteIndex,State_Label,Write_Amplitude_V,Run_Type,Time_ns,V_src_V,V_ch_V,I_d_uA,R_ch_kohm,G_uS,T_peak_VO2_K,T_avg_VO2_K,T_peak_HZO_K,Pz_Avg_uC_cm2,Ballast_Residual_mV");

            double volVo2Drn = 0;
            boolean vo2VolDone = false;

            double[][] postG = new double[2][2];
            double[][] postStatG = new double[2][2];
            double[][] deltaPz = new double[2][2];

            // Pre-store transient summaries before running withsol probes
            int nTraj = 4;
            int[] rRank = new int[nTraj], rLeg = new int[nTraj], rType = new int[nTraj], rIdx = new int[nTraj];
            double[] rSec = new double[nTraj], rT0Pz = new double[nTraj], rHand = new double[nTraj];
            double[] rPreV = new double[nTraj], rPreI = new double[nTraj], rPreR = new double[nTraj], rPreG = new double[nTraj], rPreBal = new double[nTraj];
            double[] rSpkI = new double[nTraj], rSpkTv = new double[nTraj], rSpkTvT = new double[nTraj], rSpkTh = new double[nTraj], rSpkRm = new double[nTraj], rSpkSg = new double[nTraj], rColl = new double[nTraj];
            boolean[] rSw = new boolean[nTraj];
            double[] rRecR = new double[nTraj], rRecT = new double[nTraj];
            double[] rPostV = new double[nTraj], rPostI = new double[nTraj], rPostR = new double[nTraj], rPostG = new double[nTraj], rPostBal = new double[nTraj], rMaxBal = new double[nTraj];
            double[] rPostPz = new double[nTraj], rPostPzDrn = new double[nTraj], rPostSigDrn = new double[nTraj], rPostTv = new double[nTraj], rDPz = new double[nTraj], rDG = new double[nTraj];
            String[] rSolTag = new String[nTraj], rStdTag = new String[nTraj], rDsetTag = new String[nTraj], rCapCon = new String[nTraj], rCapVal = new String[nTraj];

            int tPtr = 0;
            for (int idx = 0; idx < 2; idx++) {
                int rank = condRanks[idx];
                model.physics("dode").feature("init1").set("u", "withsol('sol_wh_L" + rank + "', comp1.u, setval(t, 4.0e-9))");

                for (int runType = 1; runType >= 0; runType--) {
                    String runLabel = (runType == 1) ? "Pulsed_Spike" : "Matched_Control";
                    model.param().set("is_pulse_run", String.valueOf(runType));

                    String tag = "p004_L" + rank + "_r" + runType;
                    String stdTag = "std_" + tag;
                    String solTag = "sol_" + tag;
                    String dsetTag = "dset_" + tag;

                    Study std = model.study().create(stdTag);
                    std.create("time", "Transient");
                    std.feature("time").set("tlist", "range(0, 0.025e-9, 5.0e-9)");
                    std.feature("time").set("rtol", "1.0e-3");
                    std.feature("time").set("activate", new String[]{"dode", "on", "es", "on", "ec", "on", "cir", "on", "ht", "on"});

                    SolverSequence sol = model.sol().create(solTag);
                    sol.study(stdTag);
                    sol.createAutoSequence(stdTag);
                    sol.feature("t1").feature("se1").feature("ss1").set("segvar", new String[]{"comp1_currents", "comp1_V2", "comp1_ec_term_drn_V0_ode", "comp1_V"});
                    for (String st : sol.feature("t1").feature("se1").feature().tags()) {
                        if (st.equals("ss3")) sol.feature("t1").feature("se1").feature().remove("ss3");
                    }
                    sol.feature("t1").feature("se1").feature("ss1").set("linsolver", "dDef");
                    sol.feature("t1").feature("dDef").set("linsolver", "mumps");
                    sol.feature("t1").set("maxstepconstraintbdf", "const");
                    sol.feature("t1").set("maxstepbdf", "1.0000e-11");

                    long t0 = System.currentTimeMillis();
                    System.out.printf(Locale.US, "  Solving %s | %s (dt_max=10ps)...%n", labels[idx], runLabel);
                    sol.runAll();
                    double sec = (System.currentTimeMillis() - t0) * 1e-3;
                    System.out.printf(Locale.US, "    Solved in %.2f s.%n", sec);

                    String capCon = sol.feature("t1").getString("maxstepconstraintbdf");
                    String capVal = sol.feature("t1").getString("maxstepbdf");

                    model.result().dataset().create(dsetTag, "Solution");
                    model.result().dataset(dsetTag).set("solution", solTag);

                    NumericalFeature evV3 = model.result().numerical().create("v3_" + tag, "EvalGlobal");
                    evV3.set("data", dsetTag); evV3.set("expr", new String[]{"cir.v_3"});
                    double[][][] v3Arr = evV3.computeResult();

                    NumericalFeature evV1 = model.result().numerical().create("v1_" + tag, "EvalGlobal");
                    evV1.set("data", dsetTag); evV1.set("expr", new String[]{"cir.v_1"});
                    double[][][] v1Arr = evV1.computeResult();

                    NumericalFeature evI = model.result().numerical().create("id_" + tag, "EvalGlobal");
                    evI.set("data", dsetTag); evI.set("expr", new String[]{"abs(ec.I0_1)"});
                    double[][][] iArr = evI.computeResult();

                    NumericalFeature maxTv = model.result().numerical().create("tv_" + tag, "MaxVolume");
                    maxTv.set("data", dsetTag); maxTv.selection().set(new int[]{3}); maxTv.set("expr", "T");
                    double[][][] tvArr = maxTv.computeResult();

                    NumericalFeature avgTv = model.result().numerical().create("tva_" + tag, "AvVolume");
                    avgTv.set("data", dsetTag); avgTv.selection().set(new int[]{3}); avgTv.set("expr", "T");
                    double[][][] tvaArr = avgTv.computeResult();

                    NumericalFeature maxTh = model.result().numerical().create("th_" + tag, "MaxVolume");
                    maxTh.set("data", dsetTag); maxTh.selection().set(new int[]{4}); maxTh.set("expr", "T");
                    double[][][] thArr = maxTh.computeResult();

                    NumericalFeature maxSig = model.result().numerical().create("sg_" + tag, "MaxVolume");
                    maxSig.set("data", dsetTag); maxSig.selection().set(new int[]{3}); maxSig.set("expr", "comp1.sigma_vo2_active");
                    double[][][] sigArr = maxSig.computeResult();

                    NumericalFeature avPz = model.result().numerical().create("pz_" + tag, "AvVolume");
                    avPz.set("data", dsetTag); avPz.selection().set(new int[]{4}); avPz.set("expr", "comp1.P_z_dyn");
                    double[][][] pzArr = avPz.computeResult();

                    if (!vo2VolDone) {
                        NumericalFeature vdV = model.result().numerical().create("vvd_" + tag, "IntVolume");
                        vdV.selection().set(new int[]{3}); vdV.set("data", dsetTag); vdV.set("expr", "1.0*(x>45e-9)");
                        volVo2Drn = vdV.computeResult()[0][0][0];
                        vo2VolDone = true;
                    }

                    int idxPre = 8, idxRec = 164, idxPost = 192; // t = 0.200, 4.100, 4.800 ns
                    double pzT0 = pzArr[0][0][0] * 100.0;
                    double iPeak = 0, tvPeak = 0, tvPeakT = 0, thPeak = 0, rMin = 1e9, sigMax = 0, maxBal = 0;

                    int nSteps = v3Arr[0].length;
                    for (int i = 0; i < nSteps; i++) {
                        double t_ns = i * 0.025;
                        double v3 = v3Arr[0][i][0];
                        double v1 = v1Arr[0][i][0];
                        double i_A = Math.abs(iArr[0][i][0]);
                        double i_uA = i_A * 1e6;
                        double tv = tvArr[0][i][0];
                        double tva = tvaArr[0][i][0];
                        double th = thArr[0][i][0];
                        double sig = sigArr[0][i][0];
                        double pz_uC = pzArr[0][i][0] * 100.0;
                        double bal_mV = Math.abs(v3 - (v1 + 50.0e3 * i_A)) * 1e3;
                        if (bal_mV > maxBal) maxBal = bal_mV;
                        double r_kohm = (i_A > 1e-10 && Math.abs(v1) > 1e-9) ? (v1 / i_A) * 1e-3 : 0.0;
                        double g_uS = (Math.abs(v1) > 1e-9) ? (i_A / v1) * 1e6 : 0.0;

                        if (i_uA > iPeak) iPeak = i_uA;
                        if (tv > tvPeak) { tvPeak = tv; tvPeakT = t_ns; }
                        if (th > thPeak) thPeak = th;
                        if (sig > sigMax) sigMax = sig;
                        if (i_A > 1.0e-6 && r_kohm > 0.0 && r_kohm < rMin) rMin = r_kohm;

                        pwWave.printf(Locale.US, "%d,%d,%s,%+.2f,%s,%.4f,%.16e,%.16e,%.16e,%.16e,%.16e,%.10f,%.10f,%.10f,%+.16e,%.6e%n",
                            rank, legacyIdx[idx], labels[idx], vWrites[idx], runLabel, t_ns, v3, v1, i_uA, r_kohm, g_uS, tv, tva, th, pz_uC, bal_mV);
                    }
                    pwWave.flush();

                    double vPre = v1Arr[0][idxPre][0], iPre = Math.abs(iArr[0][idxPre][0]);
                    double rPre = (vPre / iPre) * 1e-3, gPre = (iPre / vPre) * 1e6;
                    double balPre = Math.abs(v3Arr[0][idxPre][0] - (vPre + 50.0e3 * iPre)) * 1e3;

                    double vRec = v1Arr[0][idxRec][0], iRec = Math.abs(iArr[0][idxRec][0]);
                    double rRec = (vRec / iRec) * 1e-3, tvRec = tvArr[0][idxRec][0];

                    double vPost = v1Arr[0][idxPost][0], iPost = Math.abs(iArr[0][idxPost][0]);
                    double rPost = (vPost / iPost) * 1e-3, gPost = (iPost / vPost) * 1e6;
                    double balPost = Math.abs(v3Arr[0][idxPost][0] - (vPost + 50.0e3 * iPost)) * 1e3;

                    NumericalFeature pzD = model.result().numerical().create("pzd_" + tag, "IntVolume");
                    pzD.selection().set(new int[]{4}); pzD.set("data", dsetTag); pzD.set("expr", "comp1.P_z_dyn*(x>45e-9)");
                    double postPzDrn = (pzD.computeResult()[0][idxPost][0] / volHzoDrn) * 100.0;

                    NumericalFeature sgD = model.result().numerical().create("sgd_" + tag, "IntVolume");
                    sgD.selection().set(new int[]{3}); sgD.set("data", dsetTag); sgD.set("expr", "comp1.sigma_vo2_active*(x>45e-9)");
                    double postSigDrn = sgD.computeResult()[0][idxPost][0] / volVo2Drn;

                    double postPzAvg = pzArr[0][idxPost][0] * 100.0;
                    double collapse = rPre / rMin;
                    boolean switched = (tvPeak >= 344.15 && rMin <= 25.0 && collapse >= 8.0 && sigMax >= 5.0e4);
                    double dPz = postPzAvg - pzT0;
                    double dG = gPost - gPre;

                    rIdx[tPtr] = idx; rRank[tPtr] = rank; rLeg[tPtr] = legacyIdx[idx]; rType[tPtr] = runType;
                    rSec[tPtr] = sec; rT0Pz[tPtr] = pzT0; rHand[tPtr] = pzT0 - wh40[idx];
                    rPreV[tPtr] = vPre; rPreI[tPtr] = iPre * 1e6; rPreR[tPtr] = rPre; rPreG[tPtr] = gPre; rPreBal[tPtr] = balPre;
                    rSpkI[tPtr] = iPeak; rSpkTv[tPtr] = tvPeak; rSpkTvT[tPtr] = tvPeakT; rSpkTh[tPtr] = thPeak;
                    rSpkRm[tPtr] = rMin; rSpkSg[tPtr] = sigMax; rColl[tPtr] = collapse; rSw[tPtr] = switched;
                    rRecR[tPtr] = rRec; rRecT[tPtr] = tvRec;
                    rPostV[tPtr] = vPost; rPostI[tPtr] = iPost * 1e6; rPostR[tPtr] = rPost; rPostG[tPtr] = gPost; rPostBal[tPtr] = balPost; rMaxBal[tPtr] = maxBal;
                    rPostPz[tPtr] = postPzAvg; rPostPzDrn[tPtr] = postPzDrn; rPostSigDrn[tPtr] = postSigDrn; rPostTv[tPtr] = tvArr[0][idxPost][0];
                    rDPz[tPtr] = dPz; rDG[tPtr] = dG;
                    rSolTag[tPtr] = solTag; rStdTag[tPtr] = stdTag; rDsetTag[tPtr] = dsetTag; rCapCon[tPtr] = capCon; rCapVal[tPtr] = capVal;
                    postG[idx][runType] = gPost;
                    deltaPz[idx][runType] = dPz;
                    tPtr++;

                    System.out.printf(Locale.US,
                        "    PreG=%.5f -> PostG=%.5f uS (dG=%+.4f nS) | PkT=%.2fK Rmin=%.3fk Sw=%b | PostPz=%+.4f (Drn=%+.4f)%n",
                        gPre, gPost, dG * 1e3, tvPeak, rMin, switched, postPzAvg, postPzDrn);
                }
            }
            pwWave.close();

            // PHASE 3: Coupled withsol stationary readbacks at Pre (0.200 ns) and Post (4.800 ns)
            System.out.println("\nPHASE 3: COUPLED withsol STATIONARY READBACKS (Pre 0.200ns & Post 4.800ns)");
            comp1.variable().create("var_p004probe");
            comp1.variable("var_p004probe").set("P_z_snap", "withsol('sol_p004_L0_r1', comp1.P_z_dyn, setval(t, probe_t))");
            comp1.variable("var_p004probe").set("T_snap", "withsol('sol_p004_L0_r1', T, setval(t, probe_t))");
            comp1.variable("var_p004probe").set("sigma_vo2_snap",
                "max(10.0[S/m], sigma_vo2_ins - mu_e * es.Dz / t_vo2) + (sigma_vo2_met - sigma_vo2_ins) * flc2hs(T_snap - T_mit, dT_mit)");

            model.physics("es").feature("cc_fe").set("Dr", new String[]{"0", "0", "comp1.P_z_snap"});
            model.physics("cir").feature("V1").set("value", "V_read");
            comp1.material("mat_vo2").propertyGroup("def").set("electricconductivity", "comp1.sigma_vo2_snap");

            Study stdP = model.study().create("std_p004_probe");
            stdP.create("stat", "Stationary");
            stdP.feature("stat").set("activate", new String[]{"dode", "off", "es", "on", "ec", "on", "cir", "on", "ht", "off"});
            SolverSequence solP = model.sol().create("sol_p004_probe");
            solP.study("std_p004_probe");
            solP.createAutoSequence("std_p004_probe");
            solP.feature("s1").feature("se1").feature("ss1").set("segvar", new String[]{"comp1_currents", "comp1_V2", "comp1_ec_term_drn_V0_ode", "comp1_V"});
            for (String st : solP.feature("s1").feature("se1").feature().tags()) {
                if (!st.equals("ss1") && st.startsWith("ss")) solP.feature("s1").feature("se1").feature().remove(st);
            }
            solP.feature("s1").feature("se1").feature("ss1").set("linsolver", "dDef");
            solP.feature("s1").feature("dDef").set("linsolver", "mumps");
            model.result().dataset().create("dset_p004_probe", "Solution");
            model.result().dataset("dset_p004_probe").set("solution", "sol_p004_probe");

            for (int t = 0; t < nTraj; t++) {
                int idx = rIdx[t];
                int rank = rRank[t];
                int runType = rType[t];
                String runLabel = (runType == 1) ? "Pulsed_Spike" : "Matched_Control";

                comp1.variable("var_p004probe").set("P_z_snap", "withsol('" + rSolTag[t] + "', comp1.P_z_dyn, setval(t, probe_t))");
                comp1.variable("var_p004probe").set("T_snap", "withsol('" + rSolTag[t] + "', T, setval(t, probe_t))");

                model.param().set("probe_t", "0.200e-9");
                solP.runAll();
                NumericalFeature pv1Pre = model.result().numerical().create("pv1p_" + t, "EvalGlobal");
                pv1Pre.set("data", "dset_p004_probe"); pv1Pre.set("expr", new String[]{"cir.v_1"});
                double sv1Pre = pv1Pre.computeResult()[0][0][0];
                NumericalFeature pidPre = model.result().numerical().create("pidp_" + t, "EvalGlobal");
                pidPre.set("data", "dset_p004_probe"); pidPre.set("expr", new String[]{"abs(ec.I0_1)"});
                double sidPre = pidPre.computeResult()[0][0][0];
                double statPreG = (sidPre / sv1Pre) * 1e6;

                model.param().set("probe_t", "4.800e-9");
                solP.runAll();
                NumericalFeature pv1Post = model.result().numerical().create("pv1q_" + t, "EvalGlobal");
                pv1Post.set("data", "dset_p004_probe"); pv1Post.set("expr", new String[]{"cir.v_1"});
                double sv1Post = pv1Post.computeResult()[0][0][0];
                NumericalFeature pidPost = model.result().numerical().create("pidq_" + t, "EvalGlobal");
                pidPost.set("data", "dset_p004_probe"); pidPost.set("expr", new String[]{"abs(ec.I0_1)"});
                double sidPost = pidPost.computeResult()[0][0][0];
                double statPostG = (sidPost / sv1Post) * 1e6;
                postStatG[idx][runType] = statPostG;

                String smcPz = (runType == 0) ? String.format(Locale.US, "%+.16e", deltaPz[idx][1] - deltaPz[idx][0]) : "NaN";
                String smcG  = (runType == 0) ? String.format(Locale.US, "%+.16e", postG[idx][1] - postG[idx][0]) : "NaN";

                pwRes.printf(Locale.US,
                    "%d,%d,%s,%+.2f,%s,%.2f,%d," +
                    "%+.16e,%+.16e,%+.16e,%+.6e," +
                    "%.16e,%.16e,%.16e,%.16e,%.16e,%.6e," +
                    "%.16e,%.10f,%.4f,%.10f,%.16e,%.10f,%.8f,%b," +
                    "%.6f,%.6f," +
                    "%.16e,%.16e,%.16e,%.16e,%.16e,%.16e,%.16e,%.6e,%.6e," +
                    "%+.16e,%+.16e,%.8f,%.6f," +
                    "%+.16e,%+.16e,%s,%s," +
                    "%s,%s,%s,%s,%s%n",
                    rank, rLeg[t], labels[idx], vWrites[idx], runLabel, rSec[t], nTet,
                    wh40[idx], whDrn[idx], rT0Pz[t], rHand[t],
                    rPreV[t], rPreI[t], rPreR[t], rPreG[t], statPreG, rPreBal[t],
                    rSpkI[t], rSpkTv[t], rSpkTvT[t], rSpkTh[t], rSpkRm[t], rSpkSg[t], rColl[t], rSw[t],
                    rRecR[t], rRecT[t],
                    rPostV[t], rPostI[t], rPostR[t], rPostG[t], sv1Post, sidPost * 1e6, statPostG, rPostBal[t], rMaxBal[t],
                    rPostPz[t], rPostPzDrn[t], rPostSigDrn[t], rPostTv[t],
                    rDPz[t], rDG[t], smcPz, smcG,
                    rSolTag[t], rStdTag[t], rDsetTag[t], rCapCon[t], rCapVal[t]);
                pwRes.flush();
            }
            pwRes.close();

            double ctrlGap_nS = (postG[1][0] - postG[0][0]) * 1e3;
            double pulsedGap_nS = (postG[1][1] - postG[0][1]) * 1e3;
            double statCtrlGap_nS = (postStatG[1][0] - postStatG[0][0]) * 1e3;
            double statPulsedGap_nS = (postStatG[1][1] - postStatG[0][1]) * 1e3;

            System.out.println("\n==========================================================================");
            System.out.println("P-004 CORRECTED L0/L7 ENDPOINT SUMMARY (G_HCS_L7 - G_LCS_L0):");
            System.out.printf(Locale.US, "  Transient 4.8ns: Ctrl=%+.4f nS | Pulsed=%+.4f nS | Narrowing=%+.4f nS (%.2f%%)%n",
                ctrlGap_nS, pulsedGap_nS, ctrlGap_nS - pulsedGap_nS, (ctrlGap_nS - pulsedGap_nS)/ctrlGap_nS*100.0);
            System.out.printf(Locale.US, "  StatProbe 4.8ns: Ctrl=%+.4f nS | Pulsed=%+.4f nS | Narrowing=%+.4f nS (%.2f%%)%n",
                statCtrlGap_nS, statPulsedGap_nS, statCtrlGap_nS - statPulsedGap_nS, (statCtrlGap_nS - statPulsedGap_nS)/statCtrlGap_nS*100.0);
            System.out.println("==========================================================================");

            model.save(outDir + "/P004_L0L7_Model.mph");
            ModelUtil.remove("ModelP004Pair");
            ModelUtil.disconnect();
            System.out.printf(Locale.US, "Completed P-004 L0/L7 Pair in %.1f s.%n", (System.currentTimeMillis() - tStart) * 1e-3);
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
    }
}
