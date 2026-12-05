package com.campusplacement.portal.service;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusplacement.portal.dto.DashboardStatsDto;
import com.campusplacement.portal.entity.ApplicationStatus;
import com.campusplacement.portal.entity.JobApplication;
import com.campusplacement.portal.entity.Placement;
import com.campusplacement.portal.repository.CompanyRepository;
import com.campusplacement.portal.repository.JobApplicationRepository;
import com.campusplacement.portal.repository.JobRepository;
import com.campusplacement.portal.repository.PlacementRepository;
import com.campusplacement.portal.repository.StudentRepository;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final StudentRepository studentRepository;
    private final CompanyRepository companyRepository;
    private final JobRepository jobRepository;
    private final JobApplicationRepository applicationRepository;
    private final PlacementRepository placementRepository;

    public DashboardService(
            StudentRepository studentRepository,
            CompanyRepository companyRepository,
            JobRepository jobRepository,
            JobApplicationRepository applicationRepository,
            PlacementRepository placementRepository) {
        this.studentRepository = studentRepository;
        this.companyRepository = companyRepository;
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.placementRepository = placementRepository;
    }

    public DashboardStatsDto stats() {
        List<JobApplication> applications = applicationRepository.findAll();

        // Keep the status order stable (APPLIED -> ... -> REJECTED) for charts.
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (ApplicationStatus status : ApplicationStatus.values()) {
            byStatus.put(status.name(), 0L);
        }
        for (JobApplication a : applications) {
            byStatus.merge(a.getStatus().name(), 1L, Long::sum);
        }

        long totalStudents = studentRepository.count();
        List<Placement> placements = placementRepository.findAll();

        DashboardStatsDto dto = new DashboardStatsDto(
                totalStudents,
                companyRepository.count(),
                jobRepository.count(),
                applications.size(),
                placements.size(),
                byStatus);

        long placedStudents = placements.stream()
                .map(p -> p.getApplication().getStudent().getId())
                .distinct()
                .count();
        dto.setPlacedStudents(placedStudents);
        dto.setPlacementRate(totalStudents == 0 ? 0.0
                : Math.round(placedStudents * 1000.0 / totalStudents) / 10.0);

        List<Double> packages = placements.stream()
                .map(Placement::getPackageLpa)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        if (!packages.isEmpty()) {
            double avg = packages.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            dto.setAveragePackageLpa(Math.round(avg * 100.0) / 100.0);
            dto.setHighestPackageLpa(packages.stream().mapToDouble(Double::doubleValue).max().orElse(0));
        }

        LocalDate today = LocalDate.now();
        dto.setOpenJobs(jobRepository.findAll().stream()
                .filter(j -> j.getApplicationDeadline() == null || !today.isAfter(j.getApplicationDeadline()))
                .count());

        dto.setPlacementsByCompany(placements.stream()
                .collect(Collectors.groupingBy(
                        p -> p.getApplication().getJob().getCompany().getName(),
                        TreeMap::new, Collectors.counting())));
        dto.setPlacementsByBranch(placements.stream()
                .collect(Collectors.groupingBy(
                        p -> {
                            String b = p.getApplication().getStudent().getBranch();
                            return b == null || b.isBlank() ? "Unspecified" : b.trim().toUpperCase();
                        },
                        TreeMap::new, Collectors.counting())));
        return dto;
    }

}
