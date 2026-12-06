package com.campusplacement.portal.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.campusplacement.portal.dto.LikeResponse;
import com.campusplacement.portal.dto.OpportunityDto;
import com.campusplacement.portal.dto.OpportunityRequest;
import com.campusplacement.portal.entity.Company;
import com.campusplacement.portal.entity.Job;
import com.campusplacement.portal.entity.JobLike;
import com.campusplacement.portal.entity.Role;
import com.campusplacement.portal.entity.User;
import com.campusplacement.portal.exception.BadRequestException;
import com.campusplacement.portal.exception.DuplicateResourceException;
import com.campusplacement.portal.exception.ResourceNotFoundException;
import com.campusplacement.portal.repository.CompanyRepository;
import com.campusplacement.portal.repository.JobApplicationRepository;
import com.campusplacement.portal.repository.JobLikeRepository;
import com.campusplacement.portal.repository.JobRepository;
import com.campusplacement.portal.repository.UserRepository;
import com.campusplacement.portal.security.CurrentUser;

/**
 * Job opportunity posts (built on the existing Job entity) and likes.
 *
 * Permissions (enforced here as well as in SecurityConfig):
 *  - read the feed: everyone (like status is filled in for logged-in users)
 *  - create: TPO (any company) or COMPANY (always their own company)
 *  - edit/delete: TPO any post; COMPANY only posts of their own company
 *  - like/unlike: any logged-in user (STUDENT, TPO, COMPANY)
 *
 * The feed uses a fixed number of queries regardless of the number of posts:
 * jobs+companies, skills, branches, like counts, caller's likes (+1 user lookup).
 */
@Service
@Transactional
public class OpportunityService {

    public static final String PLACEMENT_CELL = "Placement Cell";

    private final JobRepository jobRepository;
    private final CompanyRepository companyRepository;
    private final JobLikeRepository likeRepository;
    private final UserRepository userRepository;
    private final JobApplicationRepository applicationRepository;

    public OpportunityService(
            JobRepository jobRepository,
            CompanyRepository companyRepository,
            JobLikeRepository likeRepository,
            UserRepository userRepository,
            JobApplicationRepository applicationRepository) {
        this.jobRepository = jobRepository;
        this.companyRepository = companyRepository;
        this.likeRepository = likeRepository;
        this.userRepository = userRepository;
        this.applicationRepository = applicationRepository;
    }

    // ------------------------------------------------------------------ read

    @Transactional(readOnly = true)
    public List<OpportunityDto> feed() {
        return toDtos(jobRepository.findAllWithCompany(), currentUser().orElse(null));
    }

    @Transactional(readOnly = true)
    public OpportunityDto get(Long id) {
        Job job = jobRepository.findByIdWithCompany(id)
                .orElseThrow(() -> notFound(id));
        return toDtos(List.of(job), currentUser().orElse(null)).get(0);
    }

    // ----------------------------------------------------------------- write

    public OpportunityDto create(OpportunityRequest request) {
        User user = requirePublisher();
        Company company = resolveCompany(user, request.getCompanyId(), null);
        if (request.getApplicationDeadline().isBefore(LocalDate.now())) {
            throw new BadRequestException("Application deadline cannot be in the past");
        }

        Job job = new Job();
        job.setCompany(company);
        apply(job, request);
        job.setPostedBy(user.getEmail());
        job.setPostedByRole(user.getRole().name());
        job.setCreatedAt(Instant.now());
        Job saved = jobRepository.save(job);
        return toDtos(List.of(saved), user).get(0);
    }

    public OpportunityDto update(Long id, OpportunityRequest request) {
        User user = requirePublisher();
        Job job = jobRepository.findByIdWithCompany(id).orElseThrow(() -> notFound(id));
        requireCanManage(user, job);

        boolean deadlineChanged = !request.getApplicationDeadline().equals(job.getApplicationDeadline());
        if (deadlineChanged && request.getApplicationDeadline().isBefore(LocalDate.now())) {
            throw new BadRequestException("Application deadline cannot be moved into the past");
        }
        job.setCompany(resolveCompany(user, request.getCompanyId(), job.getCompany()));
        apply(job, request);
        Job saved = jobRepository.save(job);
        return toDtos(List.of(saved), user).get(0);
    }

    public void delete(Long id) {
        User user = requirePublisher();
        Job job = jobRepository.findByIdWithCompany(id).orElseThrow(() -> notFound(id));
        requireCanManage(user, job);
        if (applicationRepository.existsByJobId(id)) {
            throw new DuplicateResourceException(
                    "Students have already applied to this job. Withdraw or delete those applications first.");
        }
        // job_likes rows are removed by the database (ON DELETE CASCADE).
        jobRepository.delete(job);
    }

    // ----------------------------------------------------------------- likes

