package com.campusplacement.portal.dto;

import java.time.LocalDate;
import java.util.Set;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Create/edit body for a job opportunity post.
 * Eligibility rules (min CGPA, backlogs, branches, batch) are not part of a post;
 * a TPO manages them in the existing Jobs form, and edits here never clear them.
 */
public class OpportunityRequest {

    /** Required for TPO. Ignored for COMPANY accounts (their own company is always used). */
    private Long companyId;

    @NotBlank(message = "title is required")
    @Size(max = 150, message = "title must be at most 150 characters")
    private String title;

    @NotBlank(message = "description is required")
    @Size(max = 4000, message = "description must be at most 4000 characters")
    private String description;

    @Size(max = 20, message = "at most 20 skills")
    private Set<@Size(max = 50, message = "each skill must be at most 50 characters") String> requiredSkills;

    @NotNull(message = "ctcLpa is required")
    @DecimalMin(value = "0.0", message = "ctcLpa cannot be negative")
    @DecimalMax(value = "200.0", message = "ctcLpa looks too large")
    private Double ctcLpa;

    @NotBlank(message = "location is required")
    @Size(max = 100, message = "location must be at most 100 characters")
    private String location;

    @NotBlank(message = "employmentType is required")
    @Pattern(regexp = "FULL_TIME|INTERNSHIP|INTERNSHIP_PPO|PART_TIME|CONTRACT",
            message = "employmentType must be FULL_TIME, INTERNSHIP, INTERNSHIP_PPO, PART_TIME or CONTRACT")
    private String employmentType;

    @NotNull(message = "applicationDeadline is required")
    private LocalDate applicationDeadline;

    @NotNull(message = "openings is required")
    @Min(value = 1, message = "openings must be at least 1")
    @Max(value = 10000, message = "openings must be at most 10000")
    private Integer openings;

    @Size(max = 500, message = "externalApplyUrl must be at most 500 characters")
    @Pattern(regexp = "^(https?://\\S+)?$", message = "externalApplyUrl must start with http:// or https://")
    private String externalApplyUrl;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Set<String> getRequiredSkills() { return requiredSkills; }
    public void setRequiredSkills(Set<String> requiredSkills) { this.requiredSkills = requiredSkills; }
    public Double getCtcLpa() { return ctcLpa; }
    public void setCtcLpa(Double ctcLpa) { this.ctcLpa = ctcLpa; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getEmploymentType() { return employmentType; }
    public void setEmploymentType(String employmentType) { this.employmentType = employmentType; }
    public LocalDate getApplicationDeadline() { return applicationDeadline; }
    public void setApplicationDeadline(LocalDate applicationDeadline) { this.applicationDeadline = applicationDeadline; }
    public Integer getOpenings() { return openings; }
    public void setOpenings(Integer openings) { this.openings = openings; }
    public String getExternalApplyUrl() { return externalApplyUrl; }
    public void setExternalApplyUrl(String externalApplyUrl) { this.externalApplyUrl = externalApplyUrl; }

}
