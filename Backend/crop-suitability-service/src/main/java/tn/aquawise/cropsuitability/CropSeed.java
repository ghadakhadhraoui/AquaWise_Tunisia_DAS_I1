package tn.aquawise.cropsuitability;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/** Reference schedules from FAO-56, Chapter 6, Tables 11 and 12. Values the team did not read in a source stay empty. */
@Component
class CropSeed implements ApplicationRunner {
    private static final int VERSION = 1;
    private final CropRepository crops;
    private final KcRepository stages;

    CropSeed(CropRepository crops, KcRepository stages) { this.crops = crops; this.stages = stages; }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        add("TOMATO", "Tomato", "4,5", new int[]{30, 40, 45, 30}, new String[]{"0.60", "1.15", "0.80"},
                new String[]{"20", "27", "7", "35", "5.0", "7.5"}, "ECOCROP tomato sheet",
                "Kc end 0.80 is a team choice inside the FAO range 0.70-0.90. Not checked for Tunisia.");
        add("BELL_PEPPER", "Bell pepper", "4,5,6", new int[]{30, 35, 40, 20}, new String[]{"0.60", "1.05", "0.90"},
                null, "No ecology source read yet", "First stage of 30 days is a team choice (FAO gives 25 or 30). Not checked for Tunisia.");
        add("CARROT", "Carrot", "2,3", new int[]{30, 40, 60, 20}, new String[]{"0.70", "1.05", "0.95"},
                null, "No verified local ecology limits", "Mediterranean February/March schedule. Initial Kc uses the small vegetable group.");
        add("LETTUCE", "Lettuce", "4", new int[]{20, 30, 15, 10}, new String[]{"0.70", "1.00", "0.95"},
                null, "No verified local ecology limits", "Mediterranean April schedule. Initial Kc uses the small vegetable group.");
        add("CELERY", "Celery", "4", new int[]{25, 40, 45, 15}, new String[]{"0.70", "1.05", "1.00"},
                null, "No verified local ecology limits", "Mediterranean April schedule. Initial Kc uses the small vegetable group.");
    }

    private void add(String code, String name, String months, int[] days, String[] kc, String[] ecology, String ecologySource, String note) {
        if (crops.findByCode(code).isPresent()) return;
        String source = "FAO-56 Tables 11 and 12";
        // A crop with this name can already exist: complete it instead of creating a second one.
        var crop = crops.findByNameIgnoreCase(name).orElseGet(() -> new CropProfile(name, source));
        crop.code = code;
        crop.plantingMonths = months;
        crop.stageIniDays = days[0]; crop.stageDevDays = days[1]; crop.stageMidDays = days[2]; crop.stageLateDays = days[3];
        crop.kcIni = new BigDecimal(kc[0]); crop.kcMid = new BigDecimal(kc[1]); crop.kcEnd = new BigDecimal(kc[2]);
        if (ecology != null) {
            crop.tempOptMinC = new BigDecimal(ecology[0]); crop.tempOptMaxC = new BigDecimal(ecology[1]);
            crop.tempAbsMinC = new BigDecimal(ecology[2]); crop.tempAbsMaxC = new BigDecimal(ecology[3]);
            crop.phMin = new BigDecimal(ecology[4]); crop.phMax = new BigDecimal(ecology[5]);
        }
        crop.sourceStages = "FAO-56 Table 11"; crop.sourceKc = "FAO-56 Table 12"; crop.sourceEcology = ecologySource;
        crop.localNote = note;
        crop.version = VERSION;
        crop = crops.save(crop);
        for (var stage : new Object[][]{{"INITIAL", crop.kcIni}, {"MID", crop.kcMid}, {"LATE", crop.kcEnd}})
            if (stages.findByCropIdAndStageIgnoreCase(crop.id, (String) stage[0]).isEmpty())
                stages.save(new KcStage(crop.id, (String) stage[0], (BigDecimal) stage[1]));
    }
}
