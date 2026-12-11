package vn.edu.center.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EnrollmentRequest(@NotBlank @Size(max = 36) String classId,
        @Size(max=30) @jakarta.validation.constraints.Pattern(regexp="^$|[A-Za-z0-9_-]{3,30}") String couponCode,
        @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp="MORNING|AFTERNOON|EVENING") String preferredShift,
        @jakarta.validation.constraints.NotEmpty @jakarta.validation.constraints.Size(max=7)
        java.util.Set<@jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Min(2) @jakarta.validation.constraints.Max(8) Integer> preferredDays,
        java.util.Set<String> acceptedCourses) {}
