package vn.edu.center.service;

import java.time.DayOfWeek;
import java.util.LinkedHashSet;
import java.util.Set;

/** Shared business rule for the three supported course schedule groups. */
public final class StudySchedule {
    private static final Set<Integer> MON_WED_FRI = Set.of(2, 4, 6);
    private static final Set<Integer> TUE_THU_SAT = Set.of(3, 5, 7);
    private static final Set<Integer> ALL_WEEK = Set.of(2, 3, 4, 5, 6, 7, 8);

    private StudySchedule() {}

    public static String requireShift(String shift) {
        if(shift==null || !Set.of("MORNING","AFTERNOON","EVENING").contains(shift))
            throw new IllegalArgumentException("Bắt buộc chọn ca sáng, ca chiều hoặc ca tối.");
        return shift;
    }

    public static Set<Integer> requirePreferredDays(Set<Integer> days) {
        if (days == null || !(days.equals(MON_WED_FRI) || days.equals(TUE_THU_SAT) || days.equals(ALL_WEEK))) {
            throw new IllegalArgumentException("Chọn một lịch học cố định: Thứ 2–4–6, Thứ 3–5–7 hoặc Cả tuần.");
        }
        return Set.copyOf(days);
    }

    public static Set<DayOfWeek> requireClassDays(Set<DayOfWeek> days) {
        if (days == null || days.isEmpty()) {
            throw new IllegalArgumentException("Chọn một nhóm lịch học cố định.");
        }
        var preferred = new LinkedHashSet<Integer>();
        for (DayOfWeek day : days) preferred.add(day.getValue() + 1);
        requirePreferredDays(preferred);
        return Set.copyOf(days);
    }

    public static String csv(Set<Integer> days) {
        return requirePreferredDays(days).stream().sorted().map(String::valueOf)
                .collect(java.util.stream.Collectors.joining(","));
    }
}
