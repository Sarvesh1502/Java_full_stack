package com.campusplacement.portal.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * A job opportunity as shown in the feed. Built from a Job plus like data.
 * Deliberately exposes no account emails: "postedBy" is a display label.
 */
public record OpportunityDto(
        Long id,
        String title,
        Long companyId,
        String companyName,
        String description,
        List<String> requiredSkills,
        List<String> eligibleBranches,
        Double ctcLpa,
        String location,
        String employmentType,
        LocalDate applicationDeadline,
        Integer openings,
        Double minCgpa,
        Integer maxBacklogs,
        String externalApplyUrl,
        Instant postedAt,
        String postedBy,
        long likeCount,
        boolean likedByMe,
        boolean canManage) {
}
