package vn.edu.center.service;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class RetentionMathTest {
    @Test void retainedValueUsesActualPaidAmountAndRemainingLessonRatio() {
        assertEquals(new BigDecimal("60000"),RetentionMath.retainedValue(new BigDecimal("100000"),10,4));
    }

    @Test void retainedValueRoundsDownToWholeCurrencyUnit() {
        assertEquals(new BigDecimal("666"),RetentionMath.retainedValue(new BigDecimal("1000"),3,1));
    }

    @Test void exactlyHalfIsEligibleButMoreThanHalfIsNot() {
        assertTrue(RetentionMath.withinElapsedLimit(10,5,50));
        assertFalse(RetentionMath.withinElapsedLimit(10,6,50));
        assertTrue(RetentionMath.withinElapsedLimit(3,1,50));
    }

    @Test void invalidProgressOrMoneyIsRejected() {
        assertFalse(RetentionMath.withinElapsedLimit(0,0,50));
        assertThrows(IllegalArgumentException.class,() -> RetentionMath.retainedValue(BigDecimal.ONE,0,0));
        assertThrows(IllegalArgumentException.class,() -> RetentionMath.retainedValue(BigDecimal.ONE,5,6));
    }

    @Test void retentionOffsetCoversEqualHigherAndLowerNewTuition() {
        var equal=RetentionMath.allocate(new BigDecimal("100000"),new BigDecimal("100000"));
        assertEquals(new BigDecimal("100000.00"),equal.offset());
        assertEquals(new BigDecimal("0.00"),equal.amountDue());
        assertEquals(new BigDecimal("0.00"),equal.remaining());

        var tuitionHigher=RetentionMath.allocate(new BigDecimal("100000"),new BigDecimal("150000"));
        assertEquals(new BigDecimal("100000.00"),tuitionHigher.offset());
        assertEquals(new BigDecimal("50000.00"),tuitionHigher.amountDue());
        assertEquals(new BigDecimal("0.00"),tuitionHigher.remaining());

        var tuitionLower=RetentionMath.allocate(new BigDecimal("150000"),new BigDecimal("100000"));
        assertEquals(new BigDecimal("100000.00"),tuitionLower.offset());
        assertEquals(new BigDecimal("0.00"),tuitionLower.amountDue());
        assertEquals(new BigDecimal("50000.00"),tuitionLower.remaining());
    }

    @Test void retentionOffsetRejectsNegativeAmounts() {
        assertThrows(IllegalArgumentException.class,() -> RetentionMath.allocate(new BigDecimal("-1"),BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class,() -> RetentionMath.allocate(BigDecimal.ONE,new BigDecimal("-1")));
    }
}
