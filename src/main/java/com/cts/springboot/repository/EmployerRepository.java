package com.cts.springboot.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.cts.springboot.model.Employer;
import com.cts.springboot.model.Employer.Status;

@Repository
public interface EmployerRepository extends JpaRepository<Employer, Long> {

    boolean existsByCompanyNameAndIndustrySector(String companyName, String industrySector);

    long countByStatus(Status status);

    /**
     * Paginated list with optional status, industrySector, and companyName filters.
     */
    @Query("SELECT e FROM Employer e WHERE " +
           "(:status IS NULL OR e.status = :status) AND " +
           "(:industrySector IS NULL OR LOWER(e.industrySector) = LOWER(:industrySector)) AND " +
           "(:companyName IS NULL OR LOWER(e.companyName) LIKE LOWER(CONCAT('%', :companyName, '%')))")
    Page<Employer> findAllWithFilters(
            @Param("status") Status status,
            @Param("industrySector") String industrySector,
            @Param("companyName") String companyName,
            Pageable pageable);
}
