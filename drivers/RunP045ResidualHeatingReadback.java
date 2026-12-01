import com.comsol.model.*;
import com.comsol.model.util.*;
import java.io.*;
import java.util.*;

/**
 * RunP045ResidualHeatingReadback
 *
 * Step 5 (P-045 Residual Heating at Readback Sensitivity):
 *   Uses saved 4.800 ns 3D transient solutions from BOTH:
 *     1) manuscript_data/06_reviewer_weaknesses_resolved/EndOfHold_Coupled_Switching_Readback_Model.mph (original baseline)
 *     2) manuscript_data/06_reviewer_weaknesses_resolved/P004_L0L7_Model.mph (P-004 corrected -mu_e*es.Dz/t_vo2)
 *   Keeps saved 4.800 ns polarization P_z_dyn(x,y,z) and temperature T(x,y,z) FIXED,
 *   and repeats the coupled (es + ec + cir) stationary endpoint readback with:
 *     - Const_1000Sm (E_act = 0.00 eV, reference)
 *     - Arrhenius_0p15eV_Tref293 (E_act = 0.15 eV, T_ref = 293.15 K)
 *     - Arrhenius_0p25eV_Tref293 (E_act = 0.25 eV, T_ref = 293.15 K)
 *     - Arrhenius_0p15eV_Tref298 (E_act = 0.15 eV, T_ref = 298.15 K, RunElectrothermalVO2Audit match)
 *   Compares endpoint conductance gap and pulse-induced narrowing against the constant-1000 S/m baseline.
 */
public class RunP045ResidualHeatingReadback {

    private static double evalG(Model m, String tag, String dset, String expr) {
        NumericalFeature nf = m.result().numerical().create(tag, "EvalGlobal");
        nf.set("data", dset);
        nf.set("expr", new String[]{expr});
        double v = nf.computeResult()[0][0][0];
        m.result().numerical().remove(tag);
        return v;
    }

    private static double evalMax3(Model m, String tag, String dset, String expr) {
        NumericalFeature nf = m.result().numerical().create(tag, "MaxVolume");
        nf.selection().set(new int[]{3});
        nf.set("data", dset);
        nf.set("expr", expr);
        double v = nf.computeResult()[0][0][0];
        m.result().numerical().remove(tag);
        return v;
    }

    private static double evalAvg3(Model m, String tag, String dset, String expr) {
        NumericalFeature nf = m.result().numerical().create(tag, "AvVolume");
        nf.selection().set(new int[]{3});
        nf.set("data", dset);
        nf.set("expr", expr);
        double v = nf.computeResult()[0][0][0];
        m.result().numerical().remove(tag);
        return v;
    }

