package com.campusplacement.portal.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.campusplacement.portal.entity.AcademicChangeStatus;
import com.campusplacement.portal.entity.AcademicProfileChangeRequest;

import jakarta.persistence.LockModeType;

public interface AcademicProfileChangeRequestRepository extends JpaRepository<AcademicProfileChangeRequest, Long> {
    List<AcademicProfileChangeRequest> findByStudentIdOrderByRequestedAtDesc(Long studentId);
    List<AcademicProfileChangeRequest> findAllByOrderByRequestedAtDesc();
    boolean existsByStudentIdAndStatus(Long studentId, AcademicChangeStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from AcademicProfileChangeRequest r where r.id = :id")
    Optional<AcademicProfileChangeRequest> findByIdForUpdate(@Param("id") Long id);
}
