package com.atlasrh.security;

import com.atlasrh.entity.Employee;

/** Contrat attendu de feature/jwt : jeton signé, à durée de validité limitée. */
public interface JwtService {
    String generateToken(Employee employee);
}
