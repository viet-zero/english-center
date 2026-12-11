package vn.edu.center.service;

import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AssessmentScoreTest {
    BigDecimal b(String s){return new BigDecimal(s);}
    @Test void toeic(){assertEquals(750,AssessmentScore.calculate("TOEIC_LR",Map.of("listening",b("350"),"reading",b("400"))).intValueExact());
        for(String invalid:new String[]{"0","496","351"})assertThrows(IllegalArgumentException.class,()->AssessmentScore.calculate("TOEIC_LR",Map.of("listening",b(invalid),"reading",b("400"))));}
    @Test void ielts(){for(String[] row:new String[][]{{"6","7","7","7","7"},{"6","6","6","7","6.5"},{"0","0","0","0","0"}}){
        var result=AssessmentScore.calculate("IELTS",Map.of("listening",b(row[0]),"reading",b(row[1]),"writing",b(row[2]),"speaking",b(row[3])));
        assertEquals(0,result.compareTo(b(row[4])));}
        assertThrows(IllegalArgumentException.class,()->AssessmentScore.calculate("IELTS",Map.of("listening",b("0"))));}
    @Test void zeroAndMissing(){assertEquals(0,AssessmentScore.calculate("GENERAL_10",Map.of("score",b("0"))).signum());
        assertThrows(IllegalArgumentException.class,()->AssessmentScore.calculate("GENERAL_10",Map.of()));}
    @Test void entranceAndScoreBoundaries(){
        for(String value:new String[]{"-5","55555","10.01","5.555"})
            assertThrows(IllegalArgumentException.class,()->AssessmentScore.entrance(b(value)));
        assertThrows(IllegalArgumentException.class,()->AssessmentScore.entrance(null));
        AssessmentScore.entrance(b("0")); AssessmentScore.entrance(b("10"));
        for(String value:new String[]{"-1","10.01"})
            assertThrows(IllegalArgumentException.class,()->AssessmentScore.calculate("GENERAL_10",Map.of("score",b(value))));
        assertThrows(IllegalArgumentException.class,()->AssessmentScore.threshold("TOEIC_LR",b("995")));
        assertThrows(IllegalArgumentException.class,()->AssessmentScore.threshold("IELTS",b("9.5")));
    }
    @Test void requiredShift(){
        for(String shift:new String[]{null,"","LATE","MORNING "})
            assertThrows(IllegalArgumentException.class,()->StudySchedule.requireShift(shift));
        for(String shift:new String[]{"MORNING","AFTERNOON","EVENING"})assertEquals(shift,StudySchedule.requireShift(shift));
    }
    @Test void entranceUsesCourseModel(){
        AssessmentScore.entrance("TOEIC_LR",b("500"));
        AssessmentScore.entrance("TOEIC_LR",b("990"));
        for(String n:new String[]{"0","5","503","995"})assertThrows(IllegalArgumentException.class,()->AssessmentScore.entrance("TOEIC_LR",b(n)));
        AssessmentScore.entrance("IELTS",b("6.5"));
        assertThrows(IllegalArgumentException.class,()->AssessmentScore.entrance("IELTS",b("10")));
    }
}
