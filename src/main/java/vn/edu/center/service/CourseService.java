package vn.edu.center.service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.validation.constraints.*;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.center.entity.Classroom;
import vn.edu.center.entity.Course;
import vn.edu.center.entity.Module;
import vn.edu.center.repository.*;

@Service
@Transactional(readOnly = true)
public class CourseService {
    private final CourseRepository courses;
    private final ModuleRepository modules;
    private final ClassroomRepository classes;
    private final EmployeeRepository employees;
    private final EnrollmentRepository enrollments;

    private final RoomSchedulingService scheduling;
    private final StudentRequestService studentRequests;

    public CourseService(CourseRepository courses, ModuleRepository modules,
            ClassroomRepository classes, EmployeeRepository employees, EnrollmentRepository enrollments, RoomSchedulingService scheduling,
            StudentRequestService studentRequests) {
        this.courses = courses;
        this.modules = modules;
        this.classes = classes;
        this.employees = employees;
        this.enrollments = enrollments;
        this.scheduling = scheduling;
        this.studentRequests = studentRequests;
    }

    public List<Course> listCourses(boolean includeInactive) {
        return includeInactive ? courses.findAll(Sort.by("name")) : courses.findAllByStatusAndCatalogListedTrueOrderByName("ACTIVE");
    }

    public List<Module> listModules(String courseId, boolean includeInactive) {
        Course course = findCourse(courseId);
        if (includeInactive) {
            return modules.findAllByCourseIdOrderBySequenceNumber(courseId);
        }
        if (!"ACTIVE".equals(course.getStatus())) {
            throw notFound("Course");
        }
        return modules.findAllByCourseIdAndStatusOrderBySequenceNumber(courseId, "ACTIVE");
    }

    public List<Classroom> listManagedClasses(String moduleId) {
        findModule(moduleId);
        return classes.findAllByModuleIdOrderByStartDateAscClassCodeAsc(moduleId);
    }

    public List<OpenClass> listOpenClasses(String moduleId) {
        return openClasses(courses.findOpenClasses(moduleId,null));
    }

    public List<OpenClass> listCourseOpenClasses(String courseId) {
        return openClasses(courses.findOpenClasses(null,courseId));
    }

    public List<Classroom> listCourseClasses(String courseId) {
        var rows = listModules(courseId,true).stream()
                .flatMap(module -> listManagedClasses(module.getId()).stream())
                .sorted(java.util.Comparator.comparing(Classroom::getStartDate).thenComparing(Classroom::getClassCode))
                .toList();
        if (!rows.isEmpty()) {
            var counts = enrollments.countByClasses(rows.stream().map(Classroom::getId).toList()).stream()
                    .collect(Collectors.toMap(EnrollmentRepository.ClassEnrollmentCount::getClassId,
                            EnrollmentRepository.ClassEnrollmentCount::getTotal));
            rows.forEach(row -> row.setEnrolledCount(counts.getOrDefault(row.getId(), 0L)));
        }
        return rows;
    }

    public List<EnrollmentRepository.ClassMember> classRoster(String classId) {
        if (!classes.existsById(classId)) throw notFound("Class");
        return enrollments.classRoster(classId);
    }

    @Transactional
    private Classroom createCourseClass(String courseId,ClassRequest request) {
        var course = courses.findLockedById(courseId).orElseThrow(() -> notFound("Course"));
        requireActive(course);
        var legacy = modules.findAllByCourseIdOrderBySequenceNumber(courseId);
        var container=legacy.stream().filter(item -> "ACTIVE".equals(item.getStatus())).findFirst()
                .orElseGet(() -> createModule(courseId, new ModuleRequest(
                        legacy.stream().mapToInt(Module::getSequenceNumber).max().orElse(0)+1,
                        new ModuleDetails(course.getName(),BigDecimal.ZERO,course.getDurationHours() == null ? 1 : course.getDurationHours(),CatalogStatus.ACTIVE))));
        return createClass(container.getId(),request);
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED, timeout = 20)
    public Classroom createScheduledCourseClass(String courseId, ScheduledClassRequest request, String employeeId) {
        ClassRequest classroom = request.classroom();
        if (!request.endTime().isAfter(request.startTime())) {
            throw new IllegalArgumentException("Giờ kết thúc phải sau giờ bắt đầu.");
        }
        var dates = RoomSchedulingService.lessonDates(classroom.startDate(), classroom.endDate(), request.days());
        Classroom created = createCourseClass(courseId, classroom);
        for (LocalDate day : dates) {
            scheduling.schedule(created.getId(), request.roomId(), day, request.startTime(), request.endTime(), employeeId);
        }
        return created;
    }

