package com.campusplacement.portal.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AcademicChangeRequestDto(
        Long id,
        Long studentId,
        String studentName,
        String studentEmail,
        String rollNumber,
        String currentBranch,
        String requestedBranch,
        Double currentCgpa,
        Double requestedCgpa,
        String status,
        java.time.Instant requestedAt,
        java.time.Instant reviewedAt,
        String reviewerEmail,
        String rejectionReason) {

    public record Submit(@NotBlank @Size(max = 100) String branch,
                         @NotNull @DecimalMin("0.0") @DecimalMax("10.0") Double cgpa) {}
    public record Reject(@NotBlank @Size(max = 1000) String reason) {}
}
