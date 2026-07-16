package com.cts.springboot.dto;

/** Simple message envelope for status responses (e.g. password reset flow). */
public class MessageResponseDTO {
    private String message;

    public MessageResponseDTO() {}
    public MessageResponseDTO(String message) { this.message = message; }
    public String getMessage() { return message; }
    public void setMessage(String v) { this.message = v; }
}