    private static void runModelCheck(PrintWriter pw, PrintWriter pwSum, String mphPath, String modelTag,
                                      int eq4Sign, String[] lvlNames, String[] ctrlSols, String[] pulseSols) throws Exception {
        File f = new File(mphPath);
        if (!f.exists()) {
            System.out.println("SKIP (not found): " + mphPath);
            return;
        }
        System.out.println("\n--------------------------------------------------------------------------");
        System.out.println("P-045 CHECK ON: " + mphPath + " (Eq4_Sign=" + eq4Sign + ")");
        System.out.println("--------------------------------------------------------------------------");

        Model model = ModelUtil.load("M_P045_" + modelTag, mphPath);
        ModelNode comp1 = model.component("comp1");

        model.param().set("V_read", "0.50[V]");
        model.param().set("probe_t", "4.800e-9");
        model.param().set("e_act_p045", "0.0");
        model.param().set("t_ref_p045", "293.15");
        model.param().set("sign_p045", String.valueOf(eq4Sign));

        if (Arrays.asList(comp1.variable().tags()).contains("var_p045")) {
            comp1.variable().remove("var_p045");
        }
        comp1.variable().create("var_p045");
        comp1.variable("var_p045").set("P_z_snap_p045", "withsol('" + ctrlSols[0] + "', comp1.P_z_dyn, setval(t, 4.800e-9))");
        comp1.variable("var_p045").set("T_snap_p045", "withsol('" + ctrlSols[0] + "', T, setval(t, 4.800e-9))");
        comp1.variable("var_p045").set("sigma_ins_T_p045",
            "sigma_vo2_ins * exp(-(e_act_p045 / 8.617333262e-5) * (1.0 / max(250.0, T_snap_p045 / 1[K]) - 1.0 / t_ref_p045))");
        comp1.variable("var_p045").set("sigma_vo2_p045",
            "max(10.0[S/m], sigma_ins_T_p045 + sign_p045 * mu_e * es.Dz / t_vo2) + max(0.0[S/m], sigma_vo2_met - sigma_ins_T_p045) * flc2hs(T_snap_p045 - T_mit, dT_mit)");

        model.physics("es").feature("pot_drn_es").active(true);
        model.physics("es").feature("pot_gate").set("V0", "0[V]");
        model.physics("es").feature("cc_fe").set("Dr", new String[]{"0", "0", "comp1.P_z_snap_p045"});
        model.physics("cir").feature("V1").set("value", "V_read");
        comp1.material("mat_vo2").propertyGroup("def").set("electricconductivity", "comp1.sigma_vo2_p045");

        if (Arrays.asList(model.sol().tags()).contains("sol_p045")) model.sol().remove("sol_p045");
        if (Arrays.asList(model.study().tags()).contains("std_p045")) model.study().remove("std_p045");
        if (Arrays.asList(model.result().dataset().tags()).contains("dset_p045")) model.result().dataset().remove("dset_p045");

        Study std = model.study().create("std_p045");
        std.create("stat", "Stationary");
        std.feature("stat").set("activate", new String[]{"dode", "off", "es", "on", "ec", "on", "cir", "on", "ht", "off"});

        SolverSequence sol = model.sol().create("sol_p045");
        sol.study("std_p045");
        sol.createAutoSequence("std_p045");
        sol.feature("s1").feature("se1").feature("ss1").set("segvar", new String[]{"comp1_currents", "comp1_V2", "comp1_ec_term_drn_V0_ode", "comp1_V"});
        for (String st : sol.feature("s1").feature("se1").feature().tags()) {
            if (!st.equals("ss1") && st.startsWith("ss")) sol.feature("s1").feature("se1").feature().remove(st);
        }
        sol.feature("s1").feature("se1").feature("ss1").set("linsolver", "dDef");
        sol.feature("s1").feature("dDef").set("linsolver", "mumps");

        model.result().dataset().create("dset_p045", "Solution");
        model.result().dataset("dset_p045").set("solution", "sol_p045");

        String[] condTags = new String[]{"Const_1000Sm", "Arrhenius_0p15eV_Tref293", "Arrhenius_0p25eV_Tref293", "Arrhenius_0p15eV_Tref298"};
        double[] eActs = new double[]{0.00, 0.15, 0.25, 0.15};
        double[] tRefs = new double[]{293.15, 293.15, 293.15, 298.15};

        double baseCtrlGap = 0, basePulseGap = 0, baseNarrow = 0;

        for (int c = 0; c < condTags.length; c++) {
            model.param().set("e_act_p045", String.format(Locale.US, "%.4f", eActs[c]));
            model.param().set("t_ref_p045", String.format(Locale.US, "%.2f", tRefs[c]));

            double[][] gMat = new double[2][2]; // [lvl 0..1][run 0=ctrl, 1=pulse]
            for (int lv = 0; lv < 2; lv++) {
                String[] sols = new String[]{ctrlSols[lv], pulseSols[lv]};
                String[] rNames = new String[]{"Matched_Control", "Pulsed_Spike"};
                for (int r = 0; r < 2; r++) {
                    comp1.variable("var_p045").set("P_z_snap_p045", "withsol('" + sols[r] + "', comp1.P_z_dyn, setval(t, 4.800e-9))");
                    comp1.variable("var_p045").set("T_snap_p045", "withsol('" + sols[r] + "', T, setval(t, 4.800e-9))");
                    sol.runAll();

                    double v3 = evalG(model, "p45_v3", "dset_p045", "cir.v_3");
                    double v1 = evalG(model, "p45_v1", "dset_p045", "cir.v_1");
                    double id = evalG(model, "p45_id", "dset_p045", "abs(ec.I0_1)");
                    double g_uS = (id / v1) * 1e6;
                    double bal_mV = Math.abs(v3 - (v1 + 50.0e3 * id)) * 1e3;
                    double tMax = evalMax3(model, "p45_tmax", "dset_p045", "comp1.T_snap_p045");
                    double tAvg = evalAvg3(model, "p45_tavg", "dset_p045", "comp1.T_snap_p045");
                    double sigInsAvg = evalAvg3(model, "p45_sins", "dset_p045", "comp1.sigma_ins_T_p045");
                    double sigActAvg = evalAvg3(model, "p45_sact", "dset_p045", "comp1.sigma_vo2_p045");

                    gMat[lv][r] = g_uS;
                    pw.printf(Locale.US, "%s,%s,%.2f,%.2f,%s,%s,%s,%.10f,%.10f,%.10f,%.8f,%.4f,%.4f,%.6f,%.6f,%.4e%n",
                        modelTag, condTags[c], eActs[c], tRefs[c], lvlNames[lv], rNames[r], sols[r],
                        v1, id * 1e6, g_uS, g_uS * 1e3, tMax, tAvg, sigInsAvg, sigActAvg, bal_mV);
                }
            }

            // Positive endpoint gap (L_high - L_low in physical conductance ordering)
            double ctrlGap = (gMat[1][0] - gMat[0][0]) * 1e3;
            double pulseGap = (gMat[1][1] - gMat[0][1]) * 1e3;
            double narrow = ctrlGap - pulseGap;
            double narrowPct = (narrow / ctrlGap) * 100.0;
            if (c == 0) {
                baseCtrlGap = ctrlGap;
                basePulseGap = pulseGap;
                baseNarrow = narrow;
            }
            double dPulseGap = pulseGap - basePulseGap;
            double dNarrow = narrow - baseNarrow;

            pwSum.printf(Locale.US, "%s,%s,%.2f,%.2f,%.6f,%.6f,%.6f,%.3f,%+.6f,%+.6f,%+.4f%%,%+.4f%%%n",
                modelTag, condTags[c], eActs[c], tRefs[c],
                ctrlGap, pulseGap, narrow, narrowPct, dPulseGap, dNarrow,
                (dPulseGap / basePulseGap) * 100.0, (dNarrow / baseNarrow) * 100.0);

            System.out.printf(Locale.US,
                "  [%s] CtrlGap=%+.4f nS | PulsedGap=%+.4f nS (d=%+.4f nS) | Narrow=%+.4f nS (%.2f%%, d=%+.4f nS)%n",
                condTags[c], ctrlGap, pulseGap, dPulseGap, narrow, narrowPct, dNarrow);
        }

        ModelUtil.remove("M_P045_" + modelTag);
    }

