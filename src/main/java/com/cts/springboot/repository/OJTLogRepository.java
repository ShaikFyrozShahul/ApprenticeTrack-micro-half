package com.cts.springboot.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.cts.springboot.model.OJTLog;
import com.cts.springboot.model.OJTLog.Status;

@Repository
public interface OJTLogRepository extends JpaRepository<OJTLog, Long> {

    /**
     * Paginated filtering by Status and PlacementID (both optional).
     */
    @Query("SELECT l FROM OJTLog l WHERE " +
           "(:status IS NULL OR l.status = :status) AND " +
           "(:placementID IS NULL OR l.placementID = :placementID)")
    Page<OJTLog> findAllWithFilters(
            @Param("status") Status status,
            @Param("placementID") Long placementID,
            Pageable pageable);
}
