package com.cts.springboot.service;

import java.util.logging.Logger;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cts.springboot.model.Notification;
import com.cts.springboot.model.Notification.Category;
import com.cts.springboot.repository.NotificationRepository;
import com.cts.springboot.repository.TraineeRepository;

/**
 * Persists in-app notifications asynchronously. Runs on a separate thread
 * ({@link Async}) so the triggering API returns without waiting for the write.
 */
@Service
public class NotificationDispatcherImpl implements NotificationDispatcher {

    private static final Logger log = Logger.getLogger(NotificationDispatcherImpl.class.getName());

    private final NotificationRepository notificationRepository;
    private final TraineeRepository traineeRepository;

    public NotificationDispatcherImpl(NotificationRepository notificationRepository,
                                      TraineeRepository traineeRepository) {
        this.notificationRepository = notificationRepository;
        this.traineeRepository = traineeRepository;
    }

    @Override
    @Async
    @Transactional
    public void notifyUser(Long userID, String message, Category category) {
        if (userID == null) {
            log.warning("Skipping notification with null userID: " + message);
            return;
        }
        notificationRepository.save(Notification.builder()
                .userID(userID)
                .message(message)
                .category(category)
                .status(Notification.Status.Unread)
                .build());
    }

    @Override
    @Async
    @Transactional
    public void notifyTrainee(Long traineeID, String message, Category category) {
        Long userID = traineeRepository.findById(traineeID)
                .map(t -> t.getUserID())
                .orElse(null);
        if (userID == null) {
            log.warning("Cannot notify trainee " + traineeID + " (no linked user): " + message);
            return;
        }
        notifyUserInternal(userID, message, category);
    }

    private void notifyUserInternal(Long userID, String message, Category category) {
        notificationRepository.save(Notification.builder()
                .userID(userID)
                .message(message)
                .category(category)
                .status(Notification.Status.Unread)
                .build());
    }
}
