package com.cts.springboot.controller;

import java.security.Principal;
import java.time.LocalDate;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.cts.springboot.dto.NotificationCreateRequestDTO;
import com.cts.springboot.dto.NotificationResponseDTO;
import com.cts.springboot.model.Notification.Category;
import com.cts.springboot.model.Notification.Status;
import com.cts.springboot.service.NotificationService;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/notifications")
@SecurityRequirement(name = "bearerAuth")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostMapping
    public ResponseEntity<NotificationResponseDTO> create(
            @Valid @RequestBody NotificationCreateRequestDTO requestDTO) {
        return ResponseEntity.status(HttpStatus.CREATED).body(notificationService.create(requestDTO));
    }

    @GetMapping
    public ResponseEntity<Page<NotificationResponseDTO>> getForUser(
            @RequestParam(required = false) Category category,
            @RequestParam(required = false) Status status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Principal principal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdDate"));
        return ResponseEntity.ok(
                notificationService.getForUser(principal.getName(), category, status, fromDate, toDate, pageable));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Long>> unreadCount(Principal principal) {
        return ResponseEntity.ok(Map.of("unreadCount", notificationService.unreadCount(principal.getName())));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<NotificationResponseDTO> markRead(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(notificationService.markRead(id, principal.getName()));
    }

    @PutMapping("/{id}/dismiss")
    public ResponseEntity<NotificationResponseDTO> dismiss(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(notificationService.dismiss(id, principal.getName()));
    }

    @PutMapping("/mark-all-read")
    public ResponseEntity<Map<String, Integer>> markAllRead(Principal principal) {
        return ResponseEntity.ok(Map.of("markedRead", notificationService.markAllRead(principal.getName())));
    }
}
