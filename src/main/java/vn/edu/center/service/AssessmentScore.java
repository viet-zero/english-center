package vn.edu.center.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Set;

public final class AssessmentScore {
    private AssessmentScore() {}

    public static void entrance(BigDecimal value) { entrance("GENERAL_10",value); }
    public static void entrance(String model,BigDecimal value) {
        try { threshold(model,value); }
        catch(IllegalArgumentException invalid) {
            throw new IllegalArgumentException("Điểm đầu vào không hợp lệ: "+("TOEIC_LR".equals(model)?"TOEIC 10–990, bước 5.":"IELTS".equals(model)?"IELTS 0–9, bước 0,5.":"Thang 10: 0–10, tối đa 2 chữ số thập phân."));
        }
    }

    public static void threshold(String model, BigDecimal value) {
        if(value==null) throw new IllegalArgumentException("Cần nhập ngưỡng đạt.");
        boolean toeic="TOEIC_LR".equals(model), ielts="IELTS".equals(model);
        if(!toeic && !ielts && !"GENERAL_10".equals(model)) throw new IllegalArgumentException("Thang điểm không hợp lệ.");
        var step=toeic?BigDecimal.valueOf(5):ielts?new BigDecimal("0.5"):new BigDecimal("0.01");
        if(value.compareTo(BigDecimal.valueOf(toeic?10:0))<0 || value.compareTo(BigDecimal.valueOf(toeic?990:ielts?9:10))>0 || value.remainder(step).signum()!=0)
            throw new IllegalArgumentException("Ngưỡng đạt không hợp lệ cho thang điểm đã chọn.");
    }
    public static BigDecimal calculate(String model, Map<String,BigDecimal> scores) {
        if (scores == null) throw new IllegalArgumentException("Chưa nhập điểm.");
        Set<String> required = switch (model) {
            case "IELTS" -> Set.of("listening","reading","writing","speaking");
            case "TOEIC_LR" -> Set.of("listening","reading");
            case "GENERAL_10", "LEGACY" -> Set.of("score");
            default -> throw new IllegalArgumentException("Thang điểm không hợp lệ.");
        };
        if (!required.equals(scores.keySet())) throw new IllegalArgumentException("Cần nhập đủ thành phần điểm theo chương trình.");
        BigDecimal sum = BigDecimal.ZERO;
        for (var score : scores.values()) {
            boolean toeic = model.equals("TOEIC_LR"), ielts = model.equals("IELTS");
            var step = toeic ? BigDecimal.valueOf(5) : ielts ? new BigDecimal("0.5") : new BigDecimal("0.01");
            if (score == null || score.compareTo(BigDecimal.valueOf(toeic ? 5 : 0)) < 0
                    || score.compareTo(BigDecimal.valueOf(toeic ? 495 : ielts ? 9 : 10)) > 0
                    || score.remainder(step).signum() != 0) throw new IllegalArgumentException("Điểm ngoài giới hạn hoặc sai bước điểm.");
            sum = sum.add(score);
        }
        return model.equals("IELTS") ? sum.divide(BigDecimal.valueOf(2),0,RoundingMode.HALF_UP)
                .divide(BigDecimal.valueOf(2)) : sum;
    }
}
