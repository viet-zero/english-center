package vn.edu.center.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "hoc_vien")
public class Student {

    @Id
    private String id;

    private String userId;

    private String studentCode;

    private BigDecimal entranceScore;
    @jakarta.persistence.Column(length=12)
    private String entranceGradingModel="GENERAL_10";
    public String getEntranceGradingModel() { return entranceGradingModel; }
    public void setEntranceGradingModel(String model) { entranceGradingModel=model; }

    private LocalDate enrollmentDate;

    private String status;

    public Student() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getStudentCode() {
        return studentCode;
    }

    public void setStudentCode(String studentCode) {
        this.studentCode = studentCode;
    }

    public BigDecimal getEntranceScore() {
        return entranceScore;
    }

    public void setEntranceScore(BigDecimal entranceScore) {
        this.entranceScore = entranceScore;
    }

    public LocalDate getEnrollmentDate() {
        return enrollmentDate;
    }

    public void setEnrollmentDate(LocalDate enrollmentDate) {
        this.enrollmentDate = enrollmentDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
