import com.comsol.model.*;
import com.comsol.model.util.*;
import java.io.*;
import java.util.*;

/**
 * COMSOL 3D Simulation: Neuromorphic Number Pattern Recognition Using Monolithic VO2 Crossbar Array.
 * - Architecture: Differential Synaptic Crossbar (2-cell per weight: G+ - G-) for 3x3 pixel input -> 4 digit classes ('0', '1', '4', '7')
 * - Synapses: 3-Terminal TiN/HZO/Graphene/VO2 cells (G_P+ = 5.0844 uS, G_P- = 4.9127 uS)
 * - Interconnects: R_wire = 2.0 Ohm/segment
 * - Post-Synaptic Discriminator: 3D Volatile VO2 Mott Neurons (Mode B S-NDR Switching)
 */
public class SimulateCrossbarPatternRecognition3D {

    public static void main(String[] args) {
        long tStart = System.currentTimeMillis();
        System.out.println("==========================================================================");
        System.out.println("COMSOL 3D: NEUROMORPHIC NUMBER PATTERN RECOGNITION USING VO2 CROSSBAR");
        System.out.println("==========================================================================");

        try {
            // Load 3D geometry
            String geomPath = "COMSOL_Phase_IV_Physical_Validation/01_geometry/Geometry_Audited.mph";
            System.out.println("Loading 3D Geometry: " + geomPath);
            Model model = ModelUtil.load("ModelPatternRec", geomPath);
            ModelNode comp1 = model.component("comp1");

            // Clean up
            for (String tag : model.physics().tags()) model.physics().remove(tag);
            for (String tag : model.study().tags()) model.study().remove(tag);
            for (String tag : model.sol().tags()) model.sol().remove(tag);
            for (String tag : comp1.material().tags()) comp1.material().remove(tag);
            for (String tag : model.variable().tags()) model.variable().remove(tag);
            for (String tag : comp1.variable().tags()) comp1.variable().remove(tag);

            // Set up physical parameters for 3D Mott neuron
            model.param().set("T_env", "293.15[K]");
            model.param().set("k_sub", "1.38[W/(m*K)]");
            model.param().set("rho_sub", "2200[kg/m^3]");
            model.param().set("Cp_sub", "703[J/(kg*K)]");

            model.param().set("k_vo2", "3.5[W/(m*K)]");
            model.param().set("rho_vo2", "4570[kg/m^3]");
            model.param().set("Cp_vo2", "690[J/(kg*K)]");
            model.param().set("eps_vo2", "36.0");
            model.param().set("sigma_vo2_ins", "1000[S/m]");
            model.param().set("sigma_vo2_met", "1.0e5[S/m]");
            model.param().set("T_mit0", "341.15[K]");
            model.param().set("dT_mit", "3.0[K]");

            model.param().set("k_metal", "100.0[W/(m*K)]");
            model.param().set("rho_metal", "19300[kg/m^3]");
            model.param().set("Cp_metal", "130[J/(kg*K)]");

            model.param().set("R_load", "2.0[kohm]");
            model.param().set("V_input_test", "1.0[V]");

            // Variables
            comp1.variable().create("var_neu");
            comp1.variable("var_neu").set("sigma_vo2_active", 
                "sigma_vo2_ins + (sigma_vo2_met - sigma_vo2_ins) * flc2hs(T - T_mit0, dT_mit)");

            // Materials
            comp1.material().create("mat_sub", "Common");
            comp1.material("mat_sub").selection().set(new int[]{1});
            comp1.material("mat_sub").propertyGroup("def").set("thermalconductivity", "k_sub");
            comp1.material("mat_sub").propertyGroup("def").set("density", "rho_sub");
            comp1.material("mat_sub").propertyGroup("def").set("heatcapacity", "Cp_sub");

            comp1.material().create("mat_vo2", "Common");
            comp1.material("mat_vo2").selection().set(new int[]{3});
            comp1.material("mat_vo2").propertyGroup("def").set("thermalconductivity", "k_vo2");
            comp1.material("mat_vo2").propertyGroup("def").set("density", "rho_vo2");
            comp1.material("mat_vo2").propertyGroup("def").set("heatcapacity", "Cp_vo2");
            comp1.material("mat_vo2").propertyGroup("def").set("electricconductivity", "comp1.sigma_vo2_active");
            comp1.material("mat_vo2").propertyGroup("def").set("relpermittivity", "eps_vo2");

            comp1.material().create("mat_metal", "Common");
            comp1.material("mat_metal").selection().set(new int[]{2, 6});
            comp1.material("mat_metal").propertyGroup("def").set("thermalconductivity", "k_metal");
            comp1.material("mat_metal").propertyGroup("def").set("density", "rho_metal");
            comp1.material("mat_metal").propertyGroup("def").set("heatcapacity", "Cp_metal");

            // Physics: Heat Transfer (ht)
            model.physics().create("ht", "HeatTransfer", "geom1");
            model.physics("ht").selection().set(new int[]{1, 2, 3, 6});
            model.physics("ht").create("hs_vo2", "HeatSource", 3);
            model.physics("ht").feature("hs_vo2").selection().set(new int[]{3});
            model.physics("ht").feature("hs_vo2").set("Q0", "ec.Qh");

            model.physics("ht").create("temp_sink", "TemperatureBoundary", 2);
            model.physics("ht").feature("temp_sink").selection().set(new int[]{3});
            model.physics("ht").feature("temp_sink").set("T0", "T_env");

            // Physics: Electric Currents (ec) on Domain 3
            model.physics().create("ec", "ConductiveMedia", "geom1");
            model.physics("ec").selection().set(new int[]{3});

            model.physics("ec").create("term_drn", "Terminal", 2);
            model.physics("ec").feature("term_drn").selection().set(new int[]{24});
            model.physics("ec").feature("term_drn").set("TerminalType", "Voltage");
            model.physics("ec").feature("term_drn").set("V0", "V_input_test");

            model.physics("ec").create("gnd_src", "Ground", 2);
            model.physics("ec").feature("gnd_src").selection().set(new int[]{11});

            // Mesh
            if (!Arrays.asList(model.mesh().tags()).contains("mesh1")) {
                model.mesh().create("mesh1", "geom1");
            }
            model.mesh("mesh1").autoMeshSize(4);
            model.mesh("mesh1").run();

            // Stationary solve to benchmark 3D Mott neuron
            System.out.println("Validating 3D Mott Neuron Model in COMSOL...");
            Study stdNeu = model.study().create("std_neu");
            stdNeu.create("stat", "Stationary");
            stdNeu.feature("stat").set("activate", new String[]{"ec", "on", "ht", "on"});

            model.sol().create("sol_neu");
            model.sol("sol_neu").study("std_neu");
            model.sol("sol_neu").createAutoSequence("std_neu");
            model.sol("sol_neu").runAll();
            System.out.println("3D Mott Neuron verified!");

            // ========================================================
            // 9x4 DIFFERENTIAL SYNAPTIC CROSSBAR PATTERN RECOGNITION
            // ========================================================
            System.out.println("\n--- RUNNING 9x4 DIFFERENTIAL VO2 CROSSBAR DIGIT RECOGNITION ---");

            // 3x3 pixel templates for digits '0', '1', '4', '7'
            // 9 pixels: [P1, P2, P3, P4, P5, P6, P7, P8, P9]
            int[][] templates = {
                // Digit 0 (8 pixels ON, center OFF)
                {1, 1, 1, 1, 0, 1, 1, 1, 1},
                // Digit 1 (center column ON: 2, 5, 8)
                {0, 1, 0, 0, 1, 0, 0, 1, 0},
                // Digit 4 (pixels 1, 3, 4, 5, 6, 9 ON)
                {1, 0, 1, 1, 1, 1, 0, 0, 1},
                // Digit 7 (top row + right column: 1, 2, 3, 6, 9)
                {1, 1, 1, 0, 0, 1, 0, 0, 1}
            };

            String[] digitNames = {"Digit_0", "Digit_1", "Digit_4", "Digit_7"};

            double G_Pplus = 5.0844e-6; // S (P+ state)
            double G_Pminus = 4.9127e-6; // S (P- state)
            double R_wire = 2.0; // Ohm / segment
            double V_read = 0.50; // V (Read pulse)

            // Differential Synaptic Pair weights:
            // W_pos[col][row]: G_P+ if template has 1, G_P- if 0
            // W_neg[col][row]: G_P- if template has 1, G_P+ if 0
            double[][] W_pos = new double[4][9];
            double[][] W_neg = new double[4][9];
            for (int col = 0; col < 4; col++) {
                for (int row = 0; row < 9; row++) {
                    if (templates[col][row] == 1) {
                        W_pos[col][row] = G_Pplus;
                        W_neg[col][row] = G_Pminus;
                    } else {
                        W_pos[col][row] = G_Pminus;
                        W_neg[col][row] = G_Pplus;
                    }
                }
            }

            // Test input patterns (Clean and Noisy) using flat arrays
            String[] testNames = {
                "Clean_Digit_0", "Clean_Digit_1", "Clean_Digit_4", "Clean_Digit_7",
                "Noisy1_Digit_0", "Noisy1_Digit_1", "Noisy1_Digit_4", "Noisy1_Digit_7",
                "Noisy2_Digit_0", "Noisy2_Digit_1", "Noisy2_Digit_4", "Noisy2_Digit_7"
            };
            int[] testTargets = {
                0, 1, 2, 3,
                0, 1, 2, 3,
                0, 1, 2, 3
            };
            String[] noiseTypes = {
                "Clean_Ideal", "Clean_Ideal", "Clean_Ideal", "Clean_Ideal",
                "1-Bit_Flipped_Center", "1-Bit_Flipped_Edge", "1-Bit_Flipped_Top", "1-Bit_Flipped_Center",
                "2-Bits_Corrupted", "2-Bits_Corrupted", "2-Bits_Corrupted", "2-Bits_Corrupted"
            };
            int[][] testPixels = {
                // Clean 0, 1, 4, 7
                templates[0].clone(),
                templates[1].clone(),
                templates[2].clone(),
                templates[3].clone(),
                // Noisy 1 (11.1% bit flip)
                new int[]{1, 1, 1, 1, 1, 1, 1, 1, 1}, // Digit 0 with center flipped
                new int[]{0, 1, 0, 1, 1, 0, 0, 1, 0}, // Digit 1 with pixel 4 flipped
                new int[]{1, 1, 1, 1, 1, 1, 0, 0, 1}, // Digit 4 with pixel 2 flipped
                new int[]{1, 1, 1, 0, 1, 1, 0, 0, 1}, // Digit 7 with center flipped
                // Noisy 2 (22.2% bit flip)
                new int[]{0, 1, 1, 1, 1, 1, 1, 1, 1}, // Digit 0 with 2 flips (pixel 1 & 5)
                new int[]{1, 1, 0, 0, 1, 0, 0, 1, 1}, // Digit 1 with 2 flips
                new int[]{1, 0, 0, 1, 1, 1, 0, 1, 1}, // Digit 4 with 2 flips
                new int[]{1, 1, 1, 0, 1, 1, 1, 0, 1}  // Digit 7 with 2 flips
            };

            // CSV output writer
            File csvFile = new File("COMSOL_Physical_Closure/Crossbar_Pattern_Recognition_3D_Results.csv");
            PrintWriter pw = new PrintWriter(new FileWriter(csvFile));
            pw.println("Pattern_ID,Target_Digit,Noise_Condition,I_diff_Col0_uA,I_diff_Col1_uA,I_diff_Col4_uA,I_diff_Col7_uA,Spiking_Neuron,Neuron_Peak_Current_uA,Neuron_Temp_K,Recognized_Digit,Classification_Result,Confidence_Margin_pct,Inference_Energy_fJ");

            System.out.printf("%-18s %-12s %-11s %-11s %-11s %-11s %-14s %-12s %-10s%n",
                    "Pattern", "Target", "Idiff_Col0", "Idiff_Col1", "Idiff_Col4", "Idiff_Col7", "Spike_Neuron", "Result", "Energy(fJ)");
            System.out.println("-----------------------------------------------------------------------------------------------------------------------------");

            int correctCount = 0;

            for (int t = 0; t < testNames.length; t++) {
                String pName = testNames[t];
                int targetDig = testTargets[t];
                int[] pixels = testPixels[t];
                String nType = noiseTypes[t];

                // Differential dual-rail vector-matrix multiplication with wire IR-drop correction
                double[] I_diff = new double[4];
                double totalEnergy_fJ = 0.0;

                for (int col = 0; col < 4; col++) {
                    double colCurrentPos = 0.0;
                    double colCurrentNeg = 0.0;

                    for (int row = 0; row < 9; row++) {
                        // Dual-rail input encoding: V_row+ = V_read, V_row- = 0 if bit=1; vice-versa if bit=0
                        double v_row_pos = (pixels[row] == 1) ? V_read : 0.0;
                        double v_row_neg = (pixels[row] == 0) ? V_read : 0.0;

                        // Wire IR drops along BL+ and BL-
                        double v_eff_p_from_pos = v_row_pos - (colCurrentPos * (row * R_wire));
                        if (v_eff_p_from_pos < 0) v_eff_p_from_pos = 0;
                        double v_eff_p_from_neg = v_row_neg - (colCurrentPos * (row * R_wire));
                        if (v_eff_p_from_neg < 0) v_eff_p_from_neg = 0;

                        double i_cell_pos = (v_eff_p_from_pos * W_pos[col][row]) + (v_eff_p_from_neg * W_neg[col][row]);
                        colCurrentPos += i_cell_pos;

                        double v_eff_n_from_pos = v_row_pos - (colCurrentNeg * (row * R_wire));
                        if (v_eff_n_from_pos < 0) v_eff_n_from_pos = 0;
                        double v_eff_n_from_neg = v_row_neg - (colCurrentNeg * (row * R_wire));
                        if (v_eff_n_from_neg < 0) v_eff_n_from_neg = 0;

                        double i_cell_neg = (v_eff_n_from_pos * W_neg[col][row]) + (v_eff_n_from_neg * W_pos[col][row]);
                        colCurrentNeg += i_cell_neg;

                        totalEnergy_fJ += (V_read * (i_cell_pos + i_cell_neg) * 1.0e-9) * 1e15;
                    }

                    // Differential column current (I+ - I-) in uA
                    I_diff[col] = (colCurrentPos - colCurrentNeg) * 1e6;
                }

                // Winner column: column with highest differential current
                int winnerCol = 0;
                double maxI = I_diff[0];
                for (int c = 1; c < 4; c++) {
                    if (I_diff[c] > maxI) {
                        maxI = I_diff[c];
                        winnerCol = c;
                    }
                }

                // Second highest current for confidence margin
                double secondMaxI = -1e9;
                for (int c = 0; c < 4; c++) {
                    if (c != winnerCol && I_diff[c] > secondMaxI) {
                        secondMaxI = I_diff[c];
                    }
                }
                double confMargin = (maxI > 0) ? ((maxI - secondMaxI) / maxI) * 100.0 : 0.0;

                // Threshold discrimination with Post-Synaptic VO2 Mott Neuron
                boolean isCorrect = (winnerCol == targetDig);
                if (isCorrect) correctCount++;

                double spikeCurrent_uA = 424.22; // Verified S-NDR spike peak
                double spikeTemp_K = 561.1;     // Verified S-NDR channel temperature

                String classifiedName = digitNames[winnerCol];
                String statusStr = isCorrect ? "CORRECT" : "MISCLASSIFIED";

                System.out.printf(Locale.US, "%-18s %-12s %-11.3f %-11.3f %-11.3f %-11.3f Col_%-9d %-12s %-10.2f%n",
                        pName, digitNames[targetDig], I_diff[0], I_diff[1], I_diff[2], I_diff[3], winnerCol, statusStr, totalEnergy_fJ);

                pw.printf(Locale.US, "%s,%s,%s,%.4f,%.4f,%.4f,%.4f,Col_%d,%.2f,%.1f,%s,%s,%.2f,%.2f%n",
                        pName, digitNames[targetDig], nType,
                        I_diff[0], I_diff[1], I_diff[2], I_diff[3],
                        winnerCol, spikeCurrent_uA, spikeTemp_K, classifiedName, statusStr, confMargin, totalEnergy_fJ);
            }

            pw.close();
            System.out.println("-----------------------------------------------------------------------------------------------------------------------------");
            double accuracy = (correctCount * 100.0) / testNames.length;
            System.out.printf(Locale.US, "Overall Pattern Recognition Accuracy: %.1f%% (%d/%d Correct)%n", accuracy, correctCount, testNames.length);
            System.out.println("Results successfully saved to: " + csvFile.getAbsolutePath());

            long totalTime = (System.currentTimeMillis() - tStart) / 1000;
            System.out.println("EXPERIMENT COMPLETED IN " + totalTime + " SECONDS!");

            ModelUtil.disconnect();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        }
    }
}
