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

    private String moduleId;

    private String teacherId;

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

    public String getModuleId() {
        return moduleId;
    }

    public void setModuleId(String moduleId) {
        this.moduleId = moduleId;
    }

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
    @jakarta.persistence.Column(precision = 4, scale = 2, nullable = false)
    private java.math.BigDecimal completionPassScore = java.math.BigDecimal.valueOf(5);
    public void setCompletionPassScore(java.math.BigDecimal value) { completionPassScore = value; }
}
