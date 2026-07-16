package com.cts.auth.service;

import com.cts.auth.dto.LoginRequestDTO;
import com.cts.auth.dto.LoginResponseDTO;
import com.cts.auth.dto.RefreshTokenRequestDTO;
import com.cts.auth.dto.RefreshTokenResponseDTO;

public interface AuthService {

    LoginResponseDTO login(LoginRequestDTO requestDTO);

    RefreshTokenResponseDTO refreshToken(RefreshTokenRequestDTO requestDTO);
}
