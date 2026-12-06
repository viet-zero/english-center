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
        "10001,25,,2500", "10000,25,1500,1500", "2147483647,100,,2147483647"
    })
    void percentageUsesWholeDongAndOptionalCap(int tuition, int percent, Integer cap, int expected) {
        var sql = mock(JdbcTemplate.class, withSettings().mockMaker("mock-maker-subclass"));
        var coupon = new java.util.HashMap<String,Object>(Map.of(
                "id","coupon","course_id","course","code","SALE","amount",percent,
                "valid",true,"status","ACTIVE","max_uses",10,"discount_type","PERCENTAGE"));
        coupon.put("max_discount",cap);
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
}
