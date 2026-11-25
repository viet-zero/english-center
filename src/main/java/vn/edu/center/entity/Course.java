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
}
