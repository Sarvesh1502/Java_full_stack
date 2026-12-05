package com.campusplacement.portal.dto;

import java.util.Map;

/** Numbers shown on the TPO dashboard. All values are computed from live data. */
public class DashboardStatsDto {

    private long totalStudents;
    private long totalCompanies;
    private long totalJobs;
    private long totalApplications;
    private long totalPlacements;
    private Map<String, Long> applicationsByStatus;

    private long placedStudents;
    private double placementRate; // % of students with at least one placement
    private Double averagePackageLpa;
    private Double highestPackageLpa;
    private long openJobs; // deadline today or later (or no deadline)
    private Map<String, Long> placementsByCompany;
    private Map<String, Long> placementsByBranch;

    public DashboardStatsDto(
            long totalStudents,
            long totalCompanies,
            long totalJobs,
            long totalApplications,
            long totalPlacements,
            Map<String, Long> applicationsByStatus) {
        this.totalStudents = totalStudents;
        this.totalCompanies = totalCompanies;
        this.totalJobs = totalJobs;
        this.totalApplications = totalApplications;
        this.totalPlacements = totalPlacements;
        this.applicationsByStatus = applicationsByStatus;
    }

    public long getTotalStudents() {
        return totalStudents;
    }

    public long getTotalCompanies() {
        return totalCompanies;
    }

    public long getTotalJobs() {
        return totalJobs;
    }

    public long getTotalApplications() {
        return totalApplications;
    }

    public long getTotalPlacements() {
        return totalPlacements;
    }

    public Map<String, Long> getApplicationsByStatus() {
        return applicationsByStatus;
    }

    public long getPlacedStudents() {
        return placedStudents;
    }

    public void setPlacedStudents(long placedStudents) {
        this.placedStudents = placedStudents;
    }

    public double getPlacementRate() {
        return placementRate;
    }

    public void setPlacementRate(double placementRate) {
        this.placementRate = placementRate;
    }

    public Double getAveragePackageLpa() {
        return averagePackageLpa;
    }

    public void setAveragePackageLpa(Double averagePackageLpa) {
        this.averagePackageLpa = averagePackageLpa;
    }

    public Double getHighestPackageLpa() {
        return highestPackageLpa;
    }

    public void setHighestPackageLpa(Double highestPackageLpa) {
        this.highestPackageLpa = highestPackageLpa;
    }

    public long getOpenJobs() {
        return openJobs;
    }

    public void setOpenJobs(long openJobs) {
        this.openJobs = openJobs;
    }

    public Map<String, Long> getPlacementsByCompany() {
        return placementsByCompany;
    }

    public void setPlacementsByCompany(Map<String, Long> placementsByCompany) {
        this.placementsByCompany = placementsByCompany;
    }

    public Map<String, Long> getPlacementsByBranch() {
        return placementsByBranch;
    }

    public void setPlacementsByBranch(Map<String, Long> placementsByBranch) {
        this.placementsByBranch = placementsByBranch;
    }

}
