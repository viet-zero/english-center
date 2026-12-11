package vn.edu.center.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class RetentionMath {
    private RetentionMath() {}

    record Allocation(BigDecimal offset, BigDecimal amountDue, BigDecimal remaining) {}

    static Allocation allocate(BigDecimal balance, BigDecimal tuition) {
        if (balance == null || balance.signum() < 0 || tuition == null || tuition.signum() < 0)
            throw new IllegalArgumentException("Số dư bảo lưu hoặc học phí không hợp lệ.");
        BigDecimal offset = balance.min(tuition).setScale(2, RoundingMode.DOWN);
        BigDecimal amountDue = tuition.subtract(offset).setScale(2, RoundingMode.DOWN);
        BigDecimal remaining = balance.subtract(offset).setScale(2, RoundingMode.DOWN);
        return new Allocation(offset, amountDue, remaining);
    }

    static BigDecimal retainedValue(BigDecimal actualPaid,long totalLessons,long elapsedLessons) {
        if (actualPaid==null || actualPaid.signum()<0 || totalLessons<=0 || elapsedLessons<0 || elapsedLessons>totalLessons)
            throw new IllegalArgumentException("Dữ liệu học phí hoặc số buổi không hợp lệ.");
        return actualPaid.multiply(BigDecimal.valueOf(totalLessons-elapsedLessons))
                .divide(BigDecimal.valueOf(totalLessons),0,RoundingMode.DOWN);
    }

    static boolean withinElapsedLimit(long totalLessons,long elapsedLessons,int maxPercent) {
        if (totalLessons<=0 || elapsedLessons<0 || elapsedLessons>totalLessons || maxPercent<1 || maxPercent>50)
            return false;
        return elapsedLessons*100L<=totalLessons*(long)maxPercent;
    }
}
