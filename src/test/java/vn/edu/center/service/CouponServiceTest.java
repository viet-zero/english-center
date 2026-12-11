package vn.edu.center.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class CouponServiceTest {
    @Test
    void sameStudentCannotReuseSharedCouponEvenWhenCampaignHasCapacity() {
        var sql=mock(JdbcTemplate.class,withSettings().mockMaker("mock-maker-subclass"));
        when(sql.queryForList(anyString(),eq("SAVE"))).thenReturn(List.of(Map.of(
                "id","coupon","course_id","course","amount",2000,"valid",true,"status","ACTIVE","max_uses",10)));
        when(sql.queryForObject(contains("student_id"),eq(Long.class),eq("coupon"),eq("student"))).thenReturn(1L);
        var service=new CouponService(sql);
        var failure=assertThrows(IllegalStateException.class,()->service.price("student","course",10000,"save"));
        assertTrue(failure.getMessage().contains("đã sử dụng"));
        verify(sql,never()).update(anyString(),any(Object[].class));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
        "10001,25,1500,2500", "10000,25,1500,2500", "2147483647,100,1,2147483647"
    })
    void percentageUsesConfiguredRateWithoutMaximumDiscountCap(int tuition, int percent, Integer legacyCap, int expected) {
        var sql = mock(JdbcTemplate.class, withSettings().mockMaker("mock-maker-subclass"));
        var coupon = new java.util.HashMap<String,Object>(Map.of(
                "id","coupon","course_id","course","code","SALE","amount",percent,
                "valid",true,"status","ACTIVE","max_uses",10,"discount_type","PERCENTAGE"));
        coupon.put("max_discount",legacyCap);
        when(sql.queryForList(anyString(),eq("SALE"))).thenReturn(List.of(coupon));
        when(sql.queryForObject(anyString(),eq(Long.class),eq("coupon"),eq("student"))).thenReturn(0L);
        when(sql.queryForObject(anyString(),eq(Long.class),eq("coupon"))).thenReturn(0L);
        var price = new CouponService(sql).price("student","course",tuition,"SALE");
        assertEquals(expected,price.discount());
        assertEquals(tuition-expected,price.due());
    }

    @Test
    void checkoutWithoutCouponRetainsTheOriginalTuitionAndDoesNotTouchUsage() {
        var sql=mock(JdbcTemplate.class,withSettings().mockMaker("mock-maker-subclass"));
        var pricing=new CouponService(sql).price("student","course",10000,null);
        assertEquals(10000,pricing.due());
        assertEquals(0,pricing.discount());
        assertNull(pricing.couponId());
        verifyNoInteractions(sql);
    }
    @Test
    void generatedCodesFollowTheDatabaseSequence() {
        var sql=mock(JdbcTemplate.class,withSettings().mockMaker("mock-maker-subclass"));
        when(sql.update(startsWith("UPDATE ma_giam_gia_code_sequence"))).thenReturn(1);
        when(sql.queryForObject("SELECT LAST_INSERT_ID()",Long.class)).thenReturn(1L);
        var now=java.time.LocalDateTime.now();
        var created=new CouponService(sql).create("Ưu đãi khai giảng",java.util.Set.of(),true,1000,"FIXED_AMOUNT",
                now,now.plusDays(1),null,"ACTIVE");
        assertEquals("GD_01",created.code());
        verify(sql).update(startsWith("UPDATE ma_giam_gia_code_sequence"));
    }

    @Test
    void eligibleCouponsAreFilteredAndReturnTheirDiscountAmount() {
        var sql=mock(JdbcTemplate.class,withSettings().mockMaker("mock-maker-subclass"));
        when(sql.queryForObject(contains("FROM hoc_vien"),eq(Integer.class),eq("student"))).thenReturn(1);
        when(sql.queryForList(startsWith("SELECT tuition"),eq("course")))
                .thenReturn(List.of(Map.of("tuition",java.math.BigDecimal.valueOf(10000))));
        var coupon=new java.util.HashMap<String,Object>();
        coupon.put("name","Ưu đãi khai giảng"); coupon.put("code","GD_01"); coupon.put("amount",25); coupon.put("discountType","PERCENTAGE");
        coupon.put("startsAt",java.time.LocalDateTime.now());
        coupon.put("expiresAt",java.time.LocalDateTime.now().plusDays(1));
        when(sql.queryForList(contains("FROM ma_giam_gia v"),eq("course"),eq("course"),eq("student")))
                .thenReturn(List.of(coupon));
        var eligible=new CouponService(sql).eligibleForStudent("student","course");
        assertEquals(1,eligible.size());
        assertEquals("GD_01",eligible.getFirst().get("code"));
        assertEquals("Ưu đãi khai giảng",eligible.getFirst().get("name"));
        assertEquals(2500,eligible.getFirst().get("discountAmount"));
    }
}
