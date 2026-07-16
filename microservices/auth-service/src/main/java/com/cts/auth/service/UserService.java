package com.cts.auth.service;

import com.cts.auth.dto.UserRegistrationRequestDTO;
import com.cts.auth.dto.UserRegistrationResponseDTO;

public interface UserService {

    UserRegistrationResponseDTO registerUser(UserRegistrationRequestDTO requestDTO);
}
