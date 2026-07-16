package com.cts.springboot.service;

import com.cts.springboot.dto.UserRegistrationRequestDTO;
import com.cts.springboot.dto.UserRegistrationResponseDTO;

public interface UserService {

    UserRegistrationResponseDTO registerUser(UserRegistrationRequestDTO requestDTO);
}
