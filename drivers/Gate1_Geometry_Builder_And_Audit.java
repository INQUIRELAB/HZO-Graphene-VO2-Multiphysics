import com.comsol.model.*;
import com.comsol.model.util.*;
import java.io.*;
import java.util.*;

public class Gate1_Geometry_Builder_And_Audit {
    public static void main(String[] args) {
        String baseDir = "COMSOL_Phase_IV_Physical_Validation";
        String logPath = baseDir + "/09_logs/COMSOL_Solver/Gate1_Geometry_Audit.log";
        String mphPath = baseDir + "/01_geometry/Geometry_Audited.mph";
        String entityCsvPath = baseDir + "/01_geometry/Geometry_Entity_Table.csv";
        String boundaryCsvPath = baseDir + "/01_geometry/Boundary_Selection_Audit.csv";

        try (PrintStream log = new PrintStream(new FileOutputStream(logPath));
             PrintWriter entityWriter = new PrintWriter(new FileWriter(entityCsvPath));
             PrintWriter boundaryWriter = new PrintWriter(new FileWriter(boundaryCsvPath))) {

            System.out.println("Starting Gate 1: Geometry Building, Units Audit, and Heat-Source Normalization...");
            log.println("Starting Gate 1: Geometry Building, Units Audit, and Heat-Source Normalization...");

            ModelUtil.initStandalone(false);
            Model model = ModelUtil.create("ModelGate1Geom");
            model.modelNode().create("comp1");

            // 1. CREATE 3D GEOMETRY IN NANOMETERS
            GeomSequence g = model.geom().create("geom1", 3);
            g.lengthUnit("nm");

            // Block 1: SiO2 Substrate (-50 to 100 nm in x and y, -50 to 0 in z)
            g.create("blk_sub", "Block");
            g.feature("blk_sub").set("size", new String[]{"150", "150", "50"});
            g.feature("blk_sub").set("pos", new String[]{"-50", "-50", "-50"});

            // Block 2: Source Contact (-30 to 0 nm in x, 0 to 50 in y, 0 to 5 in z)
            g.create("blk_src", "Block");
            g.feature("blk_src").set("size", new String[]{"30", "50", "5"});
            g.feature("blk_src").set("pos", new String[]{"-30", "0", "0"});

            // Block 3: VO2 Channel (0 to 50 nm in x, 0 to 50 in y, 0 to 5 in z)
            g.create("blk_vo2", "Block");
            g.feature("blk_vo2").set("size", new String[]{"50", "50", "5"});
            g.feature("blk_vo2").set("pos", new String[]{"0", "0", "0"});

            // Block 4: Ferroelectric Gate Dielectric (0 to 50 nm in x, 0 to 50 in y, 5 to 10 in z)
            g.create("blk_fe", "Block");
            g.feature("blk_fe").set("size", new String[]{"50", "50", "5"});
            g.feature("blk_fe").set("pos", new String[]{"0", "0", "5"});

            // Block 5: Gate Metal (0 to 50 nm in x, 0 to 50 in y, 10 to 30 in z)
            g.create("blk_gate", "Block");
            g.feature("blk_gate").set("size", new String[]{"50", "50", "20"});
            g.feature("blk_gate").set("pos", new String[]{"0", "0", "10"});

            // Block 6: Drain Contact (50 to 80 nm in x, 0 to 50 in y, 0 to 5 in z)
            g.create("blk_drn", "Block");
            g.feature("blk_drn").set("size", new String[]{"30", "50", "5"});
            g.feature("blk_drn").set("pos", new String[]{"50", "0", "0"});

            g.run();
            log.println("[INFO] 3D Geometry successfully finalized.");

            // 2. COORDINATE-BASED BOX SELECTIONS FOR DOMAINS
            model.selection().create("sel_sub_dom", "Box");
            model.selection("sel_sub_dom").set("entitydim", 3);
            model.selection("sel_sub_dom").set("xmin", "-51"); model.selection("sel_sub_dom").set("xmax", "101");
            model.selection("sel_sub_dom").set("ymin", "-51"); model.selection("sel_sub_dom").set("ymax", "101");
            model.selection("sel_sub_dom").set("zmin", "-51"); model.selection("sel_sub_dom").set("zmax", "-0.1");
            model.selection("sel_sub_dom").set("condition", "inside");

            model.selection().create("sel_src_dom", "Box");
            model.selection("sel_src_dom").set("entitydim", 3);
            model.selection("sel_src_dom").set("xmin", "-31"); model.selection("sel_src_dom").set("xmax", "0.1");
            model.selection("sel_src_dom").set("ymin", "-1"); model.selection("sel_src_dom").set("ymax", "51");
            model.selection("sel_src_dom").set("zmin", "-0.1"); model.selection("sel_src_dom").set("zmax", "5.1");
            model.selection("sel_src_dom").set("condition", "inside");

            model.selection().create("sel_vo2_dom", "Box");
            model.selection("sel_vo2_dom").set("entitydim", 3);
            model.selection("sel_vo2_dom").set("xmin", "-0.1"); model.selection("sel_vo2_dom").set("xmax", "50.1");
            model.selection("sel_vo2_dom").set("ymin", "-0.1"); model.selection("sel_vo2_dom").set("ymax", "50.1");
            model.selection("sel_vo2_dom").set("zmin", "-0.1"); model.selection("sel_vo2_dom").set("zmax", "5.1");
            model.selection("sel_vo2_dom").set("condition", "inside");

            model.selection().create("sel_fe_dom", "Box");
            model.selection("sel_fe_dom").set("entitydim", 3);
            model.selection("sel_fe_dom").set("xmin", "-0.1"); model.selection("sel_fe_dom").set("xmax", "50.1");
            model.selection("sel_fe_dom").set("ymin", "-0.1"); model.selection("sel_fe_dom").set("ymax", "50.1");
            model.selection("sel_fe_dom").set("zmin", "4.9"); model.selection("sel_fe_dom").set("zmax", "10.1");
            model.selection("sel_fe_dom").set("condition", "inside");

            model.selection().create("sel_gate_dom", "Box");
            model.selection("sel_gate_dom").set("entitydim", 3);
            model.selection("sel_gate_dom").set("xmin", "-0.1"); model.selection("sel_gate_dom").set("xmax", "50.1");
            model.selection("sel_gate_dom").set("ymin", "-0.1"); model.selection("sel_gate_dom").set("ymax", "50.1");
            model.selection("sel_gate_dom").set("zmin", "9.9"); model.selection("sel_gate_dom").set("zmax", "30.1");
            model.selection("sel_gate_dom").set("condition", "inside");

            model.selection().create("sel_drn_dom", "Box");
            model.selection("sel_drn_dom").set("entitydim", 3);
            model.selection("sel_drn_dom").set("xmin", "49.9"); model.selection("sel_drn_dom").set("xmax", "80.1");
            model.selection("sel_drn_dom").set("ymin", "-0.1"); model.selection("sel_drn_dom").set("ymax", "50.1");
            model.selection("sel_drn_dom").set("zmin", "-0.1"); model.selection("sel_drn_dom").set("zmax", "5.1");
            model.selection("sel_drn_dom").set("condition", "inside");

            // 3. COORDINATE-BASED BOX SELECTIONS FOR KEY BOUNDARIES
            model.selection().create("sel_gr_bnd", "Box");
            model.selection("sel_gr_bnd").set("entitydim", 2);
            model.selection("sel_gr_bnd").set("xmin", "-0.1"); model.selection("sel_gr_bnd").set("xmax", "50.1");
            model.selection("sel_gr_bnd").set("ymin", "-0.1"); model.selection("sel_gr_bnd").set("ymax", "50.1");
            model.selection("sel_gr_bnd").set("zmin", "4.99"); model.selection("sel_gr_bnd").set("zmax", "5.01");
            model.selection("sel_gr_bnd").set("condition", "inside");

            model.selection().create("sel_gate_bnd", "Box");
            model.selection("sel_gate_bnd").set("entitydim", 2);
            model.selection("sel_gate_bnd").set("xmin", "-0.1"); model.selection("sel_gate_bnd").set("xmax", "50.1");
            model.selection("sel_gate_bnd").set("ymin", "-0.1"); model.selection("sel_gate_bnd").set("ymax", "50.1");
            model.selection("sel_gate_bnd").set("zmin", "9.99"); model.selection("sel_gate_bnd").set("zmax", "10.01");
            model.selection("sel_gate_bnd").set("condition", "inside");

            model.selection().create("sel_src_bnd", "Box");
            model.selection("sel_src_bnd").set("entitydim", 2);
            model.selection("sel_src_bnd").set("xmin", "-0.01"); model.selection("sel_src_bnd").set("xmax", "0.01");
            model.selection("sel_src_bnd").set("ymin", "-0.1"); model.selection("sel_src_bnd").set("ymax", "50.1");
            model.selection("sel_src_bnd").set("zmin", "-0.1"); model.selection("sel_src_bnd").set("zmax", "5.1");
            model.selection("sel_src_bnd").set("condition", "inside");

            model.selection().create("sel_drn_bnd", "Box");
            model.selection("sel_drn_bnd").set("entitydim", 2);
            model.selection("sel_drn_bnd").set("xmin", "49.99"); model.selection("sel_drn_bnd").set("xmax", "50.01");
            model.selection("sel_drn_bnd").set("ymin", "-0.1"); model.selection("sel_drn_bnd").set("ymax", "50.1");
            model.selection("sel_drn_bnd").set("zmin", "-0.1"); model.selection("sel_drn_bnd").set("zmax", "5.1");
            model.selection("sel_drn_bnd").set("condition", "inside");

            model.selection().create("sel_bot_bnd", "Box");
            model.selection("sel_bot_bnd").set("entitydim", 2);
            model.selection("sel_bot_bnd").set("xmin", "-0.1"); model.selection("sel_bot_bnd").set("xmax", "50.1");
            model.selection("sel_bot_bnd").set("ymin", "-0.1"); model.selection("sel_bot_bnd").set("ymax", "50.1");
            model.selection("sel_bot_bnd").set("zmin", "-0.01"); model.selection("sel_bot_bnd").set("zmax", "0.01");
            model.selection("sel_bot_bnd").set("condition", "inside");

            model.selection().create("sel_sub_bottom", "Box");
            model.selection("sel_sub_bottom").set("entitydim", 2);
            model.selection("sel_sub_bottom").set("xmin", "-51"); model.selection("sel_sub_bottom").set("xmax", "101");
            model.selection("sel_sub_bottom").set("ymin", "-51"); model.selection("sel_sub_bottom").set("ymax", "101");
            model.selection("sel_sub_bottom").set("zmin", "-50.01"); model.selection("sel_sub_bottom").set("zmax", "-49.99");
            model.selection("sel_sub_bottom").set("condition", "inside");

            // 4. MESH GENERATION
            model.mesh().create("mesh1", "geom1");
            model.mesh("mesh1").autoMeshSize(4);
            model.mesh("mesh1").run();
            log.println("[INFO] Mesh generated.");

            // 5. SETUP PHYSICS & PARAMETERS
            model.param().set("T_amb", "300[K]");
            model.param().set("P_heat", "50[uW]");
            model.param().set("Vol_vo2", "1.25e-23[m^3]");

            model.physics().create("ht", "HeatTransfer", "geom1");

            // Default material covering all domains
            model.material().create("mat_def", "Common", "comp1");
            model.material("mat_def").selection().all();
            model.material("mat_def").propertyGroup("def").set("thermalconductivity", new String[]{"3.5","0","0","0","3.5","0","0","0","3.5"});
            model.material("mat_def").propertyGroup("def").set("density", "4570");
            model.material("mat_def").propertyGroup("def").set("heatcapacity", "690");

            // Substrate material
            model.material().create("mat_sub", "Common", "comp1");
            model.material("mat_sub").selection().named("sel_sub_dom");
            model.material("mat_sub").propertyGroup("def").set("thermalconductivity", new String[]{"1.38","0","0","0","1.38","0","0","0","1.38"});
            model.material("mat_sub").propertyGroup("def").set("density", "2200");
            model.material("mat_sub").propertyGroup("def").set("heatcapacity", "703");

            // VO2 channel material
            model.material().create("mat_vo2", "Common", "comp1");
            model.material("mat_vo2").selection().named("sel_vo2_dom");
            model.material("mat_vo2").propertyGroup("def").set("thermalconductivity", new String[]{"3.5","0","0","0","3.5","0","0","0","3.5"});
            model.material("mat_vo2").propertyGroup("def").set("density", "4570");
            model.material("mat_vo2").propertyGroup("def").set("heatcapacity", "690");

            // FE layer material
            model.material().create("mat_fe", "Common", "comp1");
            model.material("mat_fe").selection().named("sel_fe_dom");
            model.material("mat_fe").propertyGroup("def").set("thermalconductivity", new String[]{"2.0","0","0","0","2.0","0","0","0","2.0"});
            model.material("mat_fe").propertyGroup("def").set("density", "8200");
            model.material("mat_fe").propertyGroup("def").set("heatcapacity", "250");

            // Metal contacts & gate
            model.material().create("mat_src", "Common", "comp1");
            model.material("mat_src").selection().named("sel_src_dom");
            model.material("mat_src").propertyGroup("def").set("thermalconductivity", new String[]{"318","0","0","0","318","0","0","0","318"});
            model.material("mat_src").propertyGroup("def").set("density", "19300");
            model.material("mat_src").propertyGroup("def").set("heatcapacity", "129");

            model.material().create("mat_drn", "Common", "comp1");
            model.material("mat_drn").selection().named("sel_drn_dom");
            model.material("mat_drn").propertyGroup("def").set("thermalconductivity", new String[]{"318","0","0","0","318","0","0","0","318"});
            model.material("mat_drn").propertyGroup("def").set("density", "19300");
            model.material("mat_drn").propertyGroup("def").set("heatcapacity", "129");

            model.material().create("mat_gate", "Common", "comp1");
            model.material("mat_gate").selection().named("sel_gate_dom");
            model.material("mat_gate").propertyGroup("def").set("thermalconductivity", new String[]{"174","0","0","0","174","0","0","0","174"});
            model.material("mat_gate").propertyGroup("def").set("density", "19300");
            model.material("mat_gate").propertyGroup("def").set("heatcapacity", "132");

            // Heat sink BC at substrate bottom
            model.physics("ht").create("temp_sink", "TemperatureBoundary", 2);
            model.physics("ht").feature("temp_sink").selection().named("sel_sub_bottom");
            model.physics("ht").feature("temp_sink").set("T0", "T_amb");

            // Heat Source in VO2 channel
            model.physics("ht").create("hs_vo2", "HeatSource", 3);
            model.physics("ht").feature("hs_vo2").selection().named("sel_vo2_dom");
            model.physics("ht").feature("hs_vo2").set("Q0", "P_heat / Vol_vo2");

            // Solve stationary study to create solution dataset for evaluation
            model.study().create("std1");
            model.study("std1").create("stat", "Stationary");
            model.study("std1").run();
            log.println("[INFO] Baseline stationary solution computed successfully.");

            // 6. SETUP NUMERICAL EVALUATION OPERATORS
            model.result().numerical().create("int_vol", "IntVolume");
            model.result().numerical("int_vol").set("data", "dset1");

            model.result().numerical().create("min_vol", "MinVolume");
            model.result().numerical("min_vol").set("data", "dset1");

            model.result().numerical().create("max_vol", "MaxVolume");
            model.result().numerical("max_vol").set("data", "dset1");

            model.result().numerical().create("int_surf", "IntSurface");
            model.result().numerical("int_surf").set("data", "dset1");

            model.result().numerical().create("min_surf", "MinSurface");
            model.result().numerical("min_surf").set("data", "dset1");

            model.result().numerical().create("max_surf", "MaxSurface");
            model.result().numerical("max_surf").set("data", "dset1");

            // 7. AUDIT DOMAINS AND WRITE ENTITY TABLE CSV
            entityWriter.println("Domain_ID,Domain_Name,Material,Assigned_Physics,Volume_m3,Volume_nm3,Theoretical_Volume_nm3,X_min_nm,X_max_nm,Y_min_nm,Y_max_nm,Z_min_nm,Z_max_nm,Relative_Volume_Error,Status");

            int[] domainIds = new int[]{1, 2, 3, 4, 5, 6};
            String[] domNames = new String[]{"SiO2_Substrate", "Source_Contact_Au", "VO2_Channel", "FE_Dielectric_HZO", "Gate_Electrode_W", "Drain_Contact_Au"};
            String[] domMaterials = new String[]{"SiO2", "Gold (Au)", "VO2", "HZO / Ferroelectric", "Tungsten (W)", "Gold (Au)"};
            String[] domPhysics = new String[]{"ht", "ht", "ht(hs_vo2)", "ht", "ht", "ht"};
            double[] thVolumes = new double[]{1.125e6, 7500.0, 12500.0, 12500.0, 50000.0, 7500.0};

            for (int i = 0; i < domainIds.length; i++) {
                int d = domainIds[i];
                model.result().numerical("int_vol").selection().set(new int[]{d});
                model.result().numerical("int_vol").set("expr", "1");
                model.result().numerical("int_vol").set("unit", "m^3");
                double vol_m3 = model.result().numerical("int_vol").computeResult()[0][0][0];

                model.result().numerical("int_vol").set("unit", "nm^3");
                double vol_nm3 = model.result().numerical("int_vol").computeResult()[0][0][0];

                model.result().numerical("min_vol").selection().set(new int[]{d});
                model.result().numerical("min_vol").set("expr", "x");
                double x_min = model.result().numerical("min_vol").computeResult()[0][0][0];

                model.result().numerical("max_vol").selection().set(new int[]{d});
                model.result().numerical("max_vol").set("expr", "x");
                double x_max = model.result().numerical("max_vol").computeResult()[0][0][0];

                model.result().numerical("min_vol").set("expr", "y");
                double y_min = model.result().numerical("min_vol").computeResult()[0][0][0];

                model.result().numerical("max_vol").set("expr", "y");
                double y_max = model.result().numerical("max_vol").computeResult()[0][0][0];

                model.result().numerical("min_vol").set("expr", "z");
                double z_min = model.result().numerical("min_vol").computeResult()[0][0][0];

                model.result().numerical("max_vol").set("expr", "z");
                double z_max = model.result().numerical("max_vol").computeResult()[0][0][0];

                double relErr = Math.abs(vol_nm3 - thVolumes[i]) / thVolumes[i];
                String status = (relErr < 1e-4) ? "VERIFIED" : "DISCREPANCY";

                entityWriter.printf("Domain_%d,%s,%s,%s,%.6e,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2e,%s%n",
                    d, domNames[i], domMaterials[i], domPhysics[i], vol_m3, vol_nm3, thVolumes[i],
                    x_min, x_max, y_min, y_max, z_min, z_max, relErr, status);

                String logLine = String.format("Domain %d (%s): Vol = %.2f nm3 (SI: %.3e m3), X: [%.1f, %.1f], Y: [%.1f, %.1f], Z: [%.1f, %.1f] nm | %s",
                    d, domNames[i], vol_nm3, vol_m3, x_min, x_max, y_min, y_max, z_min, z_max, status);
                System.out.println(logLine);
                log.println(logLine);
            }

            // 8. AUDIT BOUNDARIES AND WRITE BOUNDARY SELECTION AUDIT CSV
            boundaryWriter.println("Boundary_ID,Boundary_Name,Orientation_Plane,Area_m2,Area_nm2,Theoretical_Area_nm2,X_min_nm,X_max_nm,Y_min_nm,Y_max_nm,Z_min_nm,Z_max_nm,Physical_Role,Status");

            // Evaluate key functional boundaries identified via box selections
            String[] bndKeys = new String[]{"sel_gr_bnd", "sel_gate_bnd", "sel_src_bnd", "sel_drn_bnd", "sel_bot_bnd", "sel_sub_bottom"};
            String[] bndNames = new String[]{"VO2_FE_Interface_Graphene", "FE_Gate_Interface", "Source_VO2_Contact_Interface", "VO2_Drain_Contact_Interface", "Substrate_VO2_Bottom_Interface", "Substrate_Bottom_HeatSink"};
            String[] bndPlanes = new String[]{"XY_Plane (z=5 nm)", "XY_Plane (z=10 nm)", "YZ_Plane (x=0 nm)", "YZ_Plane (x=50 nm)", "XY_Plane (z=0 nm)", "XY_Plane (z=-50 nm)"};
            String[] bndRoles = new String[]{"Graphene Monolayer (Thermal/Screening)", "Gate Electrode Boundary (V_G)", "Source Contact Boundary (V_S=0)", "Drain Contact Boundary (V_D)", "Dielectric Buffer Interface", "Ambient Heat Sink (T=300 K)"};
            double[] thAreas = new double[]{2500.0, 2500.0, 250.0, 250.0, 2500.0, 22500.0};

            for (int k = 0; k < bndKeys.length; k++) {
                int[] bnds = model.selection(bndKeys[k]).entities();
                String bndIdStr = Arrays.toString(bnds);

                model.result().numerical("int_surf").selection().named(bndKeys[k]);
                model.result().numerical("int_surf").set("expr", "1");
                model.result().numerical("int_surf").set("unit", "m^2");
                double area_m2 = model.result().numerical("int_surf").computeResult()[0][0][0];

                model.result().numerical("int_surf").set("unit", "nm^2");
                double area_nm2 = model.result().numerical("int_surf").computeResult()[0][0][0];

                model.result().numerical("min_surf").selection().named(bndKeys[k]);
                model.result().numerical("min_surf").set("expr", "x");
                double x_min = model.result().numerical("min_surf").computeResult()[0][0][0];

                model.result().numerical("max_surf").selection().named(bndKeys[k]);
                model.result().numerical("max_surf").set("expr", "x");
                double x_max = model.result().numerical("max_surf").computeResult()[0][0][0];

                model.result().numerical("min_surf").set("expr", "y");
                double y_min = model.result().numerical("min_surf").computeResult()[0][0][0];

                model.result().numerical("max_surf").set("expr", "y");
                double y_max = model.result().numerical("max_surf").computeResult()[0][0][0];

                model.result().numerical("min_surf").set("expr", "z");
                double z_min = model.result().numerical("min_surf").computeResult()[0][0][0];

                model.result().numerical("max_surf").set("expr", "z");
                double z_max = model.result().numerical("max_surf").computeResult()[0][0][0];

                double relAreaErr = Math.abs(area_nm2 - thAreas[k]) / thAreas[k];
                String bndStatus = (relAreaErr < 1e-4) ? "VERIFIED" : "DISCREPANCY";

                boundaryWriter.printf("\"%s\",%s,%s,%.6e,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,\"%s\",%s%n",
                    bndIdStr, bndNames[k], bndPlanes[k], area_m2, area_nm2, thAreas[k],
                    x_min, x_max, y_min, y_max, z_min, z_max, bndRoles[k], bndStatus);

                String bndLog = String.format("Boundary %s (%s): Area = %.2f nm2 (SI: %.3e m2) | X: [%.1f, %.1f], Y: [%.1f, %.1f], Z: [%.1f, %.1f] nm | %s",
                    bndIdStr, bndNames[k], area_nm2, area_m2, x_min, x_max, y_min, y_max, z_min, z_max, bndStatus);
                System.out.println(bndLog);
                log.println(bndLog);
            }

            // 9. VERIFY ACTUAL INTEGRATED HEAT POWER DENSITY IN VO2 DOMAIN
            model.result().numerical("int_vol").selection().named("sel_vo2_dom");
            model.result().numerical("int_vol").set("expr", "ht.Q");
            model.result().numerical("int_vol").set("unit", "uW");
            double P_actual_uW = model.result().numerical("int_vol").computeResult()[0][0][0];

            double P_expected_uW = 50.0;
            double heatRelErr = Math.abs(P_actual_uW - P_expected_uW) / P_expected_uW;

            log.println("\n--- HEAT-SOURCE NORMALIZATION AUDIT ---");
            log.println("Prescribed P_heat: " + P_expected_uW + " uW");
            log.println("VO2 Channel Volume: 1.25e-23 m^3 (12500 nm^3)");
            log.println("Volumetric Heat Density Q0: 4.00e18 W/m^3");
            log.println("Integrated Total Heat Source int(ht.Q) dV: " + P_actual_uW + " uW");
            log.println("Relative Error: " + heatRelErr);
            log.println("Gate 1 Verification Status: " + ((heatRelErr < 1e-6) ? "PASSED (VERIFIED)" : "FAILED"));

            System.out.printf("Heat-Source Normalization: Prescribed = %.2f uW, Actual Integrated = %.6f uW, RelErr = %.2e%n",
                P_expected_uW, P_actual_uW, heatRelErr);

            // 10. SAVE MPH MODEL
            model.save(mphPath);
            System.out.println("Audited geometry and model saved to: " + mphPath);
            log.println("Audited geometry and model saved to: " + mphPath);

            ModelUtil.clear();
            System.out.println("Gate 1 execution finished successfully.");
            log.println("Gate 1 execution finished successfully.");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
