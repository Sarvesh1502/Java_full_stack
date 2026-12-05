package com.campusplacement.portal.dto;

import java.util.List;

import com.campusplacement.portal.entity.Job;

public class JobRecommendationDto {

    private Job job;
    private double matchScore; // 0..1, share of the job's required skills the student has
    private boolean eligible;
    private List<String> matchedSkills;
    private List<String> missingSkills;
    private List<String> ineligibilityReasons;

    public JobRecommendationDto(Job job, double matchScore, boolean eligible) {
        this(job, matchScore, eligible, List.of(), List.of(), List.of());
    }

    public JobRecommendationDto(Job job, double matchScore, boolean eligible,
            List<String> matchedSkills, List<String> missingSkills, List<String> ineligibilityReasons) {
        this.job = job;
        this.matchScore = matchScore;
        this.eligible = eligible;
        this.matchedSkills = matchedSkills;
        this.missingSkills = missingSkills;
        this.ineligibilityReasons = ineligibilityReasons;
    }

    public Job getJob() {
        return job;
    }

    public double getMatchScore() {
        return matchScore;
    }

    public boolean isEligible() {
        return eligible;
    }

    public List<String> getMatchedSkills() {
        return matchedSkills;
    }

    public List<String> getMissingSkills() {
        return missingSkills;
    }

    public List<String> getIneligibilityReasons() {
        return ineligibilityReasons;
    }

}
