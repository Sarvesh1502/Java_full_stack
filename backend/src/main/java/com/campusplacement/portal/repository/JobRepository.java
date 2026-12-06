package com.campusplacement.portal.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.campusplacement.portal.entity.Job;

public interface JobRepository extends JpaRepository<Job, Long> {

    List<Job> findByCompanyId(Long companyId);

    /** All jobs with their company in ONE query (newest first) — avoids a query per job. */
    @Query("select j from Job j join fetch j.company order by j.createdAt desc, j.id desc")
    List<Job> findAllWithCompany();

    @Query("select j from Job j join fetch j.company where j.id = :id")
    Optional<Job> findByIdWithCompany(@Param("id") Long id);

    /** Required skills of many jobs in ONE query: rows of [jobId, skill]. */
    @Query("select j.id, s from Job j join j.requiredSkills s where j.id in :jobIds")
    List<Object[]> findRequiredSkills(@Param("jobIds") Collection<Long> jobIds);

    /** Eligible branches of many jobs in ONE query: rows of [jobId, branch]. */
    @Query("select j.id, b from Job j join j.eligibleBranches b where j.id in :jobIds")
    List<Object[]> findEligibleBranches(@Param("jobIds") Collection<Long> jobIds);

}
