package vn.edu.center.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "khoa_hoc")
public class Course {

    @Id
    private String id;

    private String name;

    private String description;

    private String status;
    private boolean catalogListed = true;
    public boolean isCatalogListed() { return catalogListed; }
    @jakarta.persistence.Column(precision = 15, scale = 2)
    private java.math.BigDecimal tuition;

    public Course() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getImageUrl() { return CourseImages.coverFor(name); }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public java.math.BigDecimal getTuition() { return tuition; }
    public void setTuition(java.math.BigDecimal tuition) { this.tuition = tuition; }
    private String courseCode;
    private Integer durationHours;
    @jakarta.persistence.Column(precision = 5, scale = 2)
    private java.math.BigDecimal entryScore;
    @jakarta.persistence.Column(precision = 5, scale = 2)
    private java.math.BigDecimal passScore;
    private String gradingModel="GENERAL_10";
    private String learningTarget;
    public String getGradingModel(){return gradingModel;}
    public void setGradingModel(String model){gradingModel=model;}
    public String getLearningTarget(){return learningTarget;}
    public void setLearningTarget(String value){learningTarget=value;}

    public String getCourseCode() { return courseCode; }
    public void setCourseCode(String value) { courseCode = value; }
    public Integer getDurationHours() { return durationHours; }
    public void setDurationHours(Integer value) { durationHours = value; }
    public java.math.BigDecimal getEntryScore() { return entryScore; }
    public void setEntryScore(java.math.BigDecimal value) { entryScore = value; }
    public java.math.BigDecimal getPassScore() { return passScore; }
    public void setPassScore(java.math.BigDecimal value) { passScore = value; }
}
