package com.atlasrh.security;

import com.atlasrh.entity.Employee;
import com.atlasrh.entity.enums.Role;

public interface JwtService {

    String generateToken(Employee employee);

    JwtClaims validateToken(String token);

    boolean isTokenValid(String token);

    Long extractEmployeeId(String token);

    String extractEmail(String token);

    Role extractRole(String token);
}
