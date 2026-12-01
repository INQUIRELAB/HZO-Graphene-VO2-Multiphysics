import com.comsol.model.*;
import com.comsol.model.util.*;
import java.io.*;
import java.util.*;

/**
 * RunEndOfHoldThreePulseTrain
 *
 * Bridges the final multilevel endurance gap: runs the EXACT 3-spike pulse train
 * from Priority 3 (5.0 ns, V_read = 0.50 V, R_load = 50 kohm, V_peak = 2.40 V across
 * Spike 1 [0.6..1.4 ns], Spike 2 [1.8..2.6 ns], Spike 3 [3.0..3.8 ns]) initialized
 * from the AUTHENTIC 3D SPATIAL END-OF-HOLD POLARIZATION FIELDS sol_wh_0..sol_wh_7
 * (4.0 ns write-hold on Geometry_Audited.mph, 12,819-tet Size 4 mesh, dt_max = 10.0 ps).
 *
 * Uses coupled cir + es + ec stationary readbacks via withsol onto each transient
 * 3D trajectory at Pre (0.20 ns), Post-P1 (1.70 ns), Post-P2 (2.90 ns), Post-P3 (4.10 ns),
 * and Final Post-Read (4.80 ns) across ALL 8 LEVELS, plus per-spike switching audit
 * across all 24 pulse events and 201-point full-precision continuous waveforms.
 */
public class RunEndOfHoldThreePulseTrain {

