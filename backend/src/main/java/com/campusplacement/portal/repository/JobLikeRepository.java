package com.campusplacement.portal.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.transaction.annotation.Transactional;

import com.campusplacement.portal.entity.JobLike;

public interface JobLikeRepository extends JpaRepository<JobLike, Long> {

    boolean existsByJobIdAndUserId(Long jobId, Long userId);

    long countByJobId(Long jobId);

    @Transactional
    @Modifying
    @Query("delete from JobLike l where l.job.id = :jobId and l.user.id = :userId")
    int deleteByJobIdAndUserId(@Param("jobId") Long jobId, @Param("userId") Long userId);

    /** Like counts for many jobs in ONE query: rows of [jobId, count]. */
    @Query("select l.job.id, count(l) from JobLike l where l.job.id in :jobIds group by l.job.id")
    List<Object[]> countByJobIds(@Param("jobIds") Collection<Long> jobIds);

    /** Which of these jobs the given user has liked, in ONE query. */
    @Query("select l.job.id from JobLike l where l.user.id = :userId and l.job.id in :jobIds")
    List<Long> findLikedJobIds(@Param("userId") Long userId, @Param("jobIds") Collection<Long> jobIds);

}
