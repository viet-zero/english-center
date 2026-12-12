package vn.edu.center.controller;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import vn.edu.center.entity.Classroom;
import vn.edu.center.service.CourseService;
import vn.edu.center.service.CourseService.ClassDetails;
import vn.edu.center.service.CourseService.OpenClass;

@RestController
@RequestMapping("/api")
public class ClassController {
    private final CourseService catalog;

    public ClassController(CourseService catalog) {
        this.catalog = catalog;
    }

    @PutMapping("/training/classes/{classId}")
    public Classroom updateClass(@PathVariable String classId, @Valid @RequestBody ClassDetails request) {
        return catalog.updateClass(classId, request);
    }
}