    public static void main(String[] args) {
        String outDir = "manuscript_data/06_reviewer_weaknesses_resolved";
        new File(outDir).mkdirs();
        try {
            ModelUtil.initStandalone(false);
            PrintWriter pw = new PrintWriter(new FileWriter(outDir + "/P045_Residual_Heating_Readback_Detail.csv"));
            pw.println("Model_Basis,Condition_Tag,E_act_eV,T_ref_K,Endpoint_Label,Run_Type,Source_Sol,V_ch_V,I_d_uA,G_uS,G_nS,T_snap_max_VO2_K,T_snap_avg_VO2_K,sigma_ins_T_avg_S_m,sigma_vo2_eff_avg_S_m,Ballast_Residual_mV");

            PrintWriter pwSum = new PrintWriter(new FileWriter(outDir + "/P045_Residual_Heating_Readback_Summary.csv"));
            pwSum.println("Model_Basis,Condition_Tag,E_act_eV,T_ref_K,Ctrl_Endpoint_Gap_nS,Pulsed_Endpoint_Gap_nS,Pulse_Narrowing_nS,Pulse_Narrowing_Pct,Delta_PulsedGap_vs_Const_nS,Delta_Narrowing_vs_Const_nS,Rel_Delta_PulsedGap_Pct,Rel_Delta_Narrowing_Pct");

            // 1. Original EndOfHold baseline (sign = +1; Low = sol_eoh_L0 [+1.80V], High = sol_eoh_L7 [-1.80V])
            runModelCheck(
                pw, pwSum,
                outDir + "/EndOfHold_Coupled_Switching_Readback_Model.mph",
                "Original_EndOfHold_PosDz",
                +1,
                new String[]{"Old_L0_Vwrite_+1.80V", "Old_L7_Vwrite_-1.80V"},
                new String[]{"sol_eoh_L0_r0", "sol_eoh_L7_r0"},
                new String[]{"sol_eoh_L0_r1", "sol_eoh_L7_r1"}
            );

            // 2. P-004 corrected baseline (sign = -1; Low = L0 LCS [-1.80V], High = L7 HCS [+1.80V])
            runModelCheck(
                pw, pwSum,
                outDir + "/P004_L0L7_Model.mph",
                "P004_Fixed_NegDz",
                -1,
                new String[]{"P004_L0_LCS_-1.80V", "P004_L7_HCS_+1.80V"},
                new String[]{"sol_p004_L0_r0", "sol_p004_L7_r0"},
                new String[]{"sol_p004_L0_r1", "sol_p004_L7_r1"}
            );

            pw.close();
            pwSum.close();
            System.out.println("\nSaved P-045 sensitivity CSVs cleanly.");
            ModelUtil.disconnect();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
    }
}
