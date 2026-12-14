package com.campusplacement.portal.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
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
        String currentRollNumber,
        String requestedRollNumber,
        Integer currentBacklogs,
        Integer requestedBacklogs,
        Integer currentGraduationYear,
        Integer requestedGraduationYear,
        String status,
        java.time.Instant requestedAt,
        java.time.Instant reviewedAt,
        String reviewerEmail,
        String rejectionReason) {

    public record Submit(
            @Size(max = 40) String rollNumber,
            @Size(max = 100) String branch,
            @DecimalMin("0.0") @DecimalMax("10.0") Double cgpa,
            @DecimalMin("0") @DecimalMax("2147483647") @Digits(integer = 10, fraction = 0)
            java.math.BigDecimal backlogs,
            @DecimalMin("1990") @DecimalMax("2100") @Digits(integer = 4, fraction = 0)
            java.math.BigDecimal graduationYear) {}
    public record Reject(@NotBlank @Size(max = 1000) String reason) {}
}
