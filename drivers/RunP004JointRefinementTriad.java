import com.comsol.model.*;
import com.comsol.model.util.*;
import java.io.*;
import java.util.*;

/**
 * RunP004JointRefinementTriad
 *
 * Step 4B (P-004 Joint Space-Time Refinement on Corrected Endpoints & Tightest Edge):
 *   Uses exact Fine 1 spatial mesh (37,897 tets) + dt_max = 5.0 ps + rtol = 3.0e-4 +
 *   5 ps uniform output sampling (range(0, 0.005e-9, 5.0e-9)) under corrected
 *   delta_sigma_carrier = -mu_e * es.Dz / t_vo2 for:
 *     - L0_Full_LCS_Depletion (-1.80 V)
 *     - L6_Strong_HCS_Accum   (+1.55 V)
 *     - L7_Full_HCS_Accum     (+1.80 V)
 *   covering both Pulsed_Spike (2.40 V) and Matched_Control (0.00 V), plus coupled
 *   stationary withsol readbacks at Pre (0.200 ns) and Post (4.800 ns).
 */
public class RunP004JointRefinementTriad {

    public static void main(String[] args) {
        long tStart = System.currentTimeMillis();
        System.out.println("==========================================================================");
        System.out.println("COMSOL 6.3: P-004 JOINT SPACE-TIME REFINEMENT (Fine 1 + 5.0 ps + rtol=3e-4)");
        System.out.println("  Levels: L0 (-1.80 V), L6 (+1.55 V), L7 (+1.80 V)");
        System.out.println("==========================================================================");

        String outDir = "manuscript_data/06_reviewer_weaknesses_resolved";
        new File(outDir).mkdirs();

        try {
            ModelUtil.initStandalone(false);
            Model model = ModelUtil.load(
                "ModelP004Joint",
                "COMSOL_Phase_IV_Physical_Validation/01_geometry/Geometry_Audited.mph"
            );
            ModelNode comp1 = model.component("comp1");

            for (String tag : model.physics().tags()) model.physics().remove(tag);
            for (String tag : model.study().tags()) model.study().remove(tag);
            for (String tag : model.sol().tags()) model.sol().remove(tag);
            for (String tag : comp1.material().tags()) comp1.material().remove(tag);
            for (String tag : model.variable().tags()) model.variable().remove(tag);
            for (String tag : comp1.variable().tags()) comp1.variable().remove(tag);

            // Baseline parameters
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

            // Exact Fine 1 targeted mesh (37,897 tets)
            model.selection().create("sel_drn_edges_j", "Box");
            model.selection("sel_drn_edges_j").set("entitydim", 1);
            model.selection("sel_drn_edges_j").set("xmin", "49.9");
            model.selection("sel_drn_edges_j").set("xmax", "50.1");
            model.selection("sel_drn_edges_j").set("ymin", "-0.1");
            model.selection("sel_drn_edges_j").set("ymax", "50.1");
            model.selection("sel_drn_edges_j").set("zmin", "-0.1");
            model.selection("sel_drn_edges_j").set("zmax", "10.1");
            model.selection("sel_drn_edges_j").set("condition", "inside");

            MeshSequence m = model.mesh("mesh1");
            for (String ftag : m.feature().tags()) {
                if (!ftag.equals("size")) m.feature().remove(ftag);
            }
            m.automatic(false);
            m.feature("size").set("hauto", 4);

            m.create("sz_dom", "Size");
            m.feature("sz_dom").selection().geom("geom1", 3);
            m.feature("sz_dom").selection().set(new int[]{3, 4});
            m.feature("sz_dom").set("custom", "on");
            m.feature("sz_dom").set("hmaxactive", true);
            m.feature("sz_dom").set("hmax", "4.0");
            m.feature("sz_dom").set("hgradactive", true);
            m.feature("sz_dom").set("hgrad", 1.3);

            m.create("sz_drn_dom", "Size");
            m.feature("sz_drn_dom").selection().geom("geom1", 3);
            m.feature("sz_drn_dom").selection().set(new int[]{6});
            m.feature("sz_drn_dom").set("custom", "on");
            m.feature("sz_drn_dom").set("hmaxactive", true);
            m.feature("sz_drn_dom").set("hmax", "5.0");

            m.create("sz_ifc", "Size");
            m.feature("sz_ifc").selection().geom("geom1", 2);
            m.feature("sz_ifc").selection().set(new int[]{13, 16, 19, 24});
            m.feature("sz_ifc").set("custom", "on");
            m.feature("sz_ifc").set("hmaxactive", true);
            m.feature("sz_ifc").set("hmax", "3.0");

            m.create("sz_drn_edg", "Size");
            m.feature("sz_drn_edg").selection().named("sel_drn_edges_j");
            m.feature("sz_drn_edg").set("custom", "on");
            m.feature("sz_drn_edg").set("hmaxactive", true);
            m.feature("sz_drn_edg").set("hmax", "1.8");

            m.create("ft_ref", "FreeTet");
            m.run();

            int nTet = m.getNumElem("tet");
            int nTri = m.getNumElem("tri");
            int nEdg = m.getNumElem("edg");
            System.out.printf(Locale.US, "Fine 1 Mesh Built: tet=%d, bnd_tri=%d, edge=%d%n%n", nTet, nTri, nEdg);

            int[] ranks = new int[]{0, 6, 7};
            double[] vWrites = new double[]{-1.80, +1.55, +1.80};
            String[] labels = new String[]{"L0_Full_LCS_Depletion", "L6_Strong_HCS_Accum", "L7_Full_HCS_Accum"};

            model.physics("es").feature("pot_drn_es").active(false);
            model.physics("es").feature("pot_gate").set("V0", "comp1.V_gate");
            model.physics("dode").feature("init1").set("u", "0");

            double[] wh40 = new double[3];
            for (int idx = 0; idx < 3; idx++) {
                int rank = ranks[idx];
                model.param().set("V_write", String.format(Locale.US, "%.2f[V]", vWrites[idx]));
                Study std = model.study().create("std_wh_" + rank);
                std.create("time", "Transient");
                std.feature("time").set("tlist", "range(0, 0.1e-9, 4.0e-9)");
                std.feature("time").set("rtol", "3.0e-4");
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
                System.out.printf(Locale.US, "  Fine1 WH L%d (%+5.2fV): Pz=%.5f uC/cm2%n", rank, vWrites[idx], wh40[idx]);
            }

            comp1.variable("var1").set("T_eff", "T");
            model.physics("es").feature("pot_drn_es").active(true);
            model.physics("es").feature("pot_gate").set("V0", "0[V]");

            PrintWriter pw = new PrintWriter(new FileWriter(outDir + "/P004_JointRefinement_Fine1_5ps_Results.csv"));
            pw.println("Mesh_Tet,Boundary_Tri,Edge_Elem,dt_cap_ps,Solver_rtol,Conductance_Rank,State_Label,Write_Amplitude_V,Run_Type,Solve_Time_s," +
                "WH_Pz_Avg_uC_cm2,Handoff_Diff_uC_cm2,Pre_G_uS,Spike_I_peak_uA,Spike_T_peak_VO2_K,Spike_T_avg_at_Peak_K,Spike_T_peak_HZO_K,Spike_R_min_kohm,Collapse_Factor,Switched_MIT," +
                "Recovery_4p1ns_R_kohm,Post_V_ch_V,Post_I_d_uA,Post_G_uS,Post_Ballast_Residual_mV,Max_Wf_Ballast_Residual_mV,Post_Pz_Avg_uC_cm2,Delta_Pz_uC_cm2,Delta_G_uS,MaxStepBDF_s");

            double[][] postG = new double[3][2];
            double[] preG = new double[3];

            for (int idx = 0; idx < 3; idx++) {
                int rank = ranks[idx];
                model.physics("dode").feature("init1").set("u", "withsol('sol_wh_" + rank + "', comp1.u, setval(t, 4.0e-9))");
                for (int runType = 1; runType >= 0; runType--) {
                    String runLabel = (runType == 1) ? "Pulsed_Spike" : "Matched_Control";
                    model.param().set("is_pulse_run", String.valueOf(runType));

                    String tag = "jnt_L" + rank + "_r" + runType;
                    Study std = model.study().create("std_" + tag);
                    std.create("time", "Transient");
                    std.feature("time").set("tlist", "range(0, 0.005e-9, 5.0e-9)");
                    std.feature("time").set("rtol", "3.0e-4");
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
                    sol.feature("t1").set("maxstepbdf", "5.0000e-12");

                    long t0 = System.currentTimeMillis();
                    System.out.printf(Locale.US, "  Solving Fine1/5ps L%d (%s) | %s...%n", rank, labels[idx], runLabel);
                    sol.runAll();
                    double sec = (System.currentTimeMillis() - t0) * 1e-3;
                    String capVal = sol.feature("t1").getString("maxstepbdf");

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
                    NumericalFeature avgTv = model.result().numerical().create("tva_" + tag, "AvVolume");
                    avgTv.set("data", dsetTag); avgTv.selection().set(new int[]{3}); avgTv.set("expr", "T");
                    double[][][] tvaA = avgTv.computeResult();
                    NumericalFeature maxTh = model.result().numerical().create("th_" + tag, "MaxVolume");
                    maxTh.set("data", dsetTag); maxTh.selection().set(new int[]{4}); maxTh.set("expr", "T");
                    double[][][] thA = maxTh.computeResult();
                    NumericalFeature maxSig = model.result().numerical().create("sg_" + tag, "MaxVolume");
                    maxSig.set("data", dsetTag); maxSig.selection().set(new int[]{3}); maxSig.set("expr", "comp1.sigma_vo2_active");
                    double[][][] sgA = maxSig.computeResult();
                    NumericalFeature avPz = model.result().numerical().create("pz_" + tag, "AvVolume");
                    avPz.set("data", dsetTag); avPz.selection().set(new int[]{4}); avPz.set("expr", "comp1.P_z_dyn");
                    double[][][] pzA = avPz.computeResult();

                    double iPk = 0, tvPk = 0, tvaPk = 0, thPk = 0, rMin = 1e9, sigMax = 0, maxBal = 0;
                    for (int i = 0; i < v3A[0].length; i++) {
                        double v3 = v3A[0][i][0], v1 = v1A[0][i][0], id = Math.abs(iA[0][i][0]);
                        double bal = Math.abs(v3 - (v1 + 50.0e3 * id)) * 1e3;
                        if (bal > maxBal) maxBal = bal;
                        if (id * 1e6 > iPk) iPk = id * 1e6;
                        if (tvA[0][i][0] > tvPk) { tvPk = tvA[0][i][0]; tvaPk = tvaA[0][i][0]; }
                        if (thA[0][i][0] > thPk) thPk = thA[0][i][0];
                        if (sgA[0][i][0] > sigMax) sigMax = sgA[0][i][0];
                        double r = (id > 1e-6 && v1 > 1e-9) ? (v1 / id) * 1e-3 : 1e9;
                        if (r < rMin) rMin = r;
                    }
                    // 5 ps grid: Pre 0.200ns=40, Rec 4.100ns=820, Post 4.800ns=960
                    int iPre = 40, iRec = 820, iPost = 960;
                    double gPre = (Math.abs(iA[0][iPre][0]) / v1A[0][iPre][0]) * 1e6;
                    double rPre = (v1A[0][iPre][0] / Math.abs(iA[0][iPre][0])) * 1e-3;
                    double rRec = (v1A[0][iRec][0] / Math.abs(iA[0][iRec][0])) * 1e-3;
                    double vPost = v1A[0][iPost][0], iPostV = Math.abs(iA[0][iPost][0]);
                    double gPost = (iPostV / vPost) * 1e6;
                    double balPost = Math.abs(v3A[0][iPost][0] - (vPost + 50.0e3 * iPostV)) * 1e3;
                    double collapse = rPre / rMin;
                    boolean sw = (tvPk >= 344.15 && rMin <= 25.0 && collapse >= 8.0 && sigMax >= 5.0e4);
                    double pzT0 = pzA[0][0][0] * 100.0;
                    double pzEnd = pzA[0][iPost][0] * 100.0;

                    preG[idx] = gPre;
                    postG[idx][runType] = gPost;

                    pw.printf(Locale.US, "%d,%d,%d,5.0,3.0e-4,%d,%s,%+.2f,%s,%.2f,%+.12e,%+.6e,%.12f,%.6f,%.4f,%.4f,%.4f,%.6f,%.4f,%b,%.4f,%.16e,%.16e,%.16e,%.6e,%.6e,%+.12e,%+.12e,%+.12e,%s%n",
                        nTet, nTri, nEdg, rank, labels[idx], vWrites[idx], runLabel, sec, wh40[idx], pzT0 - wh40[idx],
                        gPre, iPk, tvPk, tvaPk, thPk, rMin, collapse, sw, rRec, vPost, iPostV*1e6, gPost, balPost, maxBal, pzEnd, pzEnd - pzT0, gPost - gPre, capVal);
                    pw.flush();
                    System.out.printf(Locale.US, "    Done %.1fs | Sw=%b PkT=%.2fK (Avg=%.2fK) | PreG=%.5f -> PostG=%.5f uS%n",
                        sec, sw, tvPk, tvaPk, gPre, gPost);
                }
            }
            pw.close();

            double ctrlL6L7 = (postG[2][0] - postG[1][0]) * 1e3;
            double pulseL6L7 = (postG[2][1] - postG[1][1]) * 1e3;
            double ctrlEndGap = (postG[2][0] - postG[0][0]) * 1e3;
            double pulseEndGap = (postG[2][1] - postG[0][1]) * 1e3;
            System.out.println("\n==========================================================================");
            System.out.printf(Locale.US, "P-004 FINE 1 / 5 ps TRIAD SUMMARY:%n");
            System.out.printf(Locale.US, "  L6-L7 (+1.55 vs +1.80 V): Ctrl=%+.4f nS | Pulsed=%+.4f nS%n", ctrlL6L7, pulseL6L7);
            System.out.printf(Locale.US, "  L0-L7 Endpoint Gap      : Ctrl=%+.4f nS | Pulsed=%+.4f nS | Narrowing=%+.4f nS%n",
                ctrlEndGap, pulseEndGap, ctrlEndGap - pulseEndGap);
            System.out.println("==========================================================================");

            ModelUtil.remove("ModelP004Joint");
            ModelUtil.disconnect();
            System.out.printf(Locale.US, "Completed Fine1/5ps Triad in %.1f s.%n", (System.currentTimeMillis() - tStart) * 1e-3);
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
    }
}
