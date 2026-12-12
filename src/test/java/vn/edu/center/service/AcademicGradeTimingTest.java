package vn.edu.center.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class AcademicGradeTimingTest {
    private JdbcTemplate sql;
    private BusinessTimeService time;
    private AcademicService service;
    private final LocalDateTime end=LocalDateTime.of(2026,12,12,16,30);

    @BeforeEach void setUp() {
        sql=mock(JdbcTemplate.class,withSettings().mockMaker("mock-maker-subclass"));
        time=mock(BusinessTimeService.class,withSettings().mockMaker("mock-maker-subclass"));
        service=new AcademicService(sql,mock(NotificationService.class,withSettings().mockMaker("mock-maker-subclass")));
        ReflectionTestUtils.setField(service,"businessTime",time);
        when(sql.queryForList(contains("SELECT finalized_at"),eq("class"),eq("teacher")))
                .thenReturn(List.of(Map.of("status","OPEN")));
        when(sql.queryForList(contains("SELECT id FROM dang_ky_hoc"),eq(String.class),eq("enrollment"),eq("class")))
                .thenReturn(List.of("enrollment"));
        when(sql.queryForList(contains("SELECT ends_at FROM lich_thi"),eq(LocalDateTime.class),eq("exam"),eq("class")))
                .thenReturn(List.of(end));
        when(sql.queryForObject(contains("SELECT grading_model"),eq(String.class),eq("class"))).thenReturn("GENERAL_10");
    }
    private void save() {service.grade("teacher","class","exam","enrollment",Map.of("score",BigDecimal.ZERO));}

    @Test void futureExamReportsBusinessConditionNotPermissionAndDoesNotWrite() {
        when(time.now("class")).thenReturn(end.minusSeconds(1));
        var error=assertThrows(IllegalStateException.class,this::save);
        assertTrue(error.getMessage().contains("Kỳ thi chưa kết thúc"));
        verify(sql,never()).update(anyString(),any(Object[].class));
    }
    @Test void gradeZeroCanBeSavedExactlyAtExamEnd() {
        when(time.now("class")).thenReturn(end);
        assertDoesNotThrow(this::save);
        verify(sql).update(contains("INSERT INTO diem_thi"),eq("exam"),eq("enrollment"),eq(BigDecimal.ZERO),
                isNull(),isNull(),isNull(),isNull());
    }
    @Test void foreignExamRemainsForbiddenAndDoesNotWrite() {
        when(sql.queryForList(contains("SELECT ends_at FROM lich_thi"),eq(LocalDateTime.class),eq("exam"),eq("class")))
                .thenReturn(List.of());
        var error=assertThrows(ResponseStatusException.class,this::save);
        assertEquals(HttpStatus.FORBIDDEN,error.getStatusCode());
        verify(sql,never()).update(anyString(),any(Object[].class));
    }
    @Test void anotherTeacherStillCannotSaveEvenAfterExamEnd() {
        when(sql.queryForList(contains("SELECT finalized_at"),eq("class"),eq("teacher"))).thenReturn(List.of());
        var error=assertThrows(ResponseStatusException.class,this::save);
        assertEquals(HttpStatus.FORBIDDEN,error.getStatusCode());
        verify(sql,never()).update(anyString(),any(Object[].class));
    }
}
