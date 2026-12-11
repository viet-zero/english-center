package vn.edu.center.controller;

import java.time.LocalDateTime;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import vn.edu.center.service.CouponService;

@RestController
@RequestMapping("/api/admin/discounts")
public class CouponController {
    private final CouponService coupons;
    public CouponController(CouponService coupons) { this.coupons=coupons; }
    @GetMapping public List<Map<String,Object>> list() { return coupons.list(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public Map<String,String> create(@Valid @RequestBody Create body) {
        var created=coupons.create(body.name(),body.courseIds(),body.allCourses(),body.amount(),body.discountType(),
                body.startsAt(),body.expiresAt(),body.maxUses(),body.status());
        return Map.of("id",created.id(),"code",created.code());
    }
    @PutMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable String id,@Valid @RequestBody Update body) {
        coupons.update(id,body.startsAt(),body.expiresAt(),body.maxUses(),body.status());
    }
    public record Create(@NotBlank @Size(max=100) String name,Set<@NotBlank @Size(max=36) String> courseIds,boolean allCourses,
            @NotNull @Positive Integer amount,
            @Pattern(regexp="FIXED_AMOUNT|PERCENTAGE") String discountType,
            @NotNull LocalDateTime startsAt,@NotNull LocalDateTime expiresAt,@Positive Integer maxUses,
            @NotBlank @Pattern(regexp="ACTIVE|INACTIVE") String status) {}
    public record Update(@NotNull LocalDateTime startsAt,@NotNull LocalDateTime expiresAt,
            @Positive Integer maxUses,@NotBlank @Pattern(regexp="ACTIVE|INACTIVE") String status) {}
}
