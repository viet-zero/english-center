package vn.edu.center.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "lop_hoc")
public class Classroom {

    @Id
    private String id;

    private String courseId;

    @jakarta.persistence.Column(name = "class_name", length = 150)
    private String className;

    @jakarta.persistence.Column(name = "class_sequence")
    private Integer classSequence;

    @jakarta.persistence.Column(precision = 15, scale = 2)
    private java.math.BigDecimal tuition;

    @jakarta.persistence.Column(name = "duration_hours")
    private Integer durationHours;

    @jakarta.persistence.Column(name = "offering_status", length = 20)
    private String offeringStatus;

    private String teacherId;

    private String learningTarget;
    public String getLearningTarget(){return learningTarget;}
    public void setLearningTarget(String value){learningTarget=value;}
    @jakarta.persistence.Column(precision=5, scale=2, nullable=false)
    private java.math.BigDecimal midtermWeight = new java.math.BigDecimal("30.00");
    public void setMidtermWeight(java.math.BigDecimal weight) { midtermWeight = weight; }
    @jakarta.persistence.Column(nullable=false)
    private boolean finalOnly = true;
    public void setFinalOnly(boolean value) { finalOnly = value; }
    private String gradingModel = "GENERAL_10";
    public String getGradingModel() { return gradingModel; }
    public void setGradingModel(String value) { gradingModel = value; }
    private String classCode;

    private LocalDate startDate;

    private LocalDate endDate;

    private Integer maxStudents;

    private java.time.LocalDateTime finalizedAt;

    public java.time.LocalDateTime getFinalizedAt() { return finalizedAt; }

    private String status;

    public Classroom() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getCourseId() {
        return courseId;
    }

    public void setCourseId(String courseId) {
        this.courseId = courseId;
    }

    public String getClassName() { return className; }
    public void setClassName(String className) { this.className = className; }

    public Integer getClassSequence() { return classSequence; }
    public void setClassSequence(Integer classSequence) { this.classSequence = classSequence; }

    public java.math.BigDecimal getTuition() { return tuition; }
    public void setTuition(java.math.BigDecimal tuition) { this.tuition = tuition; }

    public Integer getDurationHours() { return durationHours; }
    public void setDurationHours(Integer durationHours) { this.durationHours = durationHours; }

    public String getOfferingStatus() { return offeringStatus; }
    public void setOfferingStatus(String offeringStatus) { this.offeringStatus = offeringStatus; }

    public String getTeacherId() {
        return teacherId;
    }

    public void setTeacherId(String teacherId) {
        this.teacherId = teacherId;
    }

    public String getClassCode() {
        return classCode;
    }

    public void setClassCode(String classCode) {
        this.classCode = classCode;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public Integer getMaxStudents() {
        return maxStudents;
    }

    public void setMaxStudents(Integer maxStudents) {
        this.maxStudents = maxStudents;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
    @jakarta.persistence.Transient
    private Long enrolledCount;

    public Long getEnrolledCount() { return enrolledCount; }
    public void setEnrolledCount(long enrolledCount) { this.enrolledCount = enrolledCount; }
    @jakarta.persistence.Column(precision = 5, scale = 2, nullable = false)
    private java.math.BigDecimal completionPassScore = java.math.BigDecimal.valueOf(5);
    public void setCompletionPassScore(java.math.BigDecimal value) { completionPassScore = value; }
}
