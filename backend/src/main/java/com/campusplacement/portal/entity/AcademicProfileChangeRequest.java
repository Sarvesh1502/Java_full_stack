package com.campusplacement.portal.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "academic_profile_change_requests")
public class AcademicProfileChangeRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(name = "current_branch") private String currentBranch;
    @Column(name = "requested_branch") private String requestedBranch;
    @Column(name = "current_cgpa") private Double currentCgpa;
    @Column(name = "requested_cgpa") private Double requestedCgpa;
    @Column(name = "current_roll_number", length = 40) private String currentRollNumber;
    @Column(name = "requested_roll_number", length = 40) private String requestedRollNumber;
    @Column(name = "current_backlogs") private Integer currentBacklogs;
    @Column(name = "requested_backlogs") private Integer requestedBacklogs;
    @Column(name = "current_graduation_year") private Integer currentGraduationYear;
    @Column(name = "requested_graduation_year") private Integer requestedGraduationYear;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AcademicChangeStatus status = AcademicChangeStatus.PENDING;

    @Column(name = "requested_at", nullable = false) private Instant requestedAt = Instant.now();
    @Column(name = "reviewed_at") private Instant reviewedAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;
    @Column(name = "rejection_reason", length = 1000) private String rejectionReason;

    public Long getId() { return id; }
    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }
    public String getCurrentBranch() { return currentBranch; }
    public void setCurrentBranch(String currentBranch) { this.currentBranch = currentBranch; }
    public String getRequestedBranch() { return requestedBranch; }
    public void setRequestedBranch(String requestedBranch) { this.requestedBranch = requestedBranch; }
    public Double getCurrentCgpa() { return currentCgpa; }
    public void setCurrentCgpa(Double currentCgpa) { this.currentCgpa = currentCgpa; }
    public Double getRequestedCgpa() { return requestedCgpa; }
    public void setRequestedCgpa(Double requestedCgpa) { this.requestedCgpa = requestedCgpa; }
    public String getCurrentRollNumber() { return currentRollNumber; }
    public void setCurrentRollNumber(String currentRollNumber) { this.currentRollNumber = currentRollNumber; }
    public String getRequestedRollNumber() { return requestedRollNumber; }
    public void setRequestedRollNumber(String requestedRollNumber) { this.requestedRollNumber = requestedRollNumber; }
    public Integer getCurrentBacklogs() { return currentBacklogs; }
    public void setCurrentBacklogs(Integer currentBacklogs) { this.currentBacklogs = currentBacklogs; }
    public Integer getRequestedBacklogs() { return requestedBacklogs; }
    public void setRequestedBacklogs(Integer requestedBacklogs) { this.requestedBacklogs = requestedBacklogs; }
    public Integer getCurrentGraduationYear() { return currentGraduationYear; }
    public void setCurrentGraduationYear(Integer currentGraduationYear) { this.currentGraduationYear = currentGraduationYear; }
    public Integer getRequestedGraduationYear() { return requestedGraduationYear; }
    public void setRequestedGraduationYear(Integer requestedGraduationYear) { this.requestedGraduationYear = requestedGraduationYear; }
    public AcademicChangeStatus getStatus() { return status; }
    public void setStatus(AcademicChangeStatus status) { this.status = status; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
    public User getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(User reviewedBy) { this.reviewedBy = reviewedBy; }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
}
