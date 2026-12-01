import com.comsol.model.*;
import com.comsol.model.util.*;
import java.io.*;
import java.util.*;

/**
 * RunP004SignAuditAndStationaryReads
 *
 * Step 1 (P-004 Forensic Trace):
 *   Audits saved models:
 *     - COMSOL_Physical_Closure/TestPathB_SignedModulation_ModelPathB_Signed.mph
 *     - manuscript_data/06_reviewer_weaknesses_resolved/EndOfHold_Coupled_Switching_Readback_Model.mph
 *   Traces Boundary 16 unit normal, up(es.Dz), down(es.Dz), sigma_gr,
 *   domain-averaged (VO2 & HZO) Ez, Dz, P_z_dyn, V_es, V_ec, delta_sigma_carrier,
 *   and vertical CutLine3D profiles across VO2 (z = 0.2..4.8 nm) and HZO (z = 5.2..9.8 nm).
 *
 * Step 2 (P-004 Stationary Endpoint Reads):
 *   Solves fresh write-hold states (dode+es, t = 0..4.0 ns) on Geometry_Audited.mph
 *   and reruns stationary endpoint electrical reads under BOTH:
 *     - Old Eq. 4 sign:  delta_sigma_carrier = +mu_e * es.Dz / t_vo2
 *     - P-004 fixed:     delta_sigma_carrier = -mu_e * es.Dz / t_vo2
 *   across:
 *     (a) TestPathB direct-drain ec reads (V_write = +-3.0 V & +-1.8 V, pot_drn_es OFF & ON)
 *     (b) Coupled es+ec+cir stationary reads (V_src = 0.50 V, R_load = 50 kohm) for all 8 levels
 */
public class RunP004SignAuditAndStationaryReads {

    private static double evalSafeGlobal(Model m, String tag, String dset, int solnum, String expr) {
        try {
            NumericalFeature nf = m.result().numerical().create(tag, "EvalGlobal");
            nf.set("data", dset);
            nf.set("solnum", String.valueOf(solnum));
            nf.set("expr", new String[]{expr});
            double val = nf.computeResult()[0][0][0];
            m.result().numerical().remove(tag);
            return val;
        } catch (Throwable t) {
            try { m.result().numerical().remove(tag); } catch (Throwable ignored) {}
            return Double.NaN;
        }
    }

    private static double evalSurfaceAvg(Model m, String tag, String dset, int solnum, int bnd, String expr) {
        NumericalFeature nf = m.result().numerical().create(tag, "AvSurface");
        nf.selection().set(new int[]{bnd});
        nf.set("data", dset);
        nf.set("solnum", String.valueOf(solnum));
        nf.set("expr", expr);
        double val = nf.computeResult()[0][0][0];
        m.result().numerical().remove(tag);
        return val;
    }

    private static double evalSurfaceInt(Model m, String tag, String dset, int solnum, int bnd, String expr) {
        NumericalFeature nf = m.result().numerical().create(tag, "IntSurface");
        nf.selection().set(new int[]{bnd});
        nf.set("data", dset);
        nf.set("solnum", String.valueOf(solnum));
        nf.set("expr", expr);
        double val = nf.computeResult()[0][0][0];
        m.result().numerical().remove(tag);
        return val;
    }

    private static double evalVolAvg(Model m, String tag, String dset, int solnum, int dom, String expr) {
        NumericalFeature nf = m.result().numerical().create(tag, "AvVolume");
        nf.selection().set(new int[]{dom});
        nf.set("data", dset);
        nf.set("solnum", String.valueOf(solnum));
        nf.set("expr", expr);
        double val = nf.computeResult()[0][0][0];
        m.result().numerical().remove(tag);
        return val;
    }

