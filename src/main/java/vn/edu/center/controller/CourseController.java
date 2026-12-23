package vn.edu.center.controller;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import vn.edu.center.entity.Course;
import vn.edu.center.service.CourseService;
import vn.edu.center.service.CourseService.CourseDetails;

@RestController
@RequestMapping("/api")
public class CourseController {
    private final CourseService catalog;

    private final vn.edu.center.service.CurrentUserService users;

    public CourseController(CourseService catalog, vn.edu.center.service.CurrentUserService users) {
        this.catalog = catalog;
        this.users = users;
    }


    @GetMapping("/catalog/courses")
    public List<Course> activeCourses(java.security.Principal principal) {
        return catalog.listCourses(false);
    }

    @GetMapping("/catalog/courses/{courseId}/classes")
    public List<CourseService.OpenClass> publicClasses(@PathVariable String courseId) {
        return catalog.listCourseOpenClasses(courseId);
    }

    @GetMapping("/training/courses/{courseId}/classes")
    public List<vn.edu.center.entity.Classroom> managedClasses(@PathVariable String courseId) {
        return catalog.listCourseClasses(courseId);
    }

    @GetMapping("/training/classes/{classId}/roster")
    public List<vn.edu.center.repository.EnrollmentRepository.ClassMember> roster(@PathVariable String classId) {
        return catalog.classRoster(classId);
    }

    @PostMapping("/training/courses/{courseId}/scheduled-classes")
    @ResponseStatus(HttpStatus.CREATED)
    public vn.edu.center.entity.Classroom createScheduledClass(java.security.Principal principal,
            @PathVariable String courseId, @Valid @RequestBody CourseService.ScheduledClassRequest request) {
        return catalog.createScheduledCourseClass(courseId, request, users.employeeId(principal));
    }

    @GetMapping("/training/courses")
    public List<Course> allCourses() {
        return catalog.listCourses(true);
    }

    @GetMapping("/training/courses/teacher-availability")
    public vn.edu.center.service.RoomSchedulingService.TeacherAvailability teacherAvailability(
            @RequestParam String teacherId,@RequestParam java.time.LocalDate startDate,
            @RequestParam java.time.LocalDate endDate,@RequestParam java.time.LocalTime startTime,
            @RequestParam java.time.LocalTime endTime,@RequestParam java.util.Set<java.time.DayOfWeek> days) {
        return catalog.teacherAvailability(teacherId,startDate,endDate,startTime,endTime,days);
    }

    @PostMapping("/training/courses")
    @ResponseStatus(HttpStatus.CREATED)
    public Course createCourse(@Valid @RequestBody CourseDetails request) {
        return catalog.createCourse(request);
    }

    @PutMapping("/training/courses/{courseId}")
    public Course updateCourse(@PathVariable String courseId, @Valid @RequestBody CourseDetails request) {
        return catalog.updateCourse(courseId, request);
    }

}
