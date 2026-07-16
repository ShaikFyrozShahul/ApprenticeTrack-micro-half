package com.cts.springboot.dto;

import com.cts.springboot.model.Notification.Category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class NotificationCreateRequestDTO {

    @NotNull(message = "UserID is required")
    private Long userID;

    @NotBlank(message = "Message is required")
    private String message;

    @NotNull(message = "Category is required")
    private Category category;

    public NotificationCreateRequestDTO() {}

    public Long getUserID() { return userID; }
    public String getMessage() { return message; }
    public Category getCategory() { return category; }

    public void setUserID(Long userID) { this.userID = userID; }
    public void setMessage(String message) { this.message = message; }
    public void setCategory(Category category) { this.category = category; }
}
