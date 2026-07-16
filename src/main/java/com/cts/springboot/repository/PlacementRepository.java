package com.cts.springboot.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.cts.springboot.model.Placement;

@Repository
public interface PlacementRepository extends JpaRepository<Placement, Long> {

    boolean existsByEmployerIDAndStatus(Long employerID, Placement.Status status);

    boolean existsByTraineeIDAndStatus(Long traineeID, Placement.Status status);

    /**
     * Paginated filtering by TraineeID, EmployerID, VacancyID, and Status.
     * All params optional — null means no filter applied.
     */
    @Query("SELECT p FROM Placement p WHERE " +
           "(:traineeID IS NULL OR p.traineeID = :traineeID) AND " +
           "(:employerID IS NULL OR p.employerID = :employerID) AND " +
           "(:vacancyID IS NULL OR p.vacancyID = :vacancyID) AND " +
           "(:status IS NULL OR p.status = :status)")
    Page<Placement> findAllWithFilters(
            @Param("traineeID") Long traineeID,
            @Param("employerID") Long employerID,
            @Param("vacancyID") Long vacancyID,
            @Param("status") Placement.Status status,
            Pageable pageable);

    long countByStatus(Placement.Status status);

    long countByEmployerID(Long employerID);

    long countByEmployerIDAndStatus(Long employerID, Placement.Status status);

    /** Distinct trainees that have at least one placement (any status). */
    @Query("SELECT COUNT(DISTINCT p.traineeID) FROM Placement p")
    long countDistinctPlacedTrainees();

    /** Distinct trainees that have a placement in the given status. */
    @Query("SELECT COUNT(DISTINCT p.traineeID) FROM Placement p WHERE p.status = :status")
    long countDistinctTraineesByStatus(@Param("status") Placement.Status status);
}
