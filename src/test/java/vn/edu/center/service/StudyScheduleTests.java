package vn.edu.center.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.DayOfWeek;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StudyScheduleTests {
    @Test
    void acceptsOnlyTheThreeSupportedGroups() {
        assertEquals(Set.of(2, 4, 6), StudySchedule.requirePreferredDays(Set.of(2, 4, 6)));
        assertEquals(Set.of(3, 5, 7), StudySchedule.requirePreferredDays(Set.of(3, 5, 7)));
        assertEquals(Set.of(2, 3, 4, 5, 6, 7, 8),
                StudySchedule.requirePreferredDays(Set.of(2, 3, 4, 5, 6, 7, 8)));
    }

    @Test
    void rejectsPartialMixedAndEmptySelections() {
        assertThrows(IllegalArgumentException.class, () -> StudySchedule.requirePreferredDays(Set.of(2, 4)));
        assertThrows(IllegalArgumentException.class, () -> StudySchedule.requirePreferredDays(Set.of(2, 3, 4, 5, 6)));
        assertThrows(IllegalArgumentException.class, () -> StudySchedule.requirePreferredDays(Set.of()));
    }

    @Test
    void mapsTheFixedGroupsToCourseWeekdays() {
        assertEquals(Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                StudySchedule.requireClassDays(Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)));
    }
}