    public record ScheduledClassRequest(@NotNull @jakarta.validation.Valid ClassRequest classroom,
            @NotBlank @Size(max = 36) String roomId, @NotNull LocalTime startTime, @NotNull LocalTime endTime,
            @NotEmpty java.util.Set<@NotNull DayOfWeek> days) {}

    private List<OpenClass> openClasses(List<CourseRepository.OpenClassRow> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<String, List<Lesson>> lessons = courses.findLessons(rows.stream().map(CourseRepository.OpenClassRow::getId).toList())
                .stream().collect(Collectors.groupingBy(CourseRepository.LessonRow::getClassId,
                        Collectors.mapping(row -> new Lesson(row.getLessonDate(), row.getStartTime(),
                                row.getEndTime(), row.getRoomName()), Collectors.toList())));
        return rows.stream().map(row -> new OpenClass(row.getId(), row.getClassCode(), row.getTeacherName(),
                row.getStartDate(), row.getEndDate(), row.getTuition(), Math.max(0, row.getRemainingSeats()),
                lessons.getOrDefault(row.getId(), List.of()))).toList();
    }

    @Transactional
    public Course createCourse(CourseDetails request) {
        if (request.tuition()==null || request.tuition().signum()<=0 || request.durationHours()==null
                || request.entryScore()==null || request.passScore()==null) {
            throw new IllegalStateException("Nhập thời lượng, học phí chuẩn, điểm đầu vào và ngưỡng điểm đạt.");
        }
        Course course = new Course();
        course.setId(newId());
        course.setCourseCode("KH-"+course.getId().replace("-","").substring(0,20).toUpperCase(java.util.Locale.ROOT));
        return saveCourse(course, request);
    }

    @Transactional
    public Course updateCourse(String courseId, CourseDetails request) {
        var course = courses.findLockedById(courseId).orElseThrow(() -> notFound("Course"));
        if (request.status() == CatalogStatus.INACTIVE && "ACTIVE".equals(course.getStatus())) {
            long count = courses.activeClassCount(courseId);
            if (count > 0) throw new IllegalStateException("Không thể ngừng đăng ký. Khóa học đang có " + count + " lớp đang mở đăng ký hoặc đang học.");
            studentRequests.queueCourseRefunds(courseId);
        }
        return saveCourse(course, request);
    }

    private Course saveCourse(Course course, CourseDetails request) {
        course.setName(request.name().strip());
        course.setDescription(request.description());
        course.setStatus(request.status().name());
        if (request.tuition()!=null) course.setTuition(request.tuition());
        if (request.courseCode()!=null && !request.courseCode().isBlank()) {
            course.setCourseCode(request.courseCode().strip().toUpperCase(java.util.Locale.ROOT));
        }
        if (request.durationHours()!=null) course.setDurationHours(request.durationHours());
        if (request.entryScore()!=null) course.setEntryScore(request.entryScore());
        if (request.passScore()!=null) course.setPassScore(request.passScore());
        return courses.saveAndFlush(course);
    }

    @Transactional
    public Module createModule(String courseId, ModuleRequest request) {
        findCourse(courseId);
        Module module = new Module();
        module.setId(newId());
        module.setCourseId(courseId);
        module.setSequenceNumber(request.sequenceNumber());
        return saveModule(module, request.details());
    }

    @Transactional
    public Module updateModule(String moduleId, ModuleDetails request) {
        return saveModule(findModule(moduleId), request);
    }

    private Module saveModule(Module module, ModuleDetails request) {
        module.setName(request.name().strip());
        module.setTuition(request.tuition());
        module.setDurationHours(request.durationHours());
        module.setStatus(request.status().name());
        return modules.saveAndFlush(module);
    }

