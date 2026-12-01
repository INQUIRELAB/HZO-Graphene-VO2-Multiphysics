import com.comsol.model.*;
import com.comsol.model.util.*;
import java.io.*;
import java.util.*;

/**
 * RunP002GrapheneHeatSpreadingCheck
 *
 * Targeted P-001/P-002 endpoint switching verification WITH graphene thermal
 * heat spreading active (ht -> HighlyConductiveLayer on Boundary 16:
 * ds = 1.0 nm, ks = 201.0 W/(m*K), rhos = 737.0 kg/m^3, Cp_s = 709.0 J/(kg*K)),
 * under the P-004 corrected carrier sign (-mu_e * es.Dz / t_vo2) and 2.40 V drive.
 * Tests paired Pulsed_Spike (2.40 V) and Matched_Control (0.00 V) on L0 (-1.80 V LCS)
 * and L7 (+1.80 V HCS) carrying 3D end-of-hold polarization fields (t = 4.0 ns).
 */
public class RunP002GrapheneHeatSpreadingCheck {

    public static void main(String[] args) {
        long tStart = System.currentTimeMillis();
        System.out.println("==========================================================================");
        System.out.println("COMSOL 6.3: P-002 GRAPHENE HEAT-SPREADING (hcl_gr) 2.40 V ENDPOINT CHECK");
        System.out.println("==========================================================================");

        String outDir = "manuscript_data/06_reviewer_weaknesses_resolved";
        new File(outDir).mkdirs();

        try {
            ModelUtil.initStandalone(false);
            Model model = ModelUtil.load(
                "ModelP002Hcl",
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
            comp1.variable("var1").set("delta_sigma_carrier", "-mu_e * es.Dz / t_vo2");
            comp1.variable("var1").set("sigma_vo2_active",
                "max(10.0[S/m], sigma_vo2_ins + delta_sigma_carrier) + (sigma_vo2_met - sigma_vo2_ins) * flc2hs(T_eff - T_mit, dT_mit)");
            comp1.variable("var1").set("alpha_fe_T", "alpha_0 * (T_eff - T_C)");
            comp1.variable("var1").set("E_eff", "es.Ez - (alpha_fe_T * (P_scale*u) + beta_fe * ((P_scale*u)^3))");
            comp1.variable("var1").set("E_pin_T", "E_pin * max(0.1, (T_C - T_eff) / (T_C - T_amb))^1.5");
            comp1.variable("var1").set("pin_factor", "flc2hs(abs(E_eff) - E_pin_T, dE_pin)");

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
            // P-002 ENABLED: Highly Conductive Graphene Layer on Boundary 16
            model.physics("ht").create("hcl_gr", "HighlyConductiveLayer", 2);
            model.physics("ht").feature("hcl_gr").selection().set(new int[]{16});
            model.physics("ht").feature("hcl_gr").set("ds", "1.0[nm]");
            model.physics("ht").feature("hcl_gr").set("ks_mat", "userdef");
            model.physics("ht").feature("hcl_gr").set("ks", "201.0[W/(m*K)]");
            model.physics("ht").feature("hcl_gr").set("rhos_mat", "userdef");
            model.physics("ht").feature("hcl_gr").set("rhos", "737.0[kg/m^3]");
            model.physics("ht").feature("hcl_gr").set("Cp_s_mat", "userdef");
            model.physics("ht").feature("hcl_gr").set("Cp_s", "709.0[J/(kg*K)]");

            model.mesh("mesh1").autoMeshSize(4);
            model.mesh("mesh1").run();
            int nTet = model.mesh("mesh1").getNumElem("tet");

            int[] condRanks = new int[]{0, 7};
            double[] vWrites = new double[]{-1.80, +1.80};
            String[] labels = new String[]{"P004_L0_LCS_Depletion", "P004_L7_HCS_Accumulation"};

            model.physics("es").feature("pot_drn_es").active(false);
            model.physics("es").feature("pot_gate").set("V0", "comp1.V_gate");
            model.physics("dode").feature("init1").set("u", "0");

            double[] wh40 = new double[2];
            for (int idx = 0; idx < 2; idx++) {
                int rank = condRanks[idx];
                model.param().set("V_write", String.format(Locale.US, "%.2f[V]", vWrites[idx]));
                Study std = model.study().create("std_wh_" + rank);
                std.create("time", "Transient");
                std.feature("time").set("tlist", "range(0, 0.1e-9, 4.0e-9)");
                std.feature("time").set("rtol", "1.0e-3");
                std.feature("time").set("activate", new String[]{"dode", "on", "es", "on", "ec", "off", "cir", "off", "ht", "off"});
                SolverSequence sol = model.sol().create("sol_wh_" + rank);
                sol.study("std_wh_" + rank);
                sol.createAutoSequence("std_wh_" + rank);
                sol.feature("t1").feature().remove("se1");
                sol.feature("t1").create("fc1", "FullyCoupled");
                sol.feature("t1").feature("fc1").set("linsolver", "dDef");
                sol.feature("t1").feature("dDef").set("linsolver", "mumps");
                sol.runAll();

                String dsetTag = "dset_wh_" + rank;
                model.result().dataset().create(dsetTag, "Solution");
                model.result().dataset(dsetTag).set("solution", "sol_wh_" + rank);
                NumericalFeature avPz = model.result().numerical().create("wh_av_" + rank, "AvVolume");
                avPz.selection().set(new int[]{4}); avPz.set("data", dsetTag); avPz.set("expr", "comp1.P_z_dyn");
                wh40[idx] = avPz.computeResult()[0][40][0] * 100.0;
            }

            comp1.variable("var1").set("T_eff", "T");
            model.physics("es").feature("pot_drn_es").active(true);
            model.physics("es").feature("pot_gate").set("V0", "0[V]");

            PrintWriter pw = new PrintWriter(new FileWriter(outDir + "/P002_Graphene_HeatSpreading_2p40V_Check.csv"));
            pw.println("Thermal_Config,Conductance_Rank,State_Label,Write_Amplitude_V,Run_Type,Solve_Time_s,Mesh_Tet,WH_Pz_Avg_uC_cm2,Pre_G_uS,Spike_I_peak_uA,Spike_T_peak_VO2_K,Spike_T_peak_HZO_K,Spike_R_min_kohm,Spike_Sigma_Max_S_m,Collapse_Factor,Switched_MIT,Recovery_4p1ns_R_kohm,Post_V_ch_V,Post_I_d_uA,Post_G_uS,Post_Pz_Avg_uC_cm2,Post_T_max_VO2_4p8ns_K,Max_Wf_Ballast_Residual_mV");

            double[][] postG = new double[2][2];
            for (int idx = 0; idx < 2; idx++) {
                int rank = condRanks[idx];
                model.physics("dode").feature("init1").set("u", "withsol('sol_wh_" + rank + "', comp1.u, setval(t, 4.0e-9))");
                for (int runType = 1; runType >= 0; runType--) {
                    String runLabel = (runType == 1) ? "Pulsed_Spike" : "Matched_Control";
                    model.param().set("is_pulse_run", String.valueOf(runType));

                    String tag = "hcl_L" + rank + "_r" + runType;
                    Study std = model.study().create("std_" + tag);
                    std.create("time", "Transient");
                    std.feature("time").set("tlist", "range(0, 0.025e-9, 5.0e-9)");
                    std.feature("time").set("rtol", "1.0e-3");
                    std.feature("time").set("activate", new String[]{"dode", "on", "es", "on", "ec", "on", "cir", "on", "ht", "on"});
                    SolverSequence sol = model.sol().create("sol_" + tag);
                    sol.study("std_" + tag);
                    sol.createAutoSequence("std_" + tag);
                    sol.feature("t1").feature("se1").feature("ss1").set("segvar", new String[]{"comp1_currents", "comp1_V2", "comp1_ec_term_drn_V0_ode", "comp1_V"});
                    for (String st : sol.feature("t1").feature("se1").feature().tags()) {
                        if (st.equals("ss3")) sol.feature("t1").feature("se1").feature().remove("ss3");
                    }
                    sol.feature("t1").feature("se1").feature("ss1").set("linsolver", "dDef");
                    sol.feature("t1").feature("dDef").set("linsolver", "mumps");
                    sol.feature("t1").set("maxstepconstraintbdf", "const");
                    sol.feature("t1").set("maxstepbdf", "1.0000e-11");

                    long t0 = System.currentTimeMillis();
                    sol.runAll();
                    double sec = (System.currentTimeMillis() - t0) * 1e-3;

                    String dsetTag = "dset_" + tag;
                    model.result().dataset().create(dsetTag, "Solution");
                    model.result().dataset(dsetTag).set("solution", "sol_" + tag);

                    NumericalFeature evV3 = model.result().numerical().create("v3_" + tag, "EvalGlobal");
                    evV3.set("data", dsetTag); evV3.set("expr", new String[]{"cir.v_3"});
                    double[][][] v3A = evV3.computeResult();
                    NumericalFeature evV1 = model.result().numerical().create("v1_" + tag, "EvalGlobal");
                    evV1.set("data", dsetTag); evV1.set("expr", new String[]{"cir.v_1"});
                    double[][][] v1A = evV1.computeResult();
                    NumericalFeature evI = model.result().numerical().create("id_" + tag, "EvalGlobal");
                    evI.set("data", dsetTag); evI.set("expr", new String[]{"abs(ec.I0_1)"});
                    double[][][] iA = evI.computeResult();
                    NumericalFeature maxTv = model.result().numerical().create("tv_" + tag, "MaxVolume");
                    maxTv.set("data", dsetTag); maxTv.selection().set(new int[]{3}); maxTv.set("expr", "T");
                    double[][][] tvA = maxTv.computeResult();
                    NumericalFeature maxTh = model.result().numerical().create("th_" + tag, "MaxVolume");
                    maxTh.set("data", dsetTag); maxTh.selection().set(new int[]{4}); maxTh.set("expr", "T");
                    double[][][] thA = maxTh.computeResult();
                    NumericalFeature maxSig = model.result().numerical().create("sg_" + tag, "MaxVolume");
                    maxSig.set("data", dsetTag); maxSig.selection().set(new int[]{3}); maxSig.set("expr", "comp1.sigma_vo2_active");
                    double[][][] sgA = maxSig.computeResult();
                    NumericalFeature avPz = model.result().numerical().create("pz_" + tag, "AvVolume");
                    avPz.set("data", dsetTag); avPz.selection().set(new int[]{4}); avPz.set("expr", "comp1.P_z_dyn");
                    double[][][] pzA = avPz.computeResult();

                    double iPk = 0, tvPk = 0, thPk = 0, rMin = 1e9, sigMax = 0, maxBal = 0;
                    for (int i = 0; i < v3A[0].length; i++) {
                        double v3 = v3A[0][i][0], v1 = v1A[0][i][0], id = Math.abs(iA[0][i][0]);
                        double bal = Math.abs(v3 - (v1 + 50.0e3 * id)) * 1e3;
                        if (bal > maxBal) maxBal = bal;
                        if (id * 1e6 > iPk) iPk = id * 1e6;
                        if (tvA[0][i][0] > tvPk) tvPk = tvA[0][i][0];
                        if (thA[0][i][0] > thPk) thPk = thA[0][i][0];
                        if (sgA[0][i][0] > sigMax) sigMax = sgA[0][i][0];
                        double r = (id > 1e-6 && v1 > 1e-9) ? (v1 / id) * 1e-3 : 1e9;
                        if (r < rMin) rMin = r;
                    }
                    double gPre = (Math.abs(iA[0][8][0]) / v1A[0][8][0]) * 1e6;
                    double rPre = (v1A[0][8][0] / Math.abs(iA[0][8][0])) * 1e-3;
                    double rRec = (v1A[0][164][0] / Math.abs(iA[0][164][0])) * 1e-3;
                    double vPost = v1A[0][192][0], iPost = Math.abs(iA[0][192][0]);
                    double gPost = (iPost / vPost) * 1e6;
                    double collapse = rPre / rMin;
                    boolean sw = (tvPk >= 344.15 && rMin <= 25.0 && collapse >= 8.0 && sigMax >= 5.0e4);
                    postG[idx][runType] = gPost;

                    pw.printf(Locale.US, "Graphene_HCL_201WmK,%d,%s,%+.2f,%s,%.2f,%d,%+.8f,%.6f,%.6f,%.4f,%.4f,%.6f,%.2f,%.4f,%b,%.4f,%.10f,%.10f,%.10f,%+.8f,%.4f,%.4e%n",
                        rank, labels[idx], vWrites[idx], runLabel, sec, nTet, wh40[idx], gPre, iPk, tvPk, thPk, rMin, sigMax, collapse, sw, rRec, vPost, iPost*1e6, gPost, pzA[0][192][0]*100.0, tvA[0][192][0], maxBal);
                    pw.flush();
                    System.out.printf(Locale.US, "  [HCL L%d %s] %.1fs | PkT=%.2fK Rmin=%.2fk Sw=%b | PostG=%.5f uS | PostPz=%+.4f%n",
                        rank, runLabel, sec, tvPk, rMin, sw, gPost, pzA[0][192][0]*100.0);
                }
            }
            pw.close();
            double ctrlGap = (postG[1][0] - postG[0][0]) * 1e3;
            double pulseGap = (postG[1][1] - postG[0][1]) * 1e3;
            System.out.printf(Locale.US, "\n[P-002 HCL Summary] CtrlGap=%+.4f nS | PulsedGap=%+.4f nS | Narrowing=%+.4f nS%n",
                ctrlGap, pulseGap, ctrlGap - pulseGap);
            ModelUtil.remove("ModelP002Hcl");
            ModelUtil.disconnect();
            System.out.printf(Locale.US, "Completed P-002 HCL Check in %.1f s.%n", (System.currentTimeMillis() - tStart) * 1e-3);
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
    }
}
