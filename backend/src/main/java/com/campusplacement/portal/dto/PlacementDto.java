package com.campusplacement.portal.dto;

import jakarta.validation.constraints.DecimalMin;
import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

public class PlacementDto {

    private Long id;

    @NotNull(message = "applicationId is required")
    private Long applicationId;

    @DecimalMin(value = "0.0", message = "packageLpa cannot be negative")
    private Double packageLpa;

    private LocalDate offerDate;

    private LocalDate joiningDate;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public void setApplicationId(Long applicationId) {
        this.applicationId = applicationId;
    }

    public Double getPackageLpa() {
        return packageLpa;
    }

    public void setPackageLpa(Double packageLpa) {
        this.packageLpa = packageLpa;
    }

    public LocalDate getOfferDate() {
        return offerDate;
    }

    public void setOfferDate(LocalDate offerDate) {
        this.offerDate = offerDate;
    }

    public LocalDate getJoiningDate() {
        return joiningDate;
    }

    public void setJoiningDate(LocalDate joiningDate) {
        this.joiningDate = joiningDate;
    }

}
