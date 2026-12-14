package com.campusplacement.portal.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.campusplacement.portal.entity.Placement;

public interface PlacementRepository extends JpaRepository<Placement, Long> {

    List<Placement> findAllByOrderByCreatedAtAscIdAsc();

    boolean existsByApplicationId(Long applicationId);

}
