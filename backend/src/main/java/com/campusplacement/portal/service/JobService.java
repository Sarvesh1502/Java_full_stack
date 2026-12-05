package com.campusplacement.portal.service;

import java.util.Set;
import java.util.LinkedHashSet;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusplacement.portal.dto.JobDto;
import com.campusplacement.portal.entity.Company;
import com.campusplacement.portal.entity.Job;
import com.campusplacement.portal.entity.Student;
import com.campusplacement.portal.exception.ResourceNotFoundException;
import com.campusplacement.portal.repository.CompanyRepository;
import com.campusplacement.portal.repository.JobRepository;

@Service
@Transactional
public class JobService {

    private final JobRepository jobRepository;
    private final CompanyRepository companyRepository;

    public JobService(JobRepository jobRepository, CompanyRepository companyRepository) {
        this.jobRepository = jobRepository;
        this.companyRepository = companyRepository;
    }

    @Transactional(readOnly = true)
    public List<Job> findAll() {
        return jobRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Job findById(Long id) {
        return jobRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + id));
    }

    public Job create(JobDto dto) {
        Job job = new Job();
        applyDto(job, dto);
        return jobRepository.save(job);
    }

    public Job update(Long id, JobDto dto) {
        Job job = findById(id);
        applyDto(job, dto);
        return jobRepository.save(job);
    }

    public void delete(Long id) {
        if (!jobRepository.existsById(id)) {
            throw new ResourceNotFoundException("Job not found: " + id);
        }
        jobRepository.deleteById(id);
    }

    /** Whether a student meets a job's eligibility criteria (CGPA, backlogs, branch, graduation year). */
    public boolean isEligible(Student student, Job job) {
        return ineligibilityReasons(student, job).isEmpty();
    }

    /**
     * Server-side eligibility check. Returns a human-readable reason for every
     * criterion the student fails; an empty list means the student is eligible.
     * Branch comparison is case-insensitive ("cse" matches "CSE").
     */
    public List<String> ineligibilityReasons(Student student, Job job) {
        List<String> reasons = new ArrayList<>();
        if (job.getMinCgpa() != null && (student.getCgpa() == null || student.getCgpa() < job.getMinCgpa())) {
            reasons.add("minimum CGPA is " + job.getMinCgpa()
                    + (student.getCgpa() == null ? " (your CGPA is not recorded)" : " (yours is " + student.getCgpa() + ")"));
        }
        if (job.getMaxBacklogs() != null) {
            int backlogs = student.getBacklogs() != null ? student.getBacklogs() : 0;
            if (backlogs > job.getMaxBacklogs()) {
                reasons.add("maximum backlogs allowed is " + job.getMaxBacklogs() + " (you have " + backlogs + ")");
            }
        }
        if (job.getEligibleBranches() != null && !job.getEligibleBranches().isEmpty()) {
            String branch = student.getBranch() == null ? null : student.getBranch().trim();
            boolean match = branch != null && job.getEligibleBranches().stream()
                    .anyMatch(b -> b != null && b.trim().equalsIgnoreCase(branch));
            if (!match) {
                reasons.add("open only to branches " + String.join(", ", job.getEligibleBranches()));
            }
        }
        if (job.getEligibleGraduationYear() != null) {
            if (student.getGraduationYear() == null || !student.getGraduationYear().equals(job.getEligibleGraduationYear())) {
                reasons.add("open only to the " + job.getEligibleGraduationYear() + " graduating batch");
            }
        }
        return reasons;
    }

    /** Cleans a set of free-text tags: trims, drops blanks and case-insensitive duplicates. */
    static Set<String> cleanTags(Set<String> tags) {
        Set<String> cleaned = new LinkedHashSet<>();
        Set<String> seen = new HashSet<>();
        if (tags != null) {
            for (String t : tags) {
                if (t == null) continue;
                String v = t.trim();
                if (!v.isEmpty() && seen.add(v.toLowerCase())) {
                    cleaned.add(v);
                }
            }
        }
        return cleaned;
    }

    private void applyDto(Job job, JobDto dto) {
        Company company = companyRepository.findById(dto.getCompanyId())
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + dto.getCompanyId()));

        job.setCompany(company);
        job.setTitle(dto.getTitle());
        job.setDescription(dto.getDescription());
        job.setLocation(dto.getLocation());
        job.setCtcLpa(dto.getCtcLpa());
        job.setOpenings(dto.getOpenings() != null ? dto.getOpenings() : 1);
        job.setApplicationDeadline(dto.getApplicationDeadline());
        job.setMinCgpa(dto.getMinCgpa());
        job.setMaxBacklogs(dto.getMaxBacklogs());
        job.setEligibleBranches(dto.getEligibleBranches() != null ? cleanTags(dto.getEligibleBranches()) : job.getEligibleBranches());
        job.setEligibleGraduationYear(dto.getEligibleGraduationYear());
        job.setRequiredSkills(dto.getRequiredSkills() != null ? cleanTags(dto.getRequiredSkills()) : job.getRequiredSkills());
    }

}
