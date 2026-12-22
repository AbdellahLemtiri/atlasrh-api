package com.atlasrh.service;

import com.atlasrh.dto.request.LoginRequestDTO;
import com.atlasrh.dto.response.LoginResponseDTO;

public interface AuthService {
    LoginResponseDTO login(LoginRequestDTO dto);
}
