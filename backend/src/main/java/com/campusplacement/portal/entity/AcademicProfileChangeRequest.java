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
    @Column(name = "requested_branch", nullable = false) private String requestedBranch;
    @Column(name = "current_cgpa") private Double currentCgpa;
    @Column(name = "requested_cgpa", nullable = false) private Double requestedCgpa;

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
