package com.campusplacement.portal.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.campusplacement.portal.dto.LikeResponse;
import com.campusplacement.portal.dto.OpportunityDto;
import com.campusplacement.portal.dto.OpportunityRequest;
import com.campusplacement.portal.service.OpportunityService;

import jakarta.validation.Valid;

/**
 * Job opportunity posts and likes. Access rules live in SecurityConfig and are
 * re-checked in OpportunityService (role + company ownership).
 */
@RestController
@RequestMapping("/api/opportunities")
public class OpportunityController {

    private final OpportunityService service;

    public OpportunityController(OpportunityService service) {
        this.service = service;
    }

    @GetMapping
    public List<OpportunityDto> feed() {
        return service.feed();
    }

    @GetMapping("/{id}")
    public OpportunityDto get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    public ResponseEntity<OpportunityDto> create(@Valid @RequestBody OpportunityRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    public OpportunityDto update(@PathVariable Long id, @Valid @RequestBody OpportunityRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    /** Idempotent: liking twice keeps one like. */
    @PostMapping("/{id}/like")
    public LikeResponse like(@PathVariable Long id) {
        return service.like(id);
    }

    /** Idempotent: unliking a post you have not liked is a no-op. */
    @DeleteMapping("/{id}/like")
    public LikeResponse unlike(@PathVariable Long id) {
        return service.unlike(id);
    }

}
