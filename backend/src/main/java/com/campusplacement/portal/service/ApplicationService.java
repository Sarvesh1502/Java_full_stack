package com.campusplacement.portal.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusplacement.portal.dto.ApplicationRequest;
import com.campusplacement.portal.entity.Job;
import com.campusplacement.portal.entity.JobApplication;
import com.campusplacement.portal.entity.Student;
import com.campusplacement.portal.exception.BadRequestException;
import com.campusplacement.portal.exception.DuplicateResourceException;
import com.campusplacement.portal.entity.ApplicationStatus;
import com.campusplacement.portal.exception.NotEligibleException;
import com.campusplacement.portal.exception.ResourceNotFoundException;
import com.campusplacement.portal.repository.JobApplicationRepository;
import com.campusplacement.portal.repository.JobRepository;
import com.campusplacement.portal.repository.PlacementRepository;
import com.campusplacement.portal.repository.StudentRepository;
import com.campusplacement.portal.security.CurrentUser;

@Service
@Transactional
public class ApplicationService {

    private final JobApplicationRepository applicationRepository;
    private final StudentRepository studentRepository;
    private final JobRepository jobRepository;
    private final JobService jobService;
    private final PlacementRepository placementRepository;

    public ApplicationService(
            JobApplicationRepository applicationRepository,
            StudentRepository studentRepository,
            JobRepository jobRepository,
            JobService jobService,
            PlacementRepository placementRepository) {
        this.applicationRepository = applicationRepository;
        this.studentRepository = studentRepository;
        this.jobRepository = jobRepository;
        this.jobService = jobService;
        this.placementRepository = placementRepository;
    }

    @Transactional(readOnly = true)
    public List<JobApplication> findAll() {
        return applicationRepository.findAllByOrderByAppliedAtAscIdAsc();
    }

    /** The TPO Applications view contains only non-rejected applications without a placement. */
    @Transactional(readOnly = true)
    public List<JobApplication> findEligibleForTpo(Long studentId, Long jobId) {
        return applicationRepository.findEligibleForTpo(ApplicationStatus.REJECTED, studentId, jobId);
    }

    /** Fetches an application the caller is allowed to see (TPO, or the student who applied). */
    @Transactional(readOnly = true)
    public JobApplication findById(Long id) {
        JobApplication application = load(id);
        CurrentUser.requireTpoOrStudent(application.getStudent().getId());
        return application;
    }

    private JobApplication load(Long id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + id));
    }

    private JobApplication loadForUpdate(Long id) {
        return applicationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<JobApplication> findByStudent(Long studentId) {
        return applicationRepository.findByStudentIdOrderByAppliedAtAscIdAsc(studentId);
    }

    @Transactional(readOnly = true)
    public List<JobApplication> findByJob(Long jobId) {
        return applicationRepository.findByJobIdOrderByAppliedAtAscIdAsc(jobId);
    }

    public JobApplication apply(ApplicationRequest request) {
        // Students may only apply for themselves; a TPO may apply on a student's behalf.
        Long studentId = request.getStudentId();
        if (!CurrentUser.isTpo()) {
            Long own = CurrentUser.studentId();
            if (own == null) {
                throw new BadRequestException("Complete your student profile before applying for jobs");
            }
            if (studentId == null) {
                studentId = own;
            }
            CurrentUser.requireTpoOrStudent(studentId);
        }
        if (studentId == null) {
            throw new BadRequestException("studentId is required");
        }
        final Long sid = studentId;
        Student student = studentRepository.findById(sid)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + sid));
        Job job = jobRepository.findById(request.getJobId())
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + request.getJobId()));

        if (applicationRepository.existsByStudentIdAndJobId(student.getId(), job.getId())) {
            throw new DuplicateResourceException("Student has already applied to this job");
        }
        if (job.getApplicationDeadline() != null && LocalDate.now().isAfter(job.getApplicationDeadline())) {
            throw new BadRequestException("The application deadline for this job has passed");
        }
        List<String> reasons = jobService.ineligibilityReasons(student, job);
        if (!reasons.isEmpty()) {
            throw new NotEligibleException("Not eligible for this job: " + String.join("; ", reasons));
        }

        JobApplication application = new JobApplication();
        application.setStudent(student);
        application.setJob(job);
        return applicationRepository.save(application);
    }

    public JobApplication updateStatus(Long id, ApplicationStatus status) {
        JobApplication application = loadForUpdate(id);
        if (status == ApplicationStatus.REJECTED && placementRepository.existsByApplicationId(id)) {
            throw new BadRequestException("Cannot reject an application that already has a placement record");
        }
        application.setStatus(status);
        application.setUpdatedAt(java.time.Instant.now());
        return applicationRepository.save(application);
    }

    /**
     * Students can withdraw their own application while it is still APPLIED or
     * SHORTLISTED; a TPO can delete any application that has no placement record.
     */
    public void withdraw(Long id) {
        JobApplication application = loadForUpdate(id);
        CurrentUser.requireTpoOrStudent(application.getStudent().getId());
        if (!CurrentUser.isTpo()
                && application.getStatus() != ApplicationStatus.APPLIED
                && application.getStatus() != ApplicationStatus.SHORTLISTED) {
            throw new BadRequestException("This application can no longer be withdrawn (status: "
                    + application.getStatus() + ")");
        }
        if (placementRepository.existsByApplicationId(id)) {
            throw new DuplicateResourceException("Delete the placement record for this application first");
        }
        applicationRepository.delete(application);
    }

}
