package com.cts.springboot.dto;

import com.cts.springboot.model.User.Role;

public class LoginResponseDTO {

    private Long userID;
    private String name;
    private Role role;
    private Long instituteID;
    private String accessToken;
    private String refreshToken;
    private long expiresInSeconds;
    private String tokenType;

    public LoginResponseDTO() {}

    public Long getUserID() { return userID; }
    public String getName() { return name; }
    public Role getRole() { return role; }
    public Long getInstituteID() { return instituteID; }
    public String getAccessToken() { return accessToken; }
    public String getRefreshToken() { return refreshToken; }
    public long getExpiresInSeconds() { return expiresInSeconds; }
    public String getTokenType() { return tokenType; }

    public void setUserID(Long v) { this.userID = v; }
    public void setName(String v) { this.name = v; }
    public void setRole(Role v) { this.role = v; }
    public void setInstituteID(Long v) { this.instituteID = v; }
    public void setAccessToken(String v) { this.accessToken = v; }
    public void setRefreshToken(String v) { this.refreshToken = v; }
    public void setExpiresInSeconds(long v) { this.expiresInSeconds = v; }
    public void setTokenType(String v) { this.tokenType = v; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private Long userID, instituteID; private String name, accessToken, refreshToken, tokenType;
        private Role role; private long expiresInSeconds;

        public Builder userID(Long v) { this.userID = v; return this; }
        public Builder name(String v) { this.name = v; return this; }
        public Builder role(Role v) { this.role = v; return this; }
        public Builder instituteID(Long v) { this.instituteID = v; return this; }
        public Builder accessToken(String v) { this.accessToken = v; return this; }
        public Builder refreshToken(String v) { this.refreshToken = v; return this; }
        public Builder expiresInSeconds(long v) { this.expiresInSeconds = v; return this; }
        public Builder tokenType(String v) { this.tokenType = v; return this; }

        public LoginResponseDTO build() {
            LoginResponseDTO d = new LoginResponseDTO();
            d.userID = userID; d.name = name; d.role = role; d.instituteID = instituteID;
            d.accessToken = accessToken; d.refreshToken = refreshToken;
            d.expiresInSeconds = expiresInSeconds; d.tokenType = tokenType;
            return d;
        }
    }
}