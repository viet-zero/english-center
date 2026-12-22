package vn.edu.center;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.center.service.EnrollmentService;
import vn.edu.center.service.StaffEnrollmentService;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
class EnglishCenterApplicationTests {

    @DynamicPropertySource
    static void qaDataSource(DynamicPropertyRegistry properties) {
        String url = System.getenv("SPRING_DATASOURCE_URL");
        String username = System.getenv("SPRING_DATASOURCE_USERNAME");
        String password = System.getenv("SPRING_DATASOURCE_PASSWORD");
        if (url != null && !url.isBlank()) properties.add("spring.datasource.url", () -> url);
        if (username != null && !username.isBlank()) properties.add("spring.datasource.username", () -> username);
        if (password != null) properties.add("spring.datasource.password", () -> password);
    }

	@Test
	void contextLoads() {
	}

    @Autowired JdbcTemplate sql;
    @Autowired StaffEnrollmentService placement;

    @Test
    @Transactional
    void placementOverviewIncludesHistoryButCountsRegistrationsAndOnlyCurrentIntakeSeats() {
        var before = totals(placement.placementOverview());
        String prefix = UUID.randomUUID().toString().substring(0, 8);
        String course = prefix + "-course";
        sql.update("INSERT INTO khoa_hoc(id,name,tuition) VALUES (?, 'Placement overview QA',100000)", course);
        String teacher = prefix + "-teacher";
        String learner = prefix + "-student";
        sql.update("INSERT INTO nguoi_dung(id,full_name) VALUES (?, 'Teacher'), (?, 'Learner')", teacher, learner);
        sql.update("INSERT INTO nhan_vien(id,user_id,employee_code) VALUES (?,?,?)", teacher, teacher, teacher);
        sql.update("INSERT INTO hoc_vien(id,user_id,student_code) VALUES (?,?,?)", learner, learner, learner);
        for (String suffix : List.of("closed", "cancelled", "open")) {
            String id = prefix + "-" + suffix;
            sql.update("""
                    INSERT INTO lop_hoc(id,course_id,teacher_id,class_code,start_date,end_date,max_students,status)
                    VALUES (?,?,?,?,CURRENT_DATE-INTERVAL 10 DAY,CURRENT_DATE-INTERVAL 2 DAY,10,?)
                    """, id, course, teacher, id, suffix.toUpperCase(java.util.Locale.ROOT));
            if (!suffix.equals("cancelled")) {
                sql.update("""
                        INSERT INTO dang_ky_hoc(id,student_id,class_id,course_id,applied_tuition,status)
                        VALUES (?,?,?,?,0,'COMPLETED')
                        """, id, learner, id, course);
            }
        }
        String waiting = prefix + "-waiting";
        sql.update("""
                INSERT INTO dang_ky_hoc(id,student_id,course_id,applied_tuition,status)
                VALUES (?,?,?,0,'PAID_PENDING_ASSIGNMENT')
                """, waiting, learner, course);
        sql.update("INSERT INTO hoa_don(id,student_id,enrollment_id,tuition_amount,total_due,total_paid,status) VALUES (?,?,?,0,0,0,'PAID')",
                waiting, learner, waiting);
        String classId = prefix + "-closed";
        sql.update("""
                INSERT INTO lich_su_xep_lop(enrollment_id,to_class_id,employee_id,action) VALUES (?,?,?,'ASSIGN')
                """, classId, classId, teacher);

        var after = totals(placement.placementOverview());
        assertThat(after.get("classes").longValue()).isEqualTo(before.get("classes").longValue() + 3);
        assertThat(after.get("waiting").longValue()).isEqualTo(before.get("waiting").longValue() + 1);
        assertThat(after.get("assigned").longValue()).isEqualTo(before.get("assigned").longValue() + 2);
        assertThat(after.get("seats").longValue()).isEqualTo(before.get("seats").longValue());
        assertThat(placement.openClasses(course, true)).noneMatch(row -> classId.equals(row.get("id")));
        var history = placement.placementHistory(classId, null);
        assertThat(history).singleElement().satisfies(row -> assertThat(row.get("action")).isEqualTo("ASSIGN"));
        assertThat(placement.placementHistory(classId, ((Number) history.getFirst().get("id")).longValue())).isEmpty();
    }

    @Autowired EnrollmentService enrollments;

