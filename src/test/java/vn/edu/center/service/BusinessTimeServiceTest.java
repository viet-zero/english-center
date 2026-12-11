package vn.edu.center.service;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class BusinessTimeServiceTest {
 private final List<LocalDateTime[]> lessons=List.of(
  slot("2027-01-04T08:30","2027-01-04T11:30"),slot("2027-01-06T08:30","2027-01-06T11:30"),
  slot("2027-01-08T08:30","2027-01-08T11:30"),slot("2027-01-11T08:30","2027-01-11T11:30"),
  slot("2027-01-13T08:30","2027-01-13T11:30"),slot("2027-01-15T08:30","2027-01-15T11:30"));
 private static LocalDateTime[] slot(String start,String end){return new LocalDateTime[]{LocalDateTime.parse(start),LocalDateTime.parse(end)};}
 @Test void sixStagesFollowActualLessonAndExamBoundaries(){
  var exams=Collections.singletonList(slot("2027-01-15T12:00","2027-01-15T13:00"));
  var stages=List.of("BEFORE","START","LEARNING","MIDPOINT","SCHEDULE_END","EXAMS_END");
  var values=stages.stream().map(s->BusinessTimeService.milestone(s,lessons,exams)).toList();
  assertThat(values).isSorted();assertThat(values.getFirst()).isBefore(lessons.getFirst()[0]);
  assertThat(values.get(4)).isAfter(lessons.getLast()[1]).isBefore(exams.getFirst()[0]);
  assertThat(values.getLast()).isAfter(exams.getFirst()[1]);
 }
 @Test void cannotEndAnExamThatWasNeverCreated(){
  assertThatThrownBy(()->BusinessTimeService.milestone("EXAMS_END",lessons,List.of())).isInstanceOf(IllegalStateException.class).hasMessageContaining("Chưa có kỳ thi cuối khóa");
 }
 @Test void endingExamsNeverImpliesUnfinishedLessonsHaveEnded(){
  var early=Collections.singletonList(slot("2027-01-05T12:00","2027-01-05T13:00"));
  assertThat(BusinessTimeService.milestone("EXAMS_END",lessons,early)).isAfter(lessons.getLast()[1]);
 }
 @Test void noFabricatedTimelineWhenThereAreNoLessons(){
  assertThatThrownBy(()->BusinessTimeService.milestone("START",List.of(),List.of())).isInstanceOf(IllegalStateException.class);
 }
 @Test void arbitraryStagesAreNotAccepted(){
  assertThatThrownBy(()->BusinessTimeService.milestone("AUTO_PASS",lessons,List.of())).isInstanceOf(IllegalArgumentException.class);
 }
}