    private static void writeCutline(PrintWriter pwCut, Model m, String modelLabel, String branchLabel,
                                     String dset, int solnum, boolean isTransient, String layerTag, double z1Nm, double z2Nm, boolean hasEc) {
        String clTag = "cl_p004_" + Math.abs((modelLabel + branchLabel + dset + layerTag + solnum).hashCode());
        String exTag = "ex_p004_" + Math.abs((modelLabel + branchLabel + dset + layerTag + solnum).hashCode());
        String tmpFile = "manuscript_data/06_reviewer_weaknesses_resolved/tmp_cutline_p004.csv";
        try { m.result().export().remove(exTag); } catch (Throwable ignored) {}
        try { m.result().dataset().remove(clTag); } catch (Throwable ignored) {}

        m.result().dataset().create(clTag, "CutLine3D");
        m.result().dataset(clTag).set("data", dset);
        m.result().dataset(clTag).set("genpoints", new String[][]{
            {"25", "25", String.format(Locale.US, "%.4f", z1Nm)},
            {"25", "25", String.format(Locale.US, "%.4f", z2Nm)}
        });

        m.result().export().create(exTag, "Data");
        m.result().export(exTag).set("data", clTag);
        if (isTransient) {
            m.result().export(exTag).set("solnum", new String[]{String.valueOf(solnum)});
        }
        String[] exprs = hasEc
            ? new String[]{"z", "V", "es.Ez", "es.Dz", "comp1.P_z_dyn", "V2", "comp1.delta_sigma_carrier", "comp1.sigma_vo2_active"}
            : new String[]{"z", "V", "es.Ez", "es.Dz", "comp1.P_z_dyn"};
        m.result().export(exTag).set("expr", exprs);
        m.result().export(exTag).set("filename", tmpFile);
        m.result().export(exTag).run();

        List<double[]> rows = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(tmpFile))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("%")) continue;
                String[] tok = line.split(",");
                // x, y, z, z_nm, V, Ez, Dz, Pz, [V2, dSig, sAct]
                double zNm = Double.parseDouble(tok[3]);
                double ves = Double.parseDouble(tok[4]);
                double ez = Double.parseDouble(tok[5]);
                double dz = Double.parseDouble(tok[6]);
                double pz = Double.parseDouble(tok[7]) * 100.0;
                double vec = hasEc ? Double.parseDouble(tok[8]) : Double.NaN;
                double dsig = hasEc ? Double.parseDouble(tok[9]) : Double.NaN;
                double sact = hasEc ? Double.parseDouble(tok[10]) : Double.NaN;
                rows.add(new double[]{zNm, ves, ez, dz, pz, vec, dsig, sact});
            }
        } catch (IOException ioe) {
            throw new RuntimeException(ioe);
        }
        rows.sort(Comparator.comparingDouble(a -> a[0]));
        for (double[] r : rows) {
            pwCut.printf(Locale.US, "%s,%s,%s,%d,%s,%.4f,%.8f,%.6e,%.8e,%.6f,%.8f,%.6f,%.6f%n",
                modelLabel, branchLabel, dset, solnum, layerTag, r[0], r[1], r[2], r[3], r[4], r[5], r[6], r[7]);
        }
        m.result().export().remove(exTag);
        m.result().dataset().remove(clTag);
    }

    private static void auditRecord(PrintWriter pw, PrintWriter pwCut, Model m, String modelLabel, String branchLabel,
                                    String dset, int solnum, boolean isTransient, String stageLabel, boolean hasEc, boolean hasCir) {
        double nx16 = evalSurfaceAvg(m, "nx16", dset, solnum, 16, "es.nx");
        double ny16 = evalSurfaceAvg(m, "ny16", dset, solnum, 16, "es.ny");
        double nz16 = evalSurfaceAvg(m, "nz16", dset, solnum, 16, "es.nz");
        double upDz16 = evalSurfaceAvg(m, "updz", dset, solnum, 16, "up(es.Dz)");
        double dnDz16 = evalSurfaceAvg(m, "dndz", dset, solnum, 16, "down(es.Dz)");
        double jmpDz16 = evalSurfaceAvg(m, "jmpdz", dset, solnum, 16, "up(es.Dz) - down(es.Dz)");
        double sgr16 = evalSurfaceAvg(m, "sgr16", dset, solnum, 16, "comp1.sigma_gr");
        double res16 = evalSurfaceAvg(m, "res16", dset, solnum, 16, "(up(es.Dz) - down(es.Dz)) - comp1.sigma_gr");
        double v16_es = evalSurfaceAvg(m, "v16es", dset, solnum, 16, "V");

        double pz4 = evalVolAvg(m, "pz4", dset, solnum, 4, "comp1.P_z_dyn") * 100.0;
        double ez4 = evalVolAvg(m, "ez4", dset, solnum, 4, "es.Ez");
        double dz4 = evalVolAvg(m, "dz4", dset, solnum, 4, "es.Dz");

        double v3_es = evalVolAvg(m, "v3es", dset, solnum, 3, "V");
        double ez3 = evalVolAvg(m, "ez3", dset, solnum, 3, "es.Ez");
        double dz3 = evalVolAvg(m, "dz3", dset, solnum, 3, "es.Dz");

        double v3_ec = hasEc ? evalVolAvg(m, "v3ec", dset, solnum, 3, "V2") : Double.NaN;
        double dSig3 = evalVolAvg(m, "ds3", dset, solnum, 3, "comp1.delta_sigma_carrier");
        double sAct3 = evalVolAvg(m, "sa3", dset, solnum, 3, "comp1.sigma_vo2_active");

        double vDrnEc = hasEc ? evalSurfaceAvg(m, "vdrn", dset, solnum, 24, "V2") : Double.NaN;
        double iDrn = Double.NaN;
        double vSrc = Double.NaN;
        double vCh = Double.NaN;
        if (hasEc) {
            double iTerm = evalSafeGlobal(m, "icg", dset, solnum, "abs(ec.I0_1)");
            iDrn = !Double.isNaN(iTerm) ? iTerm : evalSurfaceInt(m, "idnj", dset, solnum, 24, "abs(ec.Jx*ec.nx + ec.Jy*ec.ny + ec.Jz*ec.nz)");
            if (hasCir) {
                vSrc = evalSafeGlobal(m, "v3g", dset, solnum, "cir.v_3");
                vCh = evalSafeGlobal(m, "v1g", dset, solnum, "cir.v_1");
            } else {
                vCh = vDrnEc;
            }
        }
        double g_uS = (hasEc && !Double.isNaN(iDrn) && !Double.isNaN(vCh) && Math.abs(vCh) > 1e-12)
                      ? (iDrn / vCh) * 1e6 : Double.NaN;

        pw.printf(Locale.US,
            "%s,%s,%s,%d,%s,%.4f,%.4f,%.4f,%.8e,%.8e,%.8e,%.8e,%.4e,%.6f,%.6f,%.6e,%.8e,%.6f,%.6f,%.6e,%.8e,%.6f,%.6f,%.6f,%.6e,%.6f,%.6f,%.6f%n",
            modelLabel, branchLabel, dset, solnum, stageLabel,
            nx16, ny16, nz16, upDz16, dnDz16, jmpDz16, sgr16, res16, v16_es,
            pz4, ez4, dz4,
            v3_es, ez3, dz3, v3_ec, dSig3, sAct3, vDrnEc, iDrn, vSrc, vCh, g_uS);

        System.out.printf(Locale.US,
            "  [%s | %s | %s s%d] n=(%.2f,%.2f,%.2f) B16: upDz=%+.4e dnDz=%+.4e sgr=%+.4e | HZO Pz=%+.4f uC/cm2 | VO2 V_es=%+.5f Dz=%+.4e dSig=%+.4f sig=%.3f | I_d=%.4e G=%.5f uS%n",
            modelLabel, branchLabel, stageLabel, solnum, nx16, ny16, nz16, upDz16, dnDz16, sgr16,
            pz4, v3_es, dz3, dSig3, sAct3, iDrn, g_uS);

        writeCutline(pwCut, m, modelLabel, branchLabel + "_" + stageLabel, dset, solnum, isTransient, "VO2", 0.2, 4.8, hasEc);
        writeCutline(pwCut, m, modelLabel, branchLabel + "_" + stageLabel, dset, solnum, isTransient, "HZO", 5.2, 9.8, hasEc);
    }

    public static void main(String[] args) {
        String outDir = "manuscript_data/06_reviewer_weaknesses_resolved";
        new File(outDir).mkdirs();

        try {
            ModelUtil.initStandalone(false);

            // =========================================================================
            // PART 1: FORENSIC TRACE OF SAVED MODELS (TestPathB & EndOfHold)
            // =========================================================================
            System.out.println("==========================================================================");
            System.out.println("PART 1: P-004 SIGN TRACE AUDIT ON SAVED .MPH SOLUTIONS");
            System.out.println("==========================================================================");

            PrintWriter pwAudit = new PrintWriter(new FileWriter(outDir + "/P004_Carrier_Sign_Trace_Audit.csv"));
            pwAudit.println("Model,Branch,Dataset,Solnum,Stage,B16_nx,B16_ny,B16_nz,B16_up_Dz_C_m2,B16_down_Dz_C_m2,B16_Jump_Dz_C_m2,B16_sigma_gr_C_m2,B16_Gauss_Res_C_m2,B16_V_es_V,HZO_Pz_uC_cm2,HZO_Ez_V_m,HZO_Dz_C_m2,VO2_V_es_V,VO2_Ez_V_m,VO2_Dz_C_m2,VO2_V_ec_V,delta_sigma_carrier_S_m,sigma_vo2_active_S_m,Drn_V_ec_V,I_d_A,V_src_V,V_ch_V,G_uS");

            PrintWriter pwCut = new PrintWriter(new FileWriter(outDir + "/P004_Vertical_Cutline_Trace.csv"));
            pwCut.println("Model,State,Dataset,Solnum,Layer,z_nm,V_es_V,es_Ez_V_m,es_Dz_C_m2,Pz_dyn_uC_cm2,V_ec_V,delta_sigma_carrier_S_m,sigma_vo2_active_S_m");

            // 1A. TestPathB_SignedModulation_ModelPathB_Signed.mph
            Model mTB = ModelUtil.load("M_TB", "COMSOL_Physical_Closure/TestPathB_SignedModulation_ModelPathB_Signed.mph");
            System.out.println("TestPathB ec features: " + Arrays.toString(mTB.physics("ec").feature().tags()));
            System.out.println("TestPathB es features: " + Arrays.toString(mTB.physics("es").feature().tags()));
            double vDrnTB0 = evalSurfaceAvg(mTB, "tbv0", "dset_read_0", 1, 24, "V2");
            double vDrnTB1 = evalSurfaceAvg(mTB, "tbv1", "dset_read_1", 1, 24, "V2");
            System.out.printf(Locale.US, "TestPathB Drain B24 V2: Branch0=%.6f V, Branch1=%.6f V%n", vDrnTB0, vDrnTB1);

            auditRecord(pwAudit, pwCut, mTB, "TestPathB", "B0_Vgate_-3.0V", "dset_wh_0", 81, true, "WH_4.0ns", false, false);
            auditRecord(pwAudit, pwCut, mTB, "TestPathB", "B0_Vgate_-3.0V", "dset_read_0", 1, false, "StatRead", true, false);
            auditRecord(pwAudit, pwCut, mTB, "TestPathB", "B1_Vgate_+3.0V", "dset_wh_1", 81, true, "WH_4.0ns", false, false);
            auditRecord(pwAudit, pwCut, mTB, "TestPathB", "B1_Vgate_+3.0V", "dset_read_1", 1, false, "StatRead", true, false);
            ModelUtil.remove("M_TB");

            // 1B. EndOfHold_Coupled_Switching_Readback_Model.mph
            Model mEOH = ModelUtil.load("M_EOH", outDir + "/EndOfHold_Coupled_Switching_Readback_Model.mph");
            auditRecord(pwAudit, pwCut, mEOH, "EndOfHold", "Old_L0_Vwrite_+1.80V", "dset_wh_0", 41, true, "WH_4.0ns", false, false);
            auditRecord(pwAudit, pwCut, mEOH, "EndOfHold", "Old_L0_Vwrite_+1.80V", "dset_eoh_L0_r0", 9, true, "Ctrl_Pre_0.200ns", true, true);
            auditRecord(pwAudit, pwCut, mEOH, "EndOfHold", "Old_L0_Vwrite_+1.80V", "dset_eoh_L0_r0", 193, true, "Ctrl_Post_4.800ns", true, true);
            auditRecord(pwAudit, pwCut, mEOH, "EndOfHold", "Old_L0_Vwrite_+1.80V", "dset_eoh_L0_r1", 9, true, "Pulsed_Pre_0.200ns", true, true);
            auditRecord(pwAudit, pwCut, mEOH, "EndOfHold", "Old_L0_Vwrite_+1.80V", "dset_eoh_L0_r1", 193, true, "Pulsed_Post_4.800ns", true, true);

            auditRecord(pwAudit, pwCut, mEOH, "EndOfHold", "Old_L7_Vwrite_-1.80V", "dset_wh_7", 41, true, "WH_4.0ns", false, false);
            auditRecord(pwAudit, pwCut, mEOH, "EndOfHold", "Old_L7_Vwrite_-1.80V", "dset_eoh_L7_r0", 9, true, "Ctrl_Pre_0.200ns", true, true);
            auditRecord(pwAudit, pwCut, mEOH, "EndOfHold", "Old_L7_Vwrite_-1.80V", "dset_eoh_L7_r0", 193, true, "Ctrl_Post_4.800ns", true, true);
            auditRecord(pwAudit, pwCut, mEOH, "EndOfHold", "Old_L7_Vwrite_-1.80V", "dset_eoh_L7_r1", 9, true, "Pulsed_Pre_0.200ns", true, true);
            auditRecord(pwAudit, pwCut, mEOH, "EndOfHold", "Old_L7_Vwrite_-1.80V", "dset_eoh_L7_r1", 193, true, "Pulsed_Post_4.800ns", true, true);
            ModelUtil.remove("M_EOH");

            pwAudit.close();
            pwCut.close();
            System.out.println("Saved Part 1 CSVs.");

            // =========================================================================
            // PART 2: STATIONARY ENDPOINT & 8-LEVEL READS (OLD +es.Dz vs FIXED -es.Dz)
            // =========================================================================
            System.out.println("\n==========================================================================");
            System.out.println("PART 2: STATIONARY ENDPOINT & 8-LEVEL READS (+es.Dz OLD vs -es.Dz P-004)");
            System.out.println("==========================================================================");

            Model model = ModelUtil.load("ModelStatP004", "COMSOL_Phase_IV_Physical_Validation/01_geometry/Geometry_Audited.mph");
            ModelNode comp1 = model.component("comp1");
            for (String tag : model.physics().tags()) model.physics().remove(tag);
            for (String tag : model.study().tags()) model.study().remove(tag);
            for (String tag : model.sol().tags()) model.sol().remove(tag);
            for (String tag : comp1.material().tags()) comp1.material().remove(tag);
            for (String tag : model.variable().tags()) model.variable().remove(tag);
            for (String tag : comp1.variable().tags()) comp1.variable().remove(tag);

            // Baseline parameters (exact match to RunEndOfHoldSwitchingAndReadback)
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
            model.param().set("sign_p004", "-1");

            comp1.variable().create("var1");
            comp1.variable("var1").set("T_eff", "T_amb");
            comp1.variable("var1").set("p_gate_pulse", "flc2hs(t - 0.2e-9, 0.1e-9) - flc2hs(t - 1.2e-9, 0.1e-9)");
            comp1.variable("var1").set("V_gate", "V_write * p_gate_pulse");
            comp1.variable("var1").set("P_z_dyn", "P_scale * u");
            comp1.variable("var1").set("sigma_gr", "-alpha_gr * (V - V_ref) * sqrt((V - V_ref)^2 + delta_V^2)");
            comp1.variable("var1").set("delta_sigma_carrier", "sign_p004 * mu_e * es.Dz / t_vo2");
            comp1.variable("var1").set("sigma_vo2_active",
                "max(10.0[S/m], sigma_vo2_ins + delta_sigma_carrier) + (sigma_vo2_met - sigma_vo2_ins) * flc2hs(T_eff - T_mit, dT_mit)");
            comp1.variable("var1").set("alpha_fe_T", "alpha_0 * (T_eff - T_C)");
            comp1.variable("var1").set("E_eff", "es.Ez - (alpha_fe_T * (P_scale*u) + beta_fe * ((P_scale*u)^3))");
            comp1.variable("var1").set("E_pin_T", "E_pin * max(0.1, (T_C - T_eff) / (T_C - T_amb))^1.5");
            comp1.variable("var1").set("pin_factor", "flc2hs(abs(E_eff) - E_pin_T, dE_pin)");

            comp1.material().create("mat_sub", "Common");
            comp1.material("mat_sub").selection().set(new int[]{1});
            comp1.material("mat_sub").propertyGroup("def").set("relpermittivity", "eps_sub");

            comp1.material().create("mat_vo2", "Common");
            comp1.material("mat_vo2").selection().set(new int[]{3});
            comp1.material("mat_vo2").propertyGroup("def").set("relpermittivity", "eps_vo2");
            comp1.material("mat_vo2").propertyGroup("def").set("electricconductivity", "comp1.sigma_vo2_active");

            comp1.material().create("mat_fe", "Common");
            comp1.material("mat_fe").selection().set(new int[]{4});
            comp1.material("mat_fe").propertyGroup("def").set("relpermittivity", "eps_fe");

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
            model.physics("cir").feature("V1").set("value", "V_read");
            model.physics("cir").feature("V1").set("Connections", new String[]{"3", "0"});
            model.physics("cir").create("Rload", "Resistor");
            model.physics("cir").feature("Rload").set("R", "R_load");
            model.physics("cir").feature("Rload").set("Connections", new String[]{"3", "1"});
            model.physics("cir").create("termI_drn", "ModelTerminalIV");
            model.physics("cir").feature("termI_drn").set("V_src", "root.comp1.ec.V0_1");
            model.physics("cir").feature("termI_drn").set("Connections", new String[]{"1"});

            model.mesh("mesh1").autoMeshSize(4);
            model.mesh("mesh1").run();

            // Write-hold amplitudes: TestPathB endpoints (+-3.0 V) + all 8 EndOfHold states (+1.80..-1.80 V)
            double[] vWrites = new double[]{+3.00, -3.00, +1.80, +1.55, +1.40, +1.20, -1.20, -1.40, -1.55, -1.80};
            String[] whTags = new String[]{"TB_Pos3p0", "TB_Neg3p0", "EOH_Pos1p80", "EOH_Pos1p55", "EOH_Pos1p40", "EOH_Pos1p20", "EOH_Neg1p20", "EOH_Neg1p40", "EOH_Neg1p55", "EOH_Neg1p80"};
            double[] whPz = new double[vWrites.length];

            model.physics("es").feature("pot_drn_es").active(false);
            for (int k = 0; k < vWrites.length; k++) {
                model.param().set("V_write", String.format(Locale.US, "%.2f[V]", vWrites[k]));
                Study std = model.study().create("std_wh_" + k);
                std.create("time", "Transient");
                std.feature("time").set("tlist", "range(0, 0.1e-9, 4.0e-9)");
                std.feature("time").set("rtol", "1.0e-3");
                std.feature("time").set("activate", new String[]{"dode", "on", "es", "on", "ec", "off", "cir", "off"});

                SolverSequence sol = model.sol().create("sol_wh_" + k);
                sol.study("std_wh_" + k);
                sol.createAutoSequence("std_wh_" + k);
                sol.feature("t1").feature().remove("se1");
                sol.feature("t1").create("fc1", "FullyCoupled");
                sol.feature("t1").feature("fc1").set("linsolver", "dDef");
                sol.feature("t1").feature("dDef").set("linsolver", "mumps");
                sol.runAll();

                String dset = "dset_wh_" + k;
                model.result().dataset().create(dset, "Solution");
                model.result().dataset(dset).set("solution", "sol_wh_" + k);
                whPz[k] = evalVolAvg(model, "whpz_" + k, dset, 41, 4, "comp1.P_z_dyn") * 100.0;
                System.out.printf(Locale.US, "  WH %s (V_write=%+.2fV): Pz(4.0ns)=%+.5f uC/cm2%n", whTags[k], vWrites[k], whPz[k]);
            }

            // Configure frozen P_z snapshot for stationary readbacks
            comp1.variable().create("var_read");
            comp1.variable("var_read").set("P_z_snap", "withsol('sol_wh_0', comp1.P_z_dyn, setval(t, 4.0e-9))");
            comp1.variable("var_read").set("delta_sigma_read", "sign_p004 * mu_e * es.Dz / t_vo2");
            comp1.variable("var_read").set("sigma_vo2_read", "max(10.0[S/m], sigma_vo2_ins + delta_sigma_read)");
            comp1.material("mat_vo2").propertyGroup("def").set("electricconductivity", "comp1.sigma_vo2_read");
            model.physics("es").feature("cc_fe").set("Dr", new String[]{"0", "0", "comp1.P_z_snap"});
            model.physics("es").feature("pot_gate").set("V0", "0[V]");

            // Stationary Solver 1: Coupled es + ec + cir (V_src=0.50V, R_load=50kohm, pot_drn_es=cir.v_1)
            model.physics("es").feature("pot_drn_es").active(true);
            model.physics("ec").feature("term_drn").set("TerminalType", "Circuit");
            model.physics("ec").feature("term_drn").set("TerminalName", "1");

            Study stdCir = model.study().create("std_stat_cir");
            stdCir.create("stat", "Stationary");
            stdCir.feature("stat").set("activate", new String[]{"dode", "off", "es", "on", "ec", "on", "cir", "on"});
            SolverSequence solCir = model.sol().create("sol_stat_cir");
            solCir.study("std_stat_cir");
            solCir.createAutoSequence("std_stat_cir");
            solCir.feature("s1").feature("se1").feature("ss1").set("segvar", new String[]{"comp1_currents", "comp1_V2", "comp1_ec_term_drn_V0_ode", "comp1_V"});
            for (String st : solCir.feature("s1").feature("se1").feature().tags()) {
                if (!st.equals("ss1") && st.startsWith("ss")) solCir.feature("s1").feature("se1").feature().remove(st);
            }
            solCir.feature("s1").feature("se1").feature("ss1").set("linsolver", "dDef");
            solCir.feature("s1").feature("dDef").set("linsolver", "mumps");
            model.result().dataset().create("dset_stat_cir", "Solution");
            model.result().dataset("dset_stat_cir").set("solution", "sol_stat_cir");

            PrintWriter pwStat = new PrintWriter(new FileWriter(outDir + "/P004_Stationary_Endpoint_Reads.csv"));
            pwStat.println("Read_Mode,Sign_Tag,Eq4_Sign,WH_Tag,V_write_V,WH_Pz_uC_cm2,Physical_Carrier_Regime,B16_V_es_V,VO2_V_es_V,VO2_Dz_C_m2,delta_sigma_carrier_S_m,sigma_vo2_eff_S_m,V_src_V,V_ch_V,I_d_uA,R_ch_kohm,G_uS,Ballast_Residual_mV");

            int[] signs = new int[]{+1, -1};
            String[] signNames = new String[]{"OLD_POS_DZ", "P004_FIXED_NEG_DZ"};

            // 2A. Run Coupled_ES_EC_CIR (es + ec + cir, pot_drn_es ON) before switching ec TerminalType

            for (int si = 0; si < 2; si++) {
                int sVal = signs[si];
                model.param().set("sign_p004", String.valueOf(sVal));
                for (int k = 0; k < vWrites.length; k++) {
                    comp1.variable("var_read").set("P_z_snap", "withsol('sol_wh_" + k + "', comp1.P_z_dyn, setval(t, 4.0e-9))");
                    solCir.runAll();
                    double b16V = evalSurfaceAvg(model, "b16v", "dset_stat_cir", 1, 16, "V");
                    double v3Es = evalVolAvg(model, "v3es", "dset_stat_cir", 1, 3, "V");
                    double dz3  = evalVolAvg(model, "dz3",  "dset_stat_cir", 1, 3, "es.Dz");
                    double dsig = evalVolAvg(model, "dsig", "dset_stat_cir", 1, 3, "comp1.delta_sigma_read");
                    double sact = evalVolAvg(model, "sact", "dset_stat_cir", 1, 3, "comp1.sigma_vo2_read");
                    double v3   = evalSafeGlobal(model, "v3", "dset_stat_cir", 1, "cir.v_3");
                    double v1   = evalSafeGlobal(model, "v1", "dset_stat_cir", 1, "cir.v_1");
                    double iA   = evalSafeGlobal(model, "id", "dset_stat_cir", 1, "abs(ec.I0_1)");
                    double g_uS = (iA / v1) * 1e6;
                    double r_kohm = (v1 / iA) * 1e-3;
                    double bal_mV = Math.abs(v3 - (v1 + 50.0e3 * iA)) * 1e3;
                    String regime = (b16V > 0) ? "Electron_Accumulation_HCS" : "Electron_Depletion_LCS";

                    pwStat.printf(Locale.US, "Coupled_ES_EC_CIR,%s,%+d,%s,%+.2f,%+.6f,%s,%+.6f,%+.6f,%+.8e,%+.6f,%.6f,%.4f,%.8f,%.8f,%.6f,%.6f,%.4e%n",
                        signNames[si], sVal, whTags[k], vWrites[k], whPz[k], regime, b16V, v3Es, dz3, dsig, sact, v3, v1, iA * 1e6, r_kohm, g_uS, bal_mV);
                    System.out.printf(Locale.US, "  [Coupled %s] %s (%+.2fV, Pz=%+.4f): %s | dSig=%+.4f | V_ch=%.5fV I_d=%.4fuA G=%.5f uS (bal=%.2emV)%n",
                        signNames[si], whTags[k], vWrites[k], whPz[k], regime, dsig, v1, iA*1e6, g_uS, bal_mV);
                }
            }

            // 2B. Stationary Solver 2: Direct ec Voltage terminal (TestPathB style, pot_drn_es OFF)
            double vDirectTB = Double.isNaN(vDrnTB0) ? 0.50 : vDrnTB0;
            model.physics("es").feature("pot_drn_es").active(false);
            model.physics("ec").feature("term_drn").set("TerminalType", "Voltage");
            model.physics("ec").feature("term_drn").set("V0", String.format(Locale.US, "%.6f[V]", vDirectTB));

            Study stdDir = model.study().create("std_stat_dir");
            stdDir.create("stat", "Stationary");
            stdDir.feature("stat").set("activate", new String[]{"dode", "off", "es", "on", "ec", "on", "cir", "off"});
            SolverSequence solDir = model.sol().create("sol_stat_dir");
            solDir.study("std_stat_dir");
            solDir.createAutoSequence("std_stat_dir");
            model.result().dataset().create("dset_stat_dir", "Solution");
            model.result().dataset("dset_stat_dir").set("solution", "sol_stat_dir");

            int[] epIdx = new int[]{0, 1, 2, 9};
            for (int si = 0; si < 2; si++) {
                int sVal = signs[si];
                model.param().set("sign_p004", String.valueOf(sVal));
                for (int k : epIdx) {
                    comp1.variable("var_read").set("P_z_snap", "withsol('sol_wh_" + k + "', comp1.P_z_dyn, setval(t, 4.0e-9))");
                    solDir.runAll();
                    double b16V = evalSurfaceAvg(model, "b16v", "dset_stat_dir", 1, 16, "V");
                    double v3Es = evalVolAvg(model, "v3es", "dset_stat_dir", 1, 3, "V");
                    double dz3  = evalVolAvg(model, "dz3",  "dset_stat_dir", 1, 3, "es.Dz");
                    double dsig = evalVolAvg(model, "dsig", "dset_stat_dir", 1, 3, "comp1.delta_sigma_read");
                    double sact = evalVolAvg(model, "sact", "dset_stat_dir", 1, 3, "comp1.sigma_vo2_read");
                    double iA   = evalSafeGlobal(model, "id", "dset_stat_dir", 1, "abs(ec.I0_1)");
                    double g_uS = (iA / vDirectTB) * 1e6;
                    double r_kohm = (vDirectTB / iA) * 1e-3;
                    String regime = (b16V > 0) ? "Electron_Accumulation_HCS" : "Electron_Depletion_LCS";

                    pwStat.printf(Locale.US, "Direct_EC_TestPathB_NoPotDrn,%s,%+d,%s,%+.2f,%+.6f,%s,%+.6f,%+.6f,%+.8e,%+.6f,%.6f,NaN,%.8f,%.8f,%.6f,%.6f,0.0000e+00%n",
                        signNames[si], sVal, whTags[k], vWrites[k], whPz[k], regime, b16V, v3Es, dz3, dsig, sact, vDirectTB, iA * 1e6, r_kohm, g_uS);
                    System.out.printf(Locale.US, "  [DirectTB %s] %s (%+.2fV, Pz=%+.4f): %s | dSig=%+.4f | V_ch=%.5fV I_d=%.4fuA G=%.5f uS%n",
                        signNames[si], whTags[k], vWrites[k], whPz[k], regime, dsig, vDirectTB, iA*1e6, g_uS);
                }
            }

            pwStat.close();
            System.out.println("Saved: " + outDir + "/P004_Stationary_Endpoint_Reads.csv");
            ModelUtil.remove("ModelStatP004");
            ModelUtil.disconnect();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
    }
}
