package com.cts.springboot.dto;

public class RefreshTokenResponseDTO {

    private String accessToken;
    private String refreshToken;
    private long expiresInSeconds;
    private String tokenType;

    public RefreshTokenResponseDTO() {}

    public String getAccessToken() { return accessToken; }
    public String getRefreshToken() { return refreshToken; }
    public long getExpiresInSeconds() { return expiresInSeconds; }
    public String getTokenType() { return tokenType; }
    public void setAccessToken(String v) { this.accessToken = v; }
    public void setRefreshToken(String v) { this.refreshToken = v; }
    public void setExpiresInSeconds(long v) { this.expiresInSeconds = v; }
    public void setTokenType(String v) { this.tokenType = v; }

    public static Builder builder() { return new Builder(); }
    public static class Builder {
        private String accessToken, refreshToken, tokenType; private long expiresInSeconds;
        public Builder accessToken(String v) { this.accessToken = v; return this; }
        public Builder refreshToken(String v) { this.refreshToken = v; return this; }
        public Builder expiresInSeconds(long v) { this.expiresInSeconds = v; return this; }
        public Builder tokenType(String v) { this.tokenType = v; return this; }
        public RefreshTokenResponseDTO build() {
            RefreshTokenResponseDTO d = new RefreshTokenResponseDTO();
            d.accessToken = accessToken; d.refreshToken = refreshToken;
            d.expiresInSeconds = expiresInSeconds; d.tokenType = tokenType; return d;
        }
    }
}