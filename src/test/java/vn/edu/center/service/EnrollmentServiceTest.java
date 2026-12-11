package vn.edu.center.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import jakarta.validation.Validation;
import vn.edu.center.controller.StaffEnrollmentController;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.center.entity.Course;
import vn.edu.center.entity.Student;
import vn.edu.center.repository.ClassroomRepository;
import vn.edu.center.repository.CourseRepository;
import vn.edu.center.repository.EnrollmentRepository;
import vn.edu.center.repository.InvoiceItemRepository;
import vn.edu.center.repository.InvoiceRepository;
import vn.edu.center.repository.ModuleRepository;
import vn.edu.center.repository.StudentRepository;

class EnrollmentServiceTest {
    @Test
    void cashRegistrationLocksStudentBeforeCheckingForAnActiveQr() {
        var students = mockSubclass(StudentRepository.class);
        var courses = mockSubclass(CourseRepository.class);
        var sql = mockSubclass(JdbcTemplate.class);
        var student = new Student();
        student.setId("student");
        var course = new Course();
        course.setId("course");
        course.setStatus("ACTIVE");
        when(students.findLockedById("student")).thenReturn(Optional.of(student));
        when(courses.findLockedById("course")).thenReturn(Optional.of(course));
        when(sql.queryForObject(contains("provider='SEPAY'"), eq(Long.class), eq("student"), eq("course")))
                .thenReturn(1L);

        var service = new EnrollmentService(students, mockSubclass(ClassroomRepository.class), mockSubclass(ModuleRepository.class),
                courses, mockSubclass(EnrollmentRepository.class), mockSubclass(InvoiceRepository.class),
                mockSubclass(InvoiceItemRepository.class), sql, mockSubclass(NotificationService.class), mockSubclass(SePayClient.class),
                mockSubclass(CouponService.class));

        assertThrows(IllegalStateException.class, () -> service.openCounter("student", "course", null,
                "AFTERNOON", 3, "staff", false, Set.of(2, 4, 6), true));

        InOrder order = inOrder(students, courses, sql);
        order.verify(students).findLockedById("student");
        order.verify(courses).findLockedById("course");
        order.verify(sql).queryForObject(contains("provider='SEPAY'"), eq(Long.class), eq("student"), eq("course"));
    }
    @Test
    void staffRegistrationRequiresShiftDaysAndPaymentMethod() {
        var request = new StaffEnrollmentController.CounterRegistration("student", "course", null,
                null, null, null, false, Set.of(), null, null, null);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var fields = factory.getValidator().validate(request).stream()
                    .map(error -> error.getPropertyPath().toString()).collect(Collectors.toSet());
            assertTrue(fields.containsAll(Set.of("preferredShift", "preferredDays", "method")), fields.toString());
        }
    }
    private static <T> T mockSubclass(Class<T> type) {
        return mock(type, withSettings().mockMaker("mock-maker-subclass"));
    }
}