package vn.edu.center.controller;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.center.service.CouponService;
import vn.edu.center.service.CurrentUserService;

@RestController
public class EligibleDiscountController {
    private final CouponService coupons;
    private final CurrentUserService users;

    public EligibleDiscountController(CouponService coupons,CurrentUserService users) {
        this.coupons=coupons;
        this.users=users;
    }

    @GetMapping("/api/enrollments/eligible-discounts")
    public List<Map<String,Object>> studentDiscounts(Principal principal,@RequestParam String courseId) {
        return coupons.eligibleForStudent(users.studentId(principal),courseId);
    }

    @GetMapping("/api/training/registrations/eligible-discounts")
    public List<Map<String,Object>> trainingDiscounts(Principal principal,@RequestParam String studentId,
            @RequestParam String courseId) {
        users.employeeId(principal);
        return coupons.eligibleForStudent(studentId,courseId);
    }
}
