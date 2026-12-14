package com.campusplacement.portal.service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.campusplacement.portal.dto.AcademicChangeRequestDto;
import com.campusplacement.portal.entity.AcademicChangeStatus;
import com.campusplacement.portal.entity.AcademicProfileChangeRequest;
import com.campusplacement.portal.entity.Student;
import com.campusplacement.portal.entity.User;
import com.campusplacement.portal.exception.BadRequestException;
import com.campusplacement.portal.exception.DuplicateResourceException;
import com.campusplacement.portal.exception.ResourceNotFoundException;
import com.campusplacement.portal.repository.AcademicProfileChangeRequestRepository;
import com.campusplacement.portal.repository.JobRepository;
import com.campusplacement.portal.repository.StudentRepository;
import com.campusplacement.portal.repository.UserRepository;
import com.campusplacement.portal.security.CurrentUser;

@Service
@Transactional
public class AcademicChangeRequestService {
    private final AcademicProfileChangeRequestRepository requests;
    private final StudentRepository students;
    private final UserRepository users;
    private final JobRepository jobs;

    public AcademicChangeRequestService(AcademicProfileChangeRequestRepository requests,
            StudentRepository students, UserRepository users, JobRepository jobs) {
        this.requests = requests;
        this.students = students;
        this.users = users;
        this.jobs = jobs;
    }

    @Transactional(readOnly = true)
    public List<String> supportedBranches() {
        TreeMap<String, String> branches = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        students.findAll().stream().map(Student::getBranch).filter(b -> b != null && !b.isBlank())
                .forEach(b -> branches.putIfAbsent(b.trim(), b.trim()));
        jobs.findAll().stream().flatMap(j -> j.getEligibleBranches().stream())
                .filter(b -> b != null && !b.isBlank()).forEach(b -> branches.putIfAbsent(b.trim(), b.trim()));
        // Keep previously supported values available even if the last student in a
        // branch changes or a job using that branch is removed. These values were
        // originally sourced from trusted student/job data or validated requests.
        requests.findAll().forEach(r -> {
            if (r.getCurrentBranch() != null && !r.getCurrentBranch().isBlank()) {
                branches.putIfAbsent(r.getCurrentBranch().trim(), r.getCurrentBranch().trim());
            }
            if (r.getRequestedBranch() != null && !r.getRequestedBranch().isBlank()) {
                branches.putIfAbsent(r.getRequestedBranch().trim(), r.getRequestedBranch().trim());
            }
        });
        return branches.values().stream().sorted(Comparator.comparing(String::toLowerCase)).toList();
    }