    @Test
    @Transactional
    void conflictingCourseRequiresAnAlternativeSchedule() {
        String prefix = UUID.randomUUID().toString().substring(0, 8);
        String student = prefix + "-student";
        String first = prefix + "-a";
        String next = prefix + "-b";
        String third = prefix + "-c";
        var days = Set.of(2, 4, 6);
        sql.update("INSERT INTO nguoi_dung(id,full_name) VALUES (?, 'Learner')", student);
        sql.update("INSERT INTO hoc_vien(id,user_id,student_code) VALUES (?,?,?)", student, student, student);
        for (String course : List.of(first, next, third)) {
            sql.update("INSERT INTO khoa_hoc(id,name,tuition) VALUES (?,?,100000)", course, "Course " + course);
        }
        var original = enrollments.openStudentPayment(student, first, null, null, "MORNING", days, true);
        var preview = enrollments.checkSchedule(student, next, "MORNING", days);
        assertThat(preview.conflicts()).containsExactly(new EnrollmentService.Conflict(first, "Course " + first));
        assertThat(enrollments.checkSchedule(student, next, "AFTERNOON", days).conflicts()).isEmpty();
        assertThat(enrollments.checkSchedule(student, next, "MORNING", Set.of(3, 5, 7)).conflicts()).isEmpty();

        assertThatThrownBy(() ->
                enrollments.openStudentPayment(student, next, null, null, "MORNING", days, true))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Course " + first);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM don_thanh_toan WHERE student_id=?", Integer.class, student)).isOne();
        var afternoon = enrollments.openStudentPayment(student, next, null, null, "AFTERNOON", days, true);
        assertThat(enrollments.checkSchedule(student, third, "MORNING", days).conflicts())
                .containsExactly(new EnrollmentService.Conflict(first, "Course " + first));
        assertThat(enrollments.checkSchedule(student, first, "MORNING", days).conflicts()).isEmpty();
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM don_thanh_toan WHERE student_id=?", Integer.class, student)).isEqualTo(2);

        sql.update("UPDATE don_thanh_toan SET status='CANCELLED' WHERE order_code=?", afternoon.orderCode());
        sql.update("UPDATE don_thanh_toan SET status='CANCELLED' WHERE order_code=?", original.orderCode());
        assertThat(enrollments.checkSchedule(student, third, "MORNING", days).conflicts()).isEmpty();
    }

    @Test
    @Transactional
    void placementBecomesAvailableAfterTheConflictingClassEnds() {
        String prefix = UUID.randomUUID().toString().substring(0, 8);
        String student = prefix + "-student";
        String teacher = prefix + "-teacher";
        String current = prefix + "-current";
        String later = prefix + "-later";
        var days = Set.of(2, 4, 6);
        var monday = java.time.LocalDate.now().plusWeeks(1).with(java.time.DayOfWeek.MONDAY);
        sql.update("INSERT INTO nguoi_dung(id,full_name) VALUES (?, 'Learner'), (?, 'Teacher')", student, teacher);
        sql.update("INSERT INTO hoc_vien(id,user_id,student_code) VALUES (?,?,?)", student, student, student);
        sql.update("INSERT INTO tai_khoan(id,user_id,username,password_hash) VALUES (?,?,?,'unused')", student, student, student);
        sql.update("INSERT INTO nhan_vien(id,user_id,employee_code) VALUES (?,?,?)", teacher, teacher, teacher);
        sql.update("INSERT INTO phong_hoc(id,name,capacity) VALUES (?,?,20)", prefix, prefix);
        for (String course : List.of(current, later)) {
            var day = course.equals(current) ? monday : monday.plusWeeks(2);
            sql.update("INSERT INTO khoa_hoc(id,name,tuition) VALUES (?,?,100000)", course, "Course " + course);
            sql.update("INSERT INTO lop_hoc(id,course_id,teacher_id,class_code,start_date,end_date,max_students) VALUES (?,?,?,?,?,?,20)",
                    course, course, teacher, course, day, day.plusDays(1));
            sql.update("INSERT INTO lich_hoc(id,class_id,room_id,lesson_date,start_time,end_time) VALUES (?,?,?,?,'08:30','11:30')",
                    course, course, prefix, day);
        }
        sql.update("INSERT INTO dang_ky_hoc(id,student_id,class_id,course_id,applied_tuition,status) VALUES (?,?,?,?,100000,'CONFIRMED')",
                current, student, current, current);
        assertThat(enrollments.checkSchedule(student, later, "MORNING", days).conflicts())
                .containsExactly(new EnrollmentService.Conflict(current, "Course " + current, current, monday.plusDays(1)));
        assertThatThrownBy(() -> enrollments.openStudentPayment(student,later,null,null,"MORNING",days,true))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("trùng");
        for (boolean cash : List.of(true, false)) {
            assertThatThrownBy(() -> placement.openCounter(student,later,null,"MORNING",3,teacher,false,days,cash))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("trùng").hasMessageContaining(current);
        }
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM don_thanh_toan WHERE student_id=?",Integer.class,student)).isZero();
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM hoa_don WHERE student_id=?",Integer.class,student)).isZero();

        sql.update("UPDATE dang_ky_hoc SET status='COMPLETED' WHERE id=?", current);
        assertThat(enrollments.checkSchedule(student,later,"MORNING",days).conflicts()).isEmpty();
        assertThat(enrollments.openStudentPayment(student,later,null,null,"MORNING",days,true)).isNotNull();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Number> totals(Map<String, Object> overview) {
        return (Map<String, Number>) overview.get("totals");
    }
}
