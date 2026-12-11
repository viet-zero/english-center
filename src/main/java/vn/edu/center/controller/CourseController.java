package vn.edu.center.controller;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import vn.edu.center.entity.Course;
import vn.edu.center.entity.Module;
import vn.edu.center.service.CourseService;
import vn.edu.center.service.CourseService.CourseDetails;
import vn.edu.center.service.CourseService.ModuleDetails;
import vn.edu.center.service.CourseService.ModuleRequest;

@RestController
@RequestMapping("/api")
public class CourseController {
    private final CourseService catalog;

    private final vn.edu.center.service.CurrentUserService users;

    public CourseController(CourseService catalog, vn.edu.center.service.CurrentUserService users) {
        this.catalog = catalog;
        this.users = users;
    }

    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.center.service.DemoScopeService demoScope;

    @GetMapping("/catalog/courses")
    public List<Course> activeCourses(java.security.Principal principal) {
        String dataset=demoScope.dataset("STUDENT",users.studentId(principal));
        return catalog.listCourses(false).stream().filter(c->java.util.Objects.equals(dataset,demoScope.dataset("COURSE",c.getId()))).toList();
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

    @GetMapping("/catalog/courses/{courseId}/modules")
    public List<Module> activeModules(@PathVariable String courseId) {
        return catalog.listModules(courseId, false);
    }

    @GetMapping("/training/courses")
    public List<Course> allCourses() {
        String actor=demoScope.actorDataset();
        return catalog.listCourses(true).stream().filter(c->actor==null||actor.equals(demoScope.dataset("COURSE",c.getId()))).toList();
    }

    @GetMapping("/training/courses/{courseId}/modules")
    public List<Module> allModules(@PathVariable String courseId) {
        return catalog.listModules(courseId, true);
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

    @PostMapping("/training/courses/{courseId}/modules")
    @ResponseStatus(HttpStatus.CREATED)
    public Module createModule(@PathVariable String courseId, @Valid @RequestBody ModuleRequest request) {
        return catalog.createModule(courseId, request);
    }

    @PutMapping("/training/modules/{moduleId}")
    public Module updateModule(@PathVariable String moduleId, @Valid @RequestBody ModuleDetails request) {
        return catalog.updateModule(moduleId, request);
    }
}
