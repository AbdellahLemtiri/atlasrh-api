package com.atlasrh.service.impl;

import com.atlasrh.dto.request.LoginRequestDTO;
import com.atlasrh.dto.response.LoginResponseDTO;
import com.atlasrh.entity.Employee;
import com.atlasrh.exception.InvalidCredentialsException;
import com.atlasrh.repository.EmployeeRepository;
import com.atlasrh.security.JwtService;
import com.atlasrh.service.AuthService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class AuthServiceImpl implements AuthService {

    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String dummyHash;

    public AuthServiceImpl(EmployeeRepository employeeRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Override
    public LoginResponseDTO login(LoginRequestDTO dto) {
        Optional<Employee> found = employeeRepository.findByEmail(dto.getEmail());

        // Compte inconnu : on vérifie quand même un hash, pour un temps de réponse comparable
        String hash = found.map(Employee::getPasswordHash).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(dto.getPassword(), hash);

        if (!matches || found.isEmpty()) {
            throw new InvalidCredentialsException();
        }
        return new LoginResponseDTO(jwtService.generateToken(found.get()), "Bearer");
    }
}
