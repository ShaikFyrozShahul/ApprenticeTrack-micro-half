package com.cts.springboot.service;

import com.cts.springboot.model.Notification.Category;

/**
 * Trigger façade used by other modules to raise in-app notifications on key
 * events. Implementations persist notifications asynchronously so the
 * triggering API is not blocked.
 */
public interface NotificationDispatcher {

    /** Notify a user directly by their UserID. */
    void notifyUser(Long userID, String message, Category category);

    /** Notify a trainee (resolves the trainee's UserID first). */
    void notifyTrainee(Long traineeID, String message, Category category);
}