    public AcademicChangeRequestDto submit(AcademicChangeRequestDto.Submit input) {
        Long studentId = CurrentUser.studentId();
        if (studentId == null || CurrentUser.isTpo()) {
            throw new org.springframework.security.access.AccessDeniedException("A linked student account is required");
        }
        Student student = students.findByIdForUpdate(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found"));

        String requestedRollNumber = null;
        if (input.rollNumber() != null) {
            requestedRollNumber = input.rollNumber().trim();
            if (requestedRollNumber.isEmpty()) throw new BadRequestException("Roll number cannot be empty");
            if (!requestedRollNumber.equals(normalizeRollNumber(student.getRollNumber()))
                    && students.existsByRollNumberAndIdNot(requestedRollNumber, studentId)) {
                throw new DuplicateResourceException("A student with this roll number already exists: " + requestedRollNumber);
            }
            if (requestedRollNumber.equals(normalizeRollNumber(student.getRollNumber()))) requestedRollNumber = null;
        }

        String branch = null;
        if (input.branch() != null) {
            if (input.branch().isBlank()) throw new BadRequestException("Select a supported branch");
            branch = supportedBranches().stream().filter(b -> b.equalsIgnoreCase(input.branch().trim()))
                    .findFirst().orElseThrow(() -> new BadRequestException("Select a supported branch"));
            if (student.getBranch() != null && branch.equalsIgnoreCase(student.getBranch().trim())) branch = null;
        }
        Double cgpa = Objects.equals(input.cgpa(), student.getCgpa()) ? null : input.cgpa();
        Integer proposedBacklogs = input.backlogs() == null ? null : input.backlogs().intValueExact();
        Integer proposedGraduationYear = input.graduationYear() == null ? null : input.graduationYear().intValueExact();
        Integer backlogs = Objects.equals(proposedBacklogs, student.getBacklogs()) ? null : proposedBacklogs;
        Integer graduationYear = Objects.equals(proposedGraduationYear, student.getGraduationYear())
                ? null : proposedGraduationYear;
        if (requestedRollNumber == null && branch == null && cgpa == null && backlogs == null && graduationYear == null) {
            throw new BadRequestException("Submit at least one academic field with a changed value");
        }
        if (requests.existsByStudentIdAndStatus(studentId, AcademicChangeStatus.PENDING)) {
            throw new DuplicateResourceException("You already have a pending academic change request");
        }
        AcademicProfileChangeRequest request = new AcademicProfileChangeRequest();
        request.setStudent(student);
        request.setCurrentBranch(student.getBranch());
        request.setRequestedBranch(branch);
        request.setCurrentCgpa(student.getCgpa());
        request.setRequestedCgpa(cgpa);
        request.setCurrentRollNumber(student.getRollNumber());
        request.setRequestedRollNumber(requestedRollNumber);
        request.setCurrentBacklogs(student.getBacklogs());
        request.setRequestedBacklogs(backlogs);
        request.setCurrentGraduationYear(student.getGraduationYear());
        request.setRequestedGraduationYear(graduationYear);
        request.setStatus(AcademicChangeStatus.PENDING);
        return toDto(requests.save(request));
    }

    @Transactional(readOnly = true)
    public List<AcademicChangeRequestDto> mine() {
        Long studentId = CurrentUser.studentId();
        if (studentId == null || CurrentUser.isTpo()) {
            throw new org.springframework.security.access.AccessDeniedException("A linked student account is required");
        }
        return requests.findByStudentIdOrderByRequestedAtDesc(studentId).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<AcademicChangeRequestDto> all() {
        return requests.findAllByOrderByRequestedAtDesc().stream().map(this::toDto).toList();
    }

    public AcademicChangeRequestDto approve(Long id) {
        AcademicProfileChangeRequest request = pending(id);
        Student student = students.findByIdForUpdate(request.getStudent().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found"));
        User reviewer = currentTpo();
        if (request.getRequestedRollNumber() != null) {
            String rollNumber = request.getRequestedRollNumber().trim();
            if (rollNumber.isEmpty()) throw new BadRequestException("Roll number cannot be empty");
            if (students.existsByRollNumberAndIdNot(rollNumber, student.getId())) {
                throw new DuplicateResourceException("A student with this roll number already exists: " + rollNumber);
            }
            student.setRollNumber(rollNumber);
        }
        if (request.getRequestedBranch() != null) student.setBranch(request.getRequestedBranch());
        if (request.getRequestedCgpa() != null) student.setCgpa(request.getRequestedCgpa());
        if (request.getRequestedBacklogs() != null) student.setBacklogs(request.getRequestedBacklogs());
        if (request.getRequestedGraduationYear() != null) student.setGraduationYear(request.getRequestedGraduationYear());
        // The existing unique constraint on students.roll_number is the final guard
        // if two TPO approvals race after the explicit availability check above.
        students.saveAndFlush(student);
        request.setStatus(AcademicChangeStatus.APPROVED);
        request.setReviewedAt(Instant.now());
        request.setReviewedBy(reviewer);
        return toDto(request);
    }

    public AcademicChangeRequestDto reject(Long id, String reason) {
        AcademicProfileChangeRequest request = pending(id);
        String cleanReason = reason == null ? "" : reason.trim();
        if (cleanReason.isEmpty()) throw new BadRequestException("A rejection reason is required");
        request.setStatus(AcademicChangeStatus.REJECTED);
        request.setRejectionReason(cleanReason);
        request.setReviewedAt(Instant.now());
        request.setReviewedBy(currentTpo());
        return toDto(request);
    }

    private AcademicProfileChangeRequest pending(Long id) {
        AcademicProfileChangeRequest request = requests.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Academic change request not found: " + id));
        if (request.getStatus() != AcademicChangeStatus.PENDING) {
            throw new BadRequestException("This academic change request has already been reviewed");
        }
        return request;
    }

    private User currentTpo() {
        if (!CurrentUser.isTpo()) throw new org.springframework.security.access.AccessDeniedException("TPO access required");
        return users.findByEmail(CurrentUser.email())
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer account not found"));
    }

    private AcademicChangeRequestDto toDto(AcademicProfileChangeRequest r) {
        Student s = r.getStudent();
        return new AcademicChangeRequestDto(r.getId(), s.getId(), s.getName(), s.getEmail(), s.getRollNumber(),
                r.getCurrentBranch(), r.getRequestedBranch(), r.getCurrentCgpa(), r.getRequestedCgpa(),
                r.getCurrentRollNumber(), r.getRequestedRollNumber(), r.getCurrentBacklogs(), r.getRequestedBacklogs(),
                r.getCurrentGraduationYear(), r.getRequestedGraduationYear(),
                r.getStatus().name(), r.getRequestedAt(), r.getReviewedAt(),
                r.getReviewedBy() == null ? null : r.getReviewedBy().getEmail(), r.getRejectionReason());
    }

    private static String normalizeRollNumber(String rollNumber) {
        return rollNumber == null ? null : rollNumber.trim();
    }
}