    @Transactional
    private Classroom createClass(String moduleId, ClassRequest request) {
        Course course = findCourse(findModule(moduleId).getCourseId());
        if (employees.countActiveTeacher(request.teacherId()) == 0) {
            throw new IllegalStateException("An active teacher is required");
        }
        if (request.startDate().isBefore(LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")))) {
            throw new IllegalArgumentException("Ngày bắt đầu phải từ hôm nay trở đi.");
        }
        if (!request.endDate().isAfter(request.startDate())) {
            throw new IllegalArgumentException("Ngày kết thúc phải sau ngày bắt đầu.");
        }
        Classroom classroom = new Classroom();
        classroom.setId(newId());
        classroom.setModuleId(moduleId);
        classroom.setTeacherId(request.teacherId());
        classroom.setClassCode("LH-" + classroom.getId().replace("-", "").substring(0, 20)
                .toUpperCase(java.util.Locale.ROOT));
        classroom.setStartDate(request.startDate());
        classroom.setEndDate(request.endDate());
        if (course.getPassScore()!=null) classroom.setCompletionPassScore(course.getPassScore());
        return saveClass(classroom, request.details());
    }

    @Transactional
    public Classroom updateClass(String classId, ClassDetails request) {
        Classroom initial = classes.findById(classId).orElseThrow(() -> notFound("Class"));
        String courseId = findModule(initial.getModuleId()).getCourseId();
        requireActive(courses.findLockedById(courseId).orElseThrow(() -> notFound("Course")));
        Classroom classroom = classes.findLockedById(classId).orElseThrow(() -> notFound("Class"));
        if (request.status()==ClassStatus.CANCELLED) {
            if ("CANCELLED".equals(classroom.getStatus())) return classroom;
            if (classroom.getFinalizedAt()!=null) throw new IllegalStateException("Lớp đã chốt kết quả.");
            scheduling.releaseCancelledClass(classId);
            classroom.setStatus("CANCELLED");
            return classes.saveAndFlush(classroom);
        }
        if ("CANCELLED".equals(classroom.getStatus())) throw new IllegalStateException("Lớp đã hủy.");
        if (classroom.getFinalizedAt()!=null) throw new IllegalStateException("Lớp đã chốt kết quả.");
        if ("CLOSED".equals(classroom.getStatus()) && request.status()!=ClassStatus.CLOSED && !scheduling.hasLessons(classId)) {
            throw new IllegalStateException("Phải xếp lịch học trước khi mở lại lớp.");
        }
        if (enrollments.countOccupiedSeats(classId) > request.maxStudents()) {
            throw new IllegalStateException("Capacity cannot be lower than occupied seats");
        }
        return saveClass(classroom, request);
    }

    private Classroom saveClass(Classroom classroom, ClassDetails request) {
        if (request.status()==ClassStatus.CANCELLED) throw new IllegalArgumentException("Không thể tạo lớp với trạng thái đã hủy.");
        classroom.setMaxStudents(request.maxStudents());
        classroom.setStatus(request.status().name());
        return classes.saveAndFlush(classroom);
    }

    private void requireActive(Course course) {
        if (!"ACTIVE".equals(course.getStatus())) throw new IllegalStateException("Khóa học đã ngừng đăng ký.");
    }

    private Course findCourse(String id) {
        return courses.findById(id).orElseThrow(() -> notFound("Course"));
    }

    private Module findModule(String id) {
        return modules.findById(id).orElseThrow(() -> notFound("Module"));
    }

    private static ResponseStatusException notFound(String entity) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, entity + " not found");
    }

    private static String newId() {
        return UUID.randomUUID().toString();
    }

    public enum CatalogStatus { ACTIVE, INACTIVE }
    public enum ClassStatus { OPEN, IN_PROGRESS, CLOSED, CANCELLED }

    public record CourseDetails(@NotBlank @Size(max = 150) String name,
            @Size(max = 5000) String description, @NotNull CatalogStatus status,
            @DecimalMin("0") @DecimalMax("2147483647") @Digits(integer=10,fraction=0) BigDecimal tuition,
            @Pattern(regexp="[A-Za-z0-9_-]{1,30}") String courseCode, @Positive Integer durationHours,
            @DecimalMin("0") @DecimalMax("10") @Digits(integer=2,fraction=2) BigDecimal entryScore,
            @DecimalMin("0") @DecimalMax("10") @Digits(integer=2,fraction=2) BigDecimal passScore) {}

    public record ModuleDetails(@NotBlank @Size(max = 150) String name,
            @NotNull @DecimalMin("0") @Digits(integer = 13, fraction = 2) BigDecimal tuition,
            @NotNull @Positive Integer durationHours, @NotNull CatalogStatus status) {}

    public record ModuleRequest(@NotNull @Positive Integer sequenceNumber,
            @NotNull @jakarta.validation.Valid ModuleDetails details) {}

    public record ClassDetails(@NotNull @Positive Integer maxStudents, @NotNull ClassStatus status) {}

    public record ClassRequest(@NotBlank @Size(max = 36) String teacherId,
            @Size(max = 30) String classCode, @NotNull LocalDate startDate,
            @NotNull LocalDate endDate, @NotNull @jakarta.validation.Valid ClassDetails details) {}

    public record OpenClass(String id, String classCode, String teacherName, LocalDate startDate,
            LocalDate endDate, BigDecimal tuition, long remainingSeats, List<Lesson> lessons) {}

    public record Lesson(LocalDate date, LocalTime startTime, LocalTime endTime, String roomName) {}
}