    public static void main(String[] args) {
        long tStart = System.currentTimeMillis();
        System.out.println("==========================================================================");
        System.out.println("COMSOL 6.3: CARRIED 3D END-OF-HOLD -> 3-PULSE SWITCHING & READBACK (8 LEVELS)");
        System.out.println("==========================================================================");

        try {
            ModelUtil.initStandalone(false);
            Model model = ModelUtil.load(
                "ModelEoHThreePulse",
                "COMSOL_Phase_IV_Physical_Validation/01_geometry/Geometry_Audited.mph"
            );
            ModelNode comp1 = model.component("comp1");

            for (String tag : model.physics().tags()) model.physics().remove(tag);
            for (String tag : model.study().tags()) model.study().remove(tag);
            for (String tag : model.sol().tags()) model.sol().remove(tag);
            for (String tag : comp1.material().tags()) comp1.material().remove(tag);
            for (String tag : model.variable().tags()) model.variable().remove(tag);
            for (String tag : comp1.variable().tags()) comp1.variable().remove(tag);

            // Calibrated Physical Parameters (exact baseline)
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

            model.param().set("V_write", "+1.80[V]");
            model.param().set("R_load", "50[kohm]");
            model.param().set("V_read", "0.50[V]");
            model.param().set("V_peak", "2.40[V]");
            model.param().set("probe_t", "0.20e-9");

            comp1.variable().create("var1");
            comp1.variable("var1").set("T_eff", "T_amb");
            comp1.variable("var1").set("p_gate_pulse", "flc2hs(t - 0.2e-9, 0.1e-9) - flc2hs(t - 1.2e-9, 0.1e-9)");
            comp1.variable("var1").set("V_gate", "V_write * p_gate_pulse");

            // Exact Priority 3 3-spike pulse train
            comp1.variable("var1").set("p_read_pre", "flc2hs(t, 0.05e-9) - flc2hs(t - 0.4e-9, 0.05e-9)");
            comp1.variable("var1").set("p_spike_1", "flc2hs(t - 0.6e-9, 0.05e-9) - flc2hs(t - 1.4e-9, 0.05e-9)");
            comp1.variable("var1").set("p_spike_2", "flc2hs(t - 1.8e-9, 0.05e-9) - flc2hs(t - 2.6e-9, 0.05e-9)");
            comp1.variable("var1").set("p_spike_3", "flc2hs(t - 3.0e-9, 0.05e-9) - flc2hs(t - 3.8e-9, 0.05e-9)");
            comp1.variable("var1").set("p_read_post", "flc2hs(t - 4.4e-9, 0.05e-9) - flc2hs(t - 5.0e-9, 0.05e-9)");
            comp1.variable("var1").set("V_src_t",
                "V_read * p_read_pre + V_peak * (p_spike_1 + p_spike_2 + p_spike_3) + V_read * p_read_post");

            comp1.variable("var1").set("P_z_dyn", "P_scale * u");
            comp1.variable("var1").set("sigma_gr", "-alpha_gr * (V - V_ref) * sqrt((V - V_ref)^2 + delta_V^2)");
            comp1.variable("var1").set("delta_sigma_carrier", "mu_e * es.Dz / t_vo2");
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

            // Exact Baseline Fine Mesh Size 4 (12,819 tets)
            model.mesh("mesh1").autoMeshSize(4);
            model.mesh("mesh1").run();
            int nTet = model.mesh("mesh1").getNumElem("tet");
            System.out.println("Mesh configured: Size 4 (" + nTet + " tets)");

            double[] vWrites = new double[]{+1.80, +1.55, +1.40, +1.20, -1.20, -1.40, -1.55, -1.80};
            String[] stateLabels = new String[]{
                "Level_0_Full_Depletion", "Level_1_Strong_Depletion", "Level_2_Moderate_Depletion", "Level_3_Weak_Depletion",
                "Level_4_Weak_Accumulation", "Level_5_Moderate_Accumulation", "Level_6_Strong_Accumulation", "Level_7_Full_Accumulation"
            };

            // PHASE 1: Solve all 8 authentic 3D end-of-hold polarization fields
            System.out.println("\nPHASE 1: SOLVING 8 AUTHENTIC 3D END-OF-HOLD WRITE-HOLD STATES");
            model.physics("es").feature("pot_drn_es").active(false);
            model.physics("es").feature("pot_gate").set("V0", "comp1.V_gate");
            model.physics("dode").feature("init1").set("u", "0");

            double[] wh40 = new double[8];
            double[] whStd = new double[8];
            for (int k = 0; k < 8; k++) {
                model.param().set("V_write", String.format(Locale.US, "%.2f[V]", vWrites[k]));
                String stdTag = "std_wh_" + k;
                String solTag = "sol_wh_" + k;
                String dsetTag = "dset_wh_" + k;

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

                NumericalFeature avPz = model.result().numerical().create("wh_av_" + k, "AvVolume");
                avPz.selection().set(new int[]{4}); avPz.set("data", dsetTag); avPz.set("expr", "comp1.P_z_dyn");
                double pz40_C = avPz.computeResult()[0][40][0];
                wh40[k] = pz40_C * 100.0;

                NumericalFeature avVar = model.result().numerical().create("wh_vr_" + k, "AvVolume");
                avVar.selection().set(new int[]{4}); avVar.set("data", dsetTag);
                avVar.set("expr", "(comp1.P_z_dyn - (" + String.format(Locale.US, "%.16e", pz40_C) + "[C/m^2]))^2");
                whStd[k] = Math.sqrt(Math.max(0.0, avVar.computeResult()[0][40][0])) * 100.0;

                System.out.printf(Locale.US, "  WH L%d (%+5.2fV, %.1fs): Avg=%+10.5f uC/cm2 | Std=%.4f%n",
                    k, vWrites[k], sec, wh40[k], whStd[k]);
            }

            // PHASE 2: Coupled 3-Pulse 5.0 ns switching & readback carrying 3D end-of-hold fields (dt_max = 10.0 ps)
            System.out.println("\nPHASE 2: COUPLED 3-PULSE TRAIN FROM CARRIED 3D END-OF-HOLD FIELDS (dt_max = 10.0 ps)");
            comp1.variable("var1").set("T_eff", "T");
            model.physics("es").feature("pot_drn_es").active(true);
            model.physics("es").feature("pot_gate").set("V0", "0[V]");

            String outDir = "manuscript_data/06_reviewer_weaknesses_resolved";
            String wfCsv = outDir + "/EndOfHold_ThreePulse_Waveforms.csv";
            PrintWriter pwWave = new PrintWriter(new FileWriter(wfCsv));
            pwWave.println("Level_Index,State_Label,Write_Amplitude_V,Time_ns,V_src_V,V_ch_V,I_d_uA,R_ch_kohm,G_uS,T_peak_VO2_K,T_peak_HZO_K,Pz_Avg_uC_cm2,Ballast_Residual_mV");

            double[] t0Handoff = new double[8];
            double[] transPreG = new double[8];
            double[] transPostG = new double[8];
            double[] maxWfBalArr = new double[8];
            double[] solveSec = new double[8];
            String[] capConstrArr = new String[8];
            String[] capValArr = new String[8];

            double[][] spkIpeak = new double[8][3];
            double[][] spkTpeak = new double[8][3];
            double[][] spkRmin  = new double[8][3];
            double[][] spkSmax  = new double[8][3];
            double[]   lvlPreR  = new double[8];
            boolean[][] spkSwitched = new boolean[8][3];

            for (int k = 0; k < 8; k++) {
                model.physics("dode").feature("init1").set("u", "withsol('sol_wh_" + k + "', comp1.u, setval(t, 4.0e-9))");

                String stdTag = "std_3p_L" + k;
                String solTag = "sol_3p_L" + k;
                String dsetTag = "dset_3p_L" + k;

                Study std = model.study().create(stdTag);
                std.create("time", "Transient");
                std.feature("time").set("tlist", "range(0, 0.025e-9, 5.0e-9)"); // 201 uniform steps: 0.20, 1.70, 2.90, 4.10, 4.80 ns all exact nodes!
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
                System.out.printf(Locale.US, "  Solving 3-Pulse L%d (%s, WH Pz=%+.4f uC/cm2)...%n", k, stateLabels[k], wh40[k]);
                sol.runAll();
                solveSec[k] = (System.currentTimeMillis() - t0) * 1e-3;
                capConstrArr[k] = sol.feature("t1").getString("maxstepconstraintbdf");
                capValArr[k] = sol.feature("t1").getString("maxstepbdf");

                model.result().dataset().create(dsetTag, "Solution");
                model.result().dataset(dsetTag).set("solution", solTag);

                NumericalFeature evV3 = model.result().numerical().create("v3_3p_" + k, "EvalGlobal");
                evV3.set("data", dsetTag); evV3.set("expr", new String[]{"cir.v_3"});
                double[][][] v3Arr = evV3.computeResult();

                NumericalFeature evV1 = model.result().numerical().create("v1_3p_" + k, "EvalGlobal");
                evV1.set("data", dsetTag); evV1.set("expr", new String[]{"cir.v_1"});
                double[][][] v1Arr = evV1.computeResult();

                NumericalFeature evI = model.result().numerical().create("id_3p_" + k, "EvalGlobal");
                evI.set("data", dsetTag); evI.set("expr", new String[]{"abs(ec.I0_1)"});
                double[][][] iArr = evI.computeResult();

                NumericalFeature maxTv = model.result().numerical().create("tv_3p_" + k, "MaxVolume");
                maxTv.set("data", dsetTag); maxTv.selection().set(new int[]{3}); maxTv.set("expr", "T");
                double[][][] tvArr = maxTv.computeResult();

                NumericalFeature maxTh = model.result().numerical().create("th_3p_" + k, "MaxVolume");
                maxTh.set("data", dsetTag); maxTh.selection().set(new int[]{4}); maxTh.set("expr", "T");
                double[][][] thArr = maxTh.computeResult();

                NumericalFeature maxSig = model.result().numerical().create("sg_3p_" + k, "MaxVolume");
                maxSig.set("data", dsetTag); maxSig.selection().set(new int[]{3}); maxSig.set("expr", "comp1.sigma_vo2_active");
                double[][][] sigArr = maxSig.computeResult();

                NumericalFeature avPz = model.result().numerical().create("pz_3p_" + k, "AvVolume");
                avPz.set("data", dsetTag); avPz.selection().set(new int[]{4}); avPz.set("expr", "comp1.P_z_dyn");
                double[][][] pzArr = avPz.computeResult();

                t0Handoff[k] = (pzArr[0][0][0] * 100.0) - wh40[k];
                for (int sp = 0; sp < 3; sp++) {
                    spkIpeak[k][sp] = 0; spkTpeak[k][sp] = 0; spkRmin[k][sp] = 1e9; spkSmax[k][sp] = 0;
                }

                double maxBal = 0;
                int nSteps = v3Arr[0].length;
                for (int i = 0; i < nSteps; i++) {
                    double t_ns = i * 0.025;
                    double v3 = v3Arr[0][i][0];
                    double v1 = v1Arr[0][i][0];
                    double i_A = Math.abs(iArr[0][i][0]);
                    double i_uA = i_A * 1e6;
                    double tv = tvArr[0][i][0];
                    double th = thArr[0][i][0];
                    double sig = sigArr[0][i][0];
                    double pz_uC = pzArr[0][i][0] * 100.0;
                    double bal_mV = Math.abs(v3 - (v1 + 50.0e3 * i_A)) * 1e3;
                    if (bal_mV > maxBal) maxBal = bal_mV;

                    double r_kohm = (i_A > 1e-10 && Math.abs(v1) > 1e-9) ? (v1 / i_A) * 1e-3 : 0.0;
                    double g_uS = (Math.abs(v1) > 1e-9) ? (i_A / v1) * 1e6 : 0.0;

                    if (i == 8) {
                        lvlPreR[k] = r_kohm;
                        transPreG[k] = g_uS;
                    }
                    if (i == 192) {
                        transPostG[k] = g_uS;
                    }

                    int spIdx = -1;
                    if (t_ns >= 0.60 - 1e-4 && t_ns <= 1.40 + 1e-4) spIdx = 0;
                    else if (t_ns >= 1.80 - 1e-4 && t_ns <= 2.60 + 1e-4) spIdx = 1;
                    else if (t_ns >= 3.00 - 1e-4 && t_ns <= 3.80 + 1e-4) spIdx = 2;

                    if (spIdx >= 0) {
                        if (i_uA > spkIpeak[k][spIdx]) spkIpeak[k][spIdx] = i_uA;
                        if (tv > spkTpeak[k][spIdx]) spkTpeak[k][spIdx] = tv;
                        if (sig > spkSmax[k][spIdx]) spkSmax[k][spIdx] = sig;
                        if (i_A > 1.0e-6 && r_kohm > 0.0 && r_kohm < spkRmin[k][spIdx]) spkRmin[k][spIdx] = r_kohm;
                    }

                    pwWave.printf(Locale.US, "%d,%s,%+.2f,%.4f,%.16e,%.16e,%.16e,%.16e,%.16e,%.10f,%.10f,%+.16e,%.6e%n",
                        k, stateLabels[k], vWrites[k], t_ns, v3, v1, i_uA, r_kohm, g_uS, tv, th, pz_uC, bal_mV);
                }
                pwWave.flush();
                maxWfBalArr[k] = maxBal;

                for (int sp = 0; sp < 3; sp++) {
                    double collapse = lvlPreR[k] / spkRmin[k][sp];
                    spkSwitched[k][sp] = (spkTpeak[k][sp] >= 344.15 && spkRmin[k][sp] <= 25.0 && collapse >= 8.0 && spkSmax[k][sp] >= 5.0e4);
                }
                System.out.printf(Locale.US, "    Solved in %.1fs | Handoff=%+.2e | Sw=[%b,%b,%b] | TransG: %.5f -> %.5f uS%n",
                    solveSec[k], t0Handoff[k], spkSwitched[k][0], spkSwitched[k][1], spkSwitched[k][2], transPreG[k], transPostG[k]);
            }
            pwWave.close();

            // PHASE 3: Coupled cir + es + ec stationary withsol readbacks at all 5 stages (0.20, 1.70, 2.90, 4.10, 4.80 ns)
            System.out.println("\nPHASE 3: COUPLED POST-PULSE STATIONARY READBACKS VIA withsol (5 STAGES x 8 LEVELS)");
            comp1.variable().create("var_3pprobe");
            comp1.variable("var_3pprobe").set("P_z_snap", "withsol('sol_3p_L0', comp1.P_z_dyn, setval(t, probe_t))");
            comp1.variable("var_3pprobe").set("T_snap", "withsol('sol_3p_L0', T, setval(t, probe_t))");
            comp1.variable("var_3pprobe").set("sigma_vo2_snap",
                "max(10.0[S/m], sigma_vo2_ins + mu_e * es.Dz / t_vo2) + (sigma_vo2_met - sigma_vo2_ins) * flc2hs(T_snap - T_mit, dT_mit)");

            model.physics("es").feature("cc_fe").set("Dr", new String[]{"0", "0", "comp1.P_z_snap"});
            model.physics("cir").feature("V1").set("value", "V_read");
            comp1.material("mat_vo2").propertyGroup("def").set("electricconductivity", "comp1.sigma_vo2_snap");

            Study stdP = model.study().create("std_3p_probe");
            stdP.create("stat", "Stationary");
            stdP.feature("stat").set("activate", new String[]{"dode", "off", "es", "on", "ec", "on", "cir", "on", "ht", "off"});
            SolverSequence solP = model.sol().create("sol_3p_probe");
            solP.study("std_3p_probe");
            solP.createAutoSequence("std_3p_probe");
            solP.feature("s1").feature("se1").feature("ss1").set("segvar", new String[]{"comp1_currents", "comp1_V2", "comp1_ec_term_drn_V0_ode", "comp1_V"});
            for (String st : solP.feature("s1").feature("se1").feature().tags()) {
                if (!st.equals("ss1") && st.startsWith("ss")) solP.feature("s1").feature("se1").feature().remove(st);
            }
            solP.feature("s1").feature("se1").feature("ss1").set("linsolver", "dDef");
            solP.feature("s1").feature("dDef").set("linsolver", "mumps");

            model.result().dataset().create("dset_3p_probe", "Solution");
            model.result().dataset("dset_3p_probe").set("solution", "sol_3p_probe");

            double[] probeTimes = new double[]{0.20e-9, 1.70e-9, 2.90e-9, 4.10e-9, 4.80e-9};
            double[][] gVals = new double[8][5];
            double[][] vVals = new double[8][5];
            double[][] iVals = new double[8][5];
            double[][] pzVals = new double[8][5];
            double[][] tVo2Vals = new double[8][5];
            double[][] balVals = new double[8][5];

            for (int k = 0; k < 8; k++) {
                comp1.variable("var_3pprobe").set("P_z_snap", "withsol('sol_3p_L" + k + "', comp1.P_z_dyn, setval(t, probe_t))");
                comp1.variable("var_3pprobe").set("T_snap", "withsol('sol_3p_L" + k + "', T, setval(t, probe_t))");

                for (int ti = 0; ti < 5; ti++) {
                    model.param().set("probe_t", String.format(Locale.US, "%.4e", probeTimes[ti]));
                    solP.runAll();

                    String suf = "_L" + k + "_t" + ti;
                    NumericalFeature evV3p = model.result().numerical().create("v3p" + suf, "EvalGlobal");
                    evV3p.set("data", "dset_3p_probe"); evV3p.set("expr", new String[]{"cir.v_3"});
                    double v3 = evV3p.computeResult()[0][0][0];

                    NumericalFeature evV1p = model.result().numerical().create("v1p" + suf, "EvalGlobal");
                    evV1p.set("data", "dset_3p_probe"); evV1p.set("expr", new String[]{"cir.v_1"});
                    double v1 = evV1p.computeResult()[0][0][0];

                    NumericalFeature evIp = model.result().numerical().create("idp" + suf, "EvalGlobal");
                    evIp.set("data", "dset_3p_probe"); evIp.set("expr", new String[]{"abs(ec.I0_1)"});
                    double id = evIp.computeResult()[0][0][0];

                    NumericalFeature avPzp = model.result().numerical().create("pzp" + suf, "AvVolume");
                    avPzp.set("data", "dset_3p_probe"); avPzp.selection().set(new int[]{4}); avPzp.set("expr", "comp1.P_z_snap");
                    double pz = avPzp.computeResult()[0][0][0] * 100.0;

                    NumericalFeature maxTp = model.result().numerical().create("tvp" + suf, "MaxVolume");
                    maxTp.set("data", "dset_3p_probe"); maxTp.selection().set(new int[]{3}); maxTp.set("expr", "comp1.T_snap");
                    double tSn = maxTp.computeResult()[0][0][0];

                    vVals[k][ti] = v1;
                    iVals[k][ti] = id * 1e6;
                    gVals[k][ti] = (id / v1) * 1e6;
                    pzVals[k][ti] = pz;
                    tVo2Vals[k][ti] = tSn;
                    balVals[k][ti] = Math.abs(v3 - (v1 + 50.0e3 * id)) * 1e3;
                }
                System.out.printf(Locale.US,
                    "  Probe L%d: G[Pre=%.5f P1=%.5f P2=%.5f P3=%.5f Final=%.5f] uS (Trans=%.5f uS) | maxT_snap=%.2fK%n",
                    k, gVals[k][0], gVals[k][1], gVals[k][2], gVals[k][3], gVals[k][4], transPostG[k], tVo2Vals[k][4]);
            }

            // Export Unified 8-Level 3-Pulse Matrix CSV
            String outMatCsv = outDir + "/EndOfHold_ThreePulse_All8_Matrix.csv";
            PrintWriter pwM = new PrintWriter(new FileWriter(outMatCsv));
            pwM.println("Level_Index,State_Label,Write_Amplitude_V,Mesh_Tet,dt_cap_ps," +
                "WH_4p0ns_Pz_Avg_uC_cm2,WH_4p0ns_Pz_Std_uC_cm2,Handoff_Diff_uC_cm2," +
                "G_Pre_0.20ns_uS,G_PostP1_1.70ns_uS,G_PostP2_2.90ns_uS,G_PostP3_4.10ns_uS,G_Final_4.80ns_uS,G_Trans_4.80ns_uS," +
                "Pz_Pre_uC_cm2,Pz_PostP1_uC_cm2,Pz_PostP2_uC_cm2,Pz_PostP3_uC_cm2,Pz_Final_4.80ns_uC_cm2," +
                "Gap_Pre_nS,Gap_PostP1_nS,Gap_PostP2_nS,Gap_PostP3_nS,Gap_Final_nS,Final_Rel_Gap_Pct,Final_Delta_I_nA," +
                "Pulse1_Switched,Pulse2_Switched,Pulse3_Switched,Monotonic_After_Pulse3,Max_Wf_Ballast_mV,Max_Probe_Ballast_mV," +
                "Solver_maxstepconstraintbdf,Solver_maxstepbdf_s");

            for (int k = 0; k < 8; k++) {
                String[] gapStr = new String[5];
                String relStr = "None";
                String diStr = "None";
                double maxPBal = 0;
                for (int ti = 0; ti < 5; ti++) {
                    if (balVals[k][ti] > maxPBal) maxPBal = balVals[k][ti];
                    if (k < 7) {
                        double gap = (gVals[k + 1][ti] - gVals[k][ti]) * 1e3;
                        gapStr[ti] = String.format(Locale.US, "%+.6f", gap);
                    } else {
                        gapStr[ti] = "None";
                    }
                }
                if (k < 7) {
                    double gapF = (gVals[k + 1][4] - gVals[k][4]) * 1e3;
                    double gMid = 0.5 * (gVals[k + 1][4] + gVals[k][4]);
                    relStr = String.format(Locale.US, "%+.6f", (gapF * 1e-3 / gMid) * 100.0);
                    diStr = String.format(Locale.US, "%+.6f", (iVals[k + 1][4] - iVals[k][4]) * 1e3);
                }
                String mono = (k < 7) ? ((gVals[k + 1][4] > gVals[k][4]) ? "MONOTONIC" : "REVERSED") : "UPPER_ENDPOINT";

                pwM.printf(Locale.US,
                    "%d,%s,%+.2f,%d,10.0,%+.12f,%.8f,%+.6e," +
                    "%.12f,%.12f,%.12f,%.12f,%.12f,%.12f," +
                    "%+.8f,%+.8f,%+.8f,%+.8f,%+.8f," +
                    "%s,%s,%s,%s,%s,%s,%s,%b,%b,%b,%s,%.6e,%.6e,%s,%s%n",
                    k, stateLabels[k], vWrites[k], nTet, wh40[k], whStd[k], t0Handoff[k],
                    gVals[k][0], gVals[k][1], gVals[k][2], gVals[k][3], gVals[k][4], transPostG[k],
                    pzVals[k][0], pzVals[k][1], pzVals[k][2], pzVals[k][3], pzVals[k][4],
                    gapStr[0], gapStr[1], gapStr[2], gapStr[3], gapStr[4], relStr, diStr,
                    spkSwitched[k][0], spkSwitched[k][1], spkSwitched[k][2], mono, maxWfBalArr[k], maxPBal,
                    capConstrArr[k], capValArr[k]);
            }
            pwM.close();

            // Export Per-Spike Switching CSV (24 events)
            String outSwCsv = outDir + "/EndOfHold_ThreePulse_PerSpike_Switching.csv";
            PrintWriter pwSw = new PrintWriter(new FileWriter(outSwCsv));
            pwSw.println("Level_Index,State_Label,WH_4p0ns_Pz_Avg_uC_cm2,Spike_Index,Time_Interval_ns,Pre_R_kohm,Spike_I_peak_uA,Spike_T_peak_VO2_K,Spike_Min_R_kohm,Collapse_Factor,Spike_Sigma_Max_S_m,Switched_MIT,Switching_Verdict");
            String[] timeInts = new String[]{"0.60-1.40", "1.80-2.60", "3.00-3.80"};
            for (int k = 0; k < 8; k++) {
                for (int sp = 0; sp < 3; sp++) {
                    double collapse = lvlPreR[k] / spkRmin[k][sp];
                    boolean sw = spkSwitched[k][sp];
                    pwSw.printf(Locale.US, "%d,%s,%+.6f,%d,%s,%.6f,%.6f,%.4f,%.6f,%.4f,%.4f,%b,%s%n",
                        k, stateLabels[k], wh40[k], (sp + 1), timeInts[sp],
                        lvlPreR[k], spkIpeak[k][sp], spkTpeak[k][sp], spkRmin[k][sp], collapse, spkSmax[k][sp],
                        sw, sw ? "VOLATILE_MOTT_SWITCHED" : "SUBTHRESHOLD_NO_SWITCH");
                }
            }
            pwSw.close();

            String outMph = outDir + "/EndOfHold_ThreePulse_Model.mph";
            System.out.println("\nSaving 3-pulse carried-field model to " + outMph + "...");
            model.save(outMph);
            ModelUtil.disconnect();
            System.out.printf(Locale.US, "RunEndOfHoldThreePulseTrain completed cleanly in %.1f s.%n", (System.currentTimeMillis() - tStart) * 1e-3);
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}
