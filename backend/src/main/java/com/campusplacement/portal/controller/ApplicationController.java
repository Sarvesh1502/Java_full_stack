package com.campusplacement.portal.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campusplacement.portal.dto.ApplicationRequest;
import com.campusplacement.portal.dto.StatusUpdateRequest;
import com.campusplacement.portal.entity.JobApplication;
import com.campusplacement.portal.exception.BadRequestException;
import com.campusplacement.portal.security.CurrentUser;
import com.campusplacement.portal.service.ApplicationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    /**
     * TPO: all applications, optionally filtered by studentId or jobId.
     * STUDENT: always only their own applications (filters for other students are rejected).
     */
    @GetMapping
    public List<JobApplication> getAll(
            @RequestParam(required = false) Long studentId,
            @RequestParam(required = false) Long jobId,
            @RequestParam(defaultValue = "all") String view) {
        if (!CurrentUser.isTpo()) {
            Long own = CurrentUser.studentId();
            if (own == null) {
                return List.of(); // student account without a profile yet
            }
            CurrentUser.requireTpoOrStudent(studentId == null ? own : studentId);
            return applicationService.findByStudent(own);
        }
        String normalizedView = view.trim().toLowerCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("all", "active", "completed").contains(normalizedView)) {
            throw new BadRequestException("view must be one of: all, active, completed");
        }
        // Preserve the pre-existing precedence when callers provide both filters.
        return applicationService.findForTpoManagement(normalizedView, studentId,
                studentId == null ? jobId : null);
    }

    @GetMapping("/{id}")
    public JobApplication getById(@PathVariable Long id) {
        return applicationService.findById(id);
    }

    @PostMapping
    public ResponseEntity<JobApplication> apply(@Valid @RequestBody ApplicationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(applicationService.apply(request));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('TPO')")
    public JobApplication updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        return applicationService.updateStatus(id, request.getStatus());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> withdraw(@PathVariable Long id) {
        applicationService.withdraw(id);
        return ResponseEntity.noContent().build();
    }

}
