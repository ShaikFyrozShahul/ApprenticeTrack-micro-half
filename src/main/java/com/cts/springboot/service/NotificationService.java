package com.cts.springboot.service;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.NotificationCreateRequestDTO;
import com.cts.springboot.dto.NotificationResponseDTO;
import com.cts.springboot.model.Notification.Category;
import com.cts.springboot.model.Notification.Status;

public interface NotificationService {

    NotificationResponseDTO create(NotificationCreateRequestDTO dto);

    Page<NotificationResponseDTO> getForUser(String email, Category category, Status status,
                                             LocalDate fromDate, LocalDate toDate, Pageable pageable);

    long unreadCount(String email);

    NotificationResponseDTO markRead(Long notificationID, String email);

    NotificationResponseDTO dismiss(Long notificationID, String email);

    int markAllRead(String email);
}
