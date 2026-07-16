package com.cts.springboot.repository;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.cts.springboot.model.Notification;
import com.cts.springboot.model.Notification.Category;
import com.cts.springboot.model.Notification.Status;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    long countByUserIDAndStatus(Long userID, Status status);

    /**
     * Paginated filtering for a single user by Category, Status, and date range.
     * Category/Status/dates are optional — null means no filter applied.
     */
    @Query("SELECT n FROM Notification n WHERE " +
           "n.userID = :userID AND " +
           "(:category IS NULL OR n.category = :category) AND " +
           "(:status IS NULL OR n.status = :status) AND " +
           "(:fromDate IS NULL OR n.createdDate >= :fromDate) AND " +
           "(:toDate IS NULL OR n.createdDate <= :toDate)")
    Page<Notification> findForUserWithFilters(
            @Param("userID") Long userID,
            @Param("category") Category category,
            @Param("status") Status status,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            Pageable pageable);

    @Modifying
    @Query("UPDATE Notification n SET n.status = 'Read' WHERE n.userID = :userID AND n.status = 'Unread'")
    int markAllReadForUser(@Param("userID") Long userID);
}