    /**
     * Not wrapped in one transaction on purpose: each repository call commits on its own,
     * so a duplicate-key race on the unique constraint can be caught and treated as
     * "already liked" instead of poisoning the surrounding transaction.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public LikeResponse like(Long jobId) {
        User user = requireLoggedIn();
        Job job = jobRepository.findById(jobId).orElseThrow(() -> notFound(jobId));
        if (!likeRepository.existsByJobIdAndUserId(jobId, user.getId())) {
            try {
                likeRepository.saveAndFlush(new JobLike(job, user));
            } catch (DataIntegrityViolationException e) {
                // Another request (double click / second tab) inserted it first:
                // the unique constraint kept exactly one like, which is the desired state.
            }
        }
        return new LikeResponse(jobId, likeRepository.countByJobId(jobId), true);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public LikeResponse unlike(Long jobId) {
        User user = requireLoggedIn();
        if (!jobRepository.existsById(jobId)) {
            throw notFound(jobId);
        }
        likeRepository.deleteByJobIdAndUserId(jobId, user.getId());
        return new LikeResponse(jobId, likeRepository.countByJobId(jobId), false);
    }

    // --------------------------------------------------------------- helpers

    /** Builds feed DTOs for the given jobs with a fixed number of queries. */
    List<OpportunityDto> toDtos(List<Job> jobs, User viewer) {
        if (jobs.isEmpty()) {
            return List.of();
        }
        List<Long> ids = jobs.stream().map(Job::getId).toList();
        Map<Long, Set<String>> skills = group(jobRepository.findRequiredSkills(ids));
        Map<Long, Set<String>> branches = group(jobRepository.findEligibleBranches(ids));

        Map<Long, Long> likeCounts = new HashMap<>();
        for (Object[] row : likeRepository.countByJobIds(ids)) {
            likeCounts.put((Long) row[0], ((Number) row[1]).longValue());
        }
        Set<Long> likedByViewer = viewer == null
                ? Set.of()
                : new HashSet<>(likeRepository.findLikedJobIds(viewer.getId(), ids));

        List<OpportunityDto> out = new ArrayList<>(jobs.size());
        for (Job j : jobs) {
            Company c = j.getCompany();
            out.add(new OpportunityDto(
                    j.getId(),
                    j.getTitle(),
                    c.getId(),
                    c.getName(),
                    j.getDescription(),
                    new ArrayList<>(skills.getOrDefault(j.getId(), Set.of())),
                    new ArrayList<>(branches.getOrDefault(j.getId(), Set.of())),
                    j.getCtcLpa(),
                    j.getLocation(),
                    j.getEmploymentType(),
                    j.getApplicationDeadline(),
                    j.getOpenings(),
                    j.getMinCgpa(),
                    j.getMaxBacklogs(),
                    j.getExternalApplyUrl(),
                    j.getCreatedAt(),
                    postedByLabel(j),
                    likeCounts.getOrDefault(j.getId(), 0L),
                    likedByViewer.contains(j.getId()),
                    viewer != null && canManage(viewer, j)));
        }
        return out;
    }

    static boolean canManage(User user, Job job) {
        if (user.getRole() == Role.TPO) {
            return true;
        }
        return user.getRole() == Role.COMPANY
                && user.getCompanyId() != null
                && job.getCompany() != null
                && user.getCompanyId().equals(job.getCompany().getId());
    }

    private static String postedByLabel(Job job) {
        if (Role.COMPANY.name().equals(job.getPostedByRole()) && job.getCompany() != null) {
            return job.getCompany().getName();
        }
        return PLACEMENT_CELL;
    }

    private static Map<Long, Set<String>> group(Collection<Object[]> rows) {
        Map<Long, Set<String>> map = new HashMap<>();
        for (Object[] row : rows) {
            if (row[1] != null) {
                map.computeIfAbsent((Long) row[0], k -> new TreeSet<>(String.CASE_INSENSITIVE_ORDER))
                        .add((String) row[1]);
            }
        }
        return map;
    }

    private void apply(Job job, OpportunityRequest r) {
        job.setTitle(r.getTitle().trim());
        job.setDescription(r.getDescription().trim());
        job.setLocation(r.getLocation().trim());
        job.setCtcLpa(r.getCtcLpa());
        job.setOpenings(r.getOpenings());
        job.setApplicationDeadline(r.getApplicationDeadline());
        job.setEmploymentType(r.getEmploymentType());
        String url = r.getExternalApplyUrl();
        job.setExternalApplyUrl(url == null || url.isBlank() ? null : url.trim());
        if (r.getRequiredSkills() != null) {
            job.setRequiredSkills(JobService.cleanTags(r.getRequiredSkills()));
        }
        // Eligibility fields (minCgpa, maxBacklogs, branches, batch) are intentionally untouched.
    }

    private Company resolveCompany(User user, Long requestedCompanyId, Company current) {
        if (user.getRole() == Role.COMPANY) {
            // A company account can only ever post for its own company.
            return companyRepository.findById(user.getCompanyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Your company no longer exists"));
        }
        if (requestedCompanyId == null) {
            if (current != null) {
                return current;
            }
            throw new BadRequestException("companyId is required");
        }
        return companyRepository.findById(requestedCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + requestedCompanyId));
    }

    private void requireCanManage(User user, Job job) {
        if (!canManage(user, job)) {
            throw new AccessDeniedException("You can only edit or delete your own company's posts");
        }
    }

    /** TPO, or a COMPANY account linked to a company. Students get 403. */
    private User requirePublisher() {
        User user = requireLoggedIn();
        if (user.getRole() == Role.TPO) {
            return user;
        }
        if (user.getRole() == Role.COMPANY) {
            if (user.getCompanyId() == null) {
                throw new AccessDeniedException("This company account is not linked to a company");
            }
            return user;
        }
        throw new AccessDeniedException("Only the placement cell or company accounts can publish job posts");
    }

    private User requireLoggedIn() {
        return currentUser().orElseThrow(() ->
                new AuthenticationCredentialsNotFoundException("Authentication required"));
    }

    private Optional<User> currentUser() {
        if (!CurrentUser.isAuthenticated()) {
            return Optional.empty();
        }
        return userRepository.findByEmailIgnoreCase(CurrentUser.email());
    }

    private static ResourceNotFoundException notFound(Long id) {
        return new ResourceNotFoundException("Job opportunity not found: " + id);
    }

}
