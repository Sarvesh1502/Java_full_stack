package com.campusplacement.portal.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusplacement.portal.dto.JobRecommendationDto;
import com.campusplacement.portal.entity.Job;
import com.campusplacement.portal.entity.Student;
import com.campusplacement.portal.exception.ResourceNotFoundException;
import com.campusplacement.portal.repository.JobRepository;
import com.campusplacement.portal.repository.StudentRepository;

/**
 * Content-based recommender built only on real data in the database.
 *
 * For every job whose application deadline has not passed, it computes the share
 * of the job's required skills that the student already has (case-insensitive),
 * runs the same server-side eligibility check used when applying, and ranks:
 * eligible jobs first, then by skill match, then by package. No ML model or
 * training data is involved, so every score can be explained to the student.
 */
@Service
@Transactional(readOnly = true)
public class RecommendationService {

    private final StudentRepository studentRepository;
    private final JobRepository jobRepository;
    private final JobService jobService;

    public RecommendationService(StudentRepository studentRepository, JobRepository jobRepository, JobService jobService) {
        this.studentRepository = studentRepository;
        this.jobRepository = jobRepository;
        this.jobService = jobService;
    }

    public List<JobRecommendationDto> recommendFor(Long studentId, int limit) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));

        Set<String> studentSkills = normalize(student.getSkills());
        LocalDate today = LocalDate.now();

        return jobRepository.findAll().stream()
                .filter(job -> job.getApplicationDeadline() == null || !today.isAfter(job.getApplicationDeadline()))
                .map(job -> score(student, studentSkills, job))
                .sorted(Comparator
                        .comparing(JobRecommendationDto::isEligible).reversed()
                        .thenComparing(Comparator.comparingDouble(JobRecommendationDto::getMatchScore).reversed())
                        .thenComparing(r -> r.getJob().getCtcLpa() == null ? 0.0 : r.getJob().getCtcLpa(),
                                Comparator.reverseOrder()))
                .limit(limit)
                .collect(Collectors.toList());
    }

    private JobRecommendationDto score(Student student, Set<String> studentSkills, Job job) {
        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        Set<String> required = job.getRequiredSkills() == null ? Set.of() : job.getRequiredSkills();
        for (String skill : required) {
            if (skill == null || skill.isBlank()) continue;
            if (studentSkills.contains(skill.trim().toLowerCase(Locale.ROOT))) {
                matched.add(skill.trim());
            } else {
                missing.add(skill.trim());
            }
        }
        int total = matched.size() + missing.size();
        double score = total == 0 ? 0.0 : (double) matched.size() / total;
        List<String> reasons = jobService.ineligibilityReasons(student, job);
        return new JobRecommendationDto(job, score, reasons.isEmpty(), matched, missing, reasons);
    }

    private Set<String> normalize(Set<String> skills) {
        if (skills == null) return Set.of();
        return skills.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }

}
