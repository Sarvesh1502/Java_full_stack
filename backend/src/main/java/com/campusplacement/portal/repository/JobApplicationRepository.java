package com.campusplacement.portal.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

import com.campusplacement.portal.entity.ApplicationStatus;
import com.campusplacement.portal.entity.JobApplication;

public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {

    List<JobApplication> findAllByOrderByAppliedAtAscIdAsc();

    List<JobApplication> findByStudentIdOrderByAppliedAtAscIdAsc(Long studentId);

    List<JobApplication> findByJobIdOrderByAppliedAtAscIdAsc(Long jobId);

    @Query("""
            SELECT a FROM JobApplication a
            WHERE (:studentId IS NULL OR a.student.id = :studentId)
              AND (:jobId IS NULL OR a.job.id = :jobId)
              AND (
                    :view = 'all'
                    OR (:view = 'active' AND a.status <> :rejected
                        AND NOT EXISTS (SELECT p.id FROM Placement p WHERE p.application = a))
                    OR (:view = 'completed' AND (a.status = :rejected
                        OR EXISTS (SELECT p.id FROM Placement p WHERE p.application = a)))
                  )
            ORDER BY a.appliedAt ASC, a.id ASC
            """)
    List<JobApplication> findForTpoManagement(
            @Param("view") String view,
            @Param("rejected") ApplicationStatus rejected,
            @Param("studentId") Long studentId,
            @Param("jobId") Long jobId);

    boolean existsByJobId(Long jobId);

    Optional<JobApplication> findByStudentIdAndJobId(Long studentId, Long jobId);

    boolean existsByStudentIdAndJobId(Long studentId, Long jobId);

}
