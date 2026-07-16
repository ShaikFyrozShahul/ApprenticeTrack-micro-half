package com.cts.springboot.service;

import com.cts.springboot.dto.LoginRequestDTO;
import com.cts.springboot.dto.LoginResponseDTO;
import com.cts.springboot.dto.RefreshTokenRequestDTO;
import com.cts.springboot.dto.RefreshTokenResponseDTO;

public interface AuthService {

    LoginResponseDTO login(LoginRequestDTO requestDTO);

    RefreshTokenResponseDTO refreshToken(RefreshTokenRequestDTO requestDTO);
}
