package com.campusplacement.portal.dto;

import jakarta.validation.constraints.NotNull;

public class ApplicationRequest {

    /** Required for TPO callers; students may omit it (their own profile is used). */
    private Long studentId;

    @NotNull(message = "jobId is required")
    private Long jobId;

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public Long getJobId() {
        return jobId;
    }

    public void setJobId(Long jobId) {
        this.jobId = jobId;
    }

}
