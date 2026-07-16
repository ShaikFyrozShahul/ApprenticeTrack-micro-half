package com.cts.springboot.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.dto.NotificationCreateRequestDTO;
import com.cts.springboot.dto.NotificationResponseDTO;
import com.cts.springboot.exception.InvalidNotificationStatusException;
import com.cts.springboot.exception.NotificationAccessDeniedException;
import com.cts.springboot.exception.NotificationNotFoundException;
import com.cts.springboot.exception.UserNotFoundException;
import com.cts.springboot.model.Notification;
import com.cts.springboot.model.Notification.Category;
import com.cts.springboot.model.Notification.Status;
import com.cts.springboot.model.User;
import com.cts.springboot.repository.NotificationRepository;
import com.cts.springboot.repository.UserRepository;

@Service
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationServiceImpl(NotificationRepository notificationRepository,
                                   UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public NotificationResponseDTO create(NotificationCreateRequestDTO dto) {
        Notification notification = Notification.builder()
                .userID(dto.getUserID())
                .message(dto.getMessage())
                .category(dto.getCategory())
                .status(Status.Unread)
                .build();
        return toResponseDTO(notificationRepository.save(notification));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NotificationResponseDTO> getForUser(String email, Category category, Status status,
                                                    LocalDate fromDate, LocalDate toDate, Pageable pageable) {
        Long userID = currentUserID(email);
        LocalDateTime from = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime to = toDate != null ? toDate.atTime(LocalTime.MAX) : null;
        return notificationRepository
                .findForUserWithFilters(userID, category, status, from, to, pageable)
                .map(this::toResponseDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public long unreadCount(String email) {
        return notificationRepository.countByUserIDAndStatus(currentUserID(email), Status.Unread);
    }

    @Override
    @Transactional
    public NotificationResponseDTO markRead(Long notificationID, String email) {
        Notification notification = ownedNotification(notificationID, email);
        if (notification.getStatus() != Status.Unread) {
            throw new InvalidNotificationStatusException(
                    "Only Unread notifications can be marked Read. Current status: "
                    + notification.getStatus() + ". NotificationID: " + notificationID);
        }
        notification.setStatus(Status.Read);
        return toResponseDTO(notificationRepository.save(notification));
    }

    @Override
    @Transactional
    public NotificationResponseDTO dismiss(Long notificationID, String email) {
        Notification notification = ownedNotification(notificationID, email);
        if (notification.getStatus() == Status.Dismissed) {
            throw new InvalidNotificationStatusException(
                    "Notification is already Dismissed. NotificationID: " + notificationID);
        }
        notification.setStatus(Status.Dismissed);
        return toResponseDTO(notificationRepository.save(notification));
    }

    @Override
    @Transactional
    public int markAllRead(String email) {
        return notificationRepository.markAllReadForUser(currentUserID(email));
    }

    // ── Helpers ────────────────────────────────────────────────────────────────
    private Long currentUserID(String email) {
        return userRepository.findByEmail(email)
                .map(User::getUserID)
                .orElseThrow(() -> new UserNotFoundException("User not found with email: " + email));
    }

    private Notification ownedNotification(Long notificationID, String email) {
        Notification notification = notificationRepository.findById(notificationID)
                .orElseThrow(() -> new NotificationNotFoundException(
                        "Notification not found with ID: " + notificationID));
        if (!notification.getUserID().equals(currentUserID(email))) {
            throw new NotificationAccessDeniedException(
                    "Notification " + notificationID + " does not belong to the authenticated user.");
        }
        return notification;
    }

    private NotificationResponseDTO toResponseDTO(Notification n) {
        return NotificationResponseDTO.builder()
                .notificationID(n.getNotificationID())
                .userID(n.getUserID())
                .message(n.getMessage())
                .category(n.getCategory())
                .status(n.getStatus())
                .createdDate(n.getCreatedDate())
                .build();
    }
}
