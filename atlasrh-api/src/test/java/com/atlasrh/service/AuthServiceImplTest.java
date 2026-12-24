package com.atlasrh.service;

import com.atlasrh.dto.request.LoginRequestDTO;
import com.atlasrh.entity.Employee;
import com.atlasrh.exception.InvalidCredentialsException;
import com.atlasrh.repository.EmployeeRepository;
import com.atlasrh.security.JwtService;
import com.atlasrh.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String EMAIL = "sara@atlasrh.com";

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private JwtService jwtService;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private AuthServiceImpl authService;
    private Employee employee;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(employeeRepository, encoder, jwtService);
        employee = Employee.builder().email(EMAIL).passwordHash(encoder.encode("bon-mot-de-passe")).build();
    }

    @Test
    void validAccountReceivesToken() {
        when(employeeRepository.findByEmail(EMAIL)).thenReturn(Optional.of(employee));
        when(jwtService.generateToken(employee)).thenReturn("jeton");

        assertThat(authService.login(request("bon-mot-de-passe")).token()).isEqualTo("jeton");
    }

    @Test
    void wrongPasswordIsRejected() {
        when(employeeRepository.findByEmail(EMAIL)).thenReturn(Optional.of(employee));

        assertRejected("mauvais");
    }

    @Test
    void unknownAccountIsRejected() {
        when(employeeRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertRejected("bon-mot-de-passe");
    }

    @Test
    void accountWithoutPasswordIsRejected() {
        employee.setPasswordHash(null);
        when(employeeRepository.findByEmail(EMAIL)).thenReturn(Optional.of(employee));

        assertRejected("bon-mot-de-passe");
    }

    private void assertRejected(String password) {
        assertThatThrownBy(() -> authService.login(request(password)))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Email ou mot de passe incorrect");
        verify(jwtService, never()).generateToken(any());
    }

    private LoginRequestDTO request(String password) {
        LoginRequestDTO dto = new LoginRequestDTO();
        dto.setEmail(EMAIL);
        dto.setPassword(password);
        return dto;
    }
}
