package com.atlasrh.security;

import com.atlasrh.entity.Employee;
import com.atlasrh.entity.enums.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Objects;

@Service
public class JwtServiceImpl implements JwtService {

    static final int MIN_SECRET_LENGTH = 32;
    static final String CLAIM_EMPLOYEE_ID = "employeeId";
    static final String CLAIM_ROLE = "role";

    private final SecretKey secretKey;
    private final long expirationMs;
    private final Clock clock;

    @Autowired
    public JwtServiceImpl(
            @Value("${jwt.secret:}") String secret,
            @Value("${jwt.expiration-ms:3600000}") long expirationMs
    ) {
        this(secret, expirationMs, Clock.systemUTC());
    }

    public JwtServiceImpl(String secret, long expirationMs, Clock clock) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("Le secret JWT (JWT_SECRET) est obligatoire");
        }
        String trimmed = secret.trim();
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (trimmed.length() < MIN_SECRET_LENGTH || keyBytes.length < MIN_SECRET_LENGTH) {
            throw new IllegalStateException("Le secret JWT doit contenir au moins 32 caractères");
        }
        if (expirationMs <= 0) {
            throw new IllegalStateException("La durée de validité du jeton JWT doit être strictement positive");
        }
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMs = expirationMs;
        this.clock = Objects.requireNonNull(clock, "L'horloge (Clock) ne peut pas être nulle");
    }

    @Override
    public String generateToken(Employee employee) {
        if (employee == null) {
            throw new IllegalArgumentException("L'employé est obligatoire pour générer un jeton");
        }
        if (employee.getId() == null) {
            throw new IllegalArgumentException("L'identifiant de l'employé est obligatoire");
        }
        if (employee.getEmail() == null || employee.getEmail().isBlank()) {
            throw new IllegalArgumentException("L'e-mail de l'employé est obligatoire");
        }
        if (employee.getRole() == null) {
            throw new IllegalArgumentException("Le rôle de l'employé est obligatoire");
        }

        Instant now = clock.instant();
        return Jwts.builder()
                .subject(employee.getEmail())
                .claim(CLAIM_EMPLOYEE_ID, employee.getId())
                .claim(CLAIM_ROLE, employee.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expirationMs)))
                .signWith(secretKey)
                .compact();
    }

    @Override
    public JwtClaims validateToken(String token) {
        if (token == null || token.isBlank()) {
            throw new JwtException("Jeton JWT absent ou vide");
        }

        Claims claims = Jwts.parser()
                .verifyWith(secretKey)
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        if (claims.getExpiration() == null) {
            throw new JwtException("Expiration absente du jeton JWT");
        }
        String email = claims.getSubject();
        if (email == null || email.isBlank()) {
            throw new JwtException("Sujet (e-mail) absent du jeton JWT");
        }

        Long employeeId = claims.get(CLAIM_EMPLOYEE_ID, Long.class);
        if (employeeId == null || employeeId <= 0) {
            throw new JwtException("Identifiant employé absent du jeton JWT");
        }

        String roleName = claims.get(CLAIM_ROLE, String.class);
        if (roleName == null || roleName.isBlank()) {
            throw new JwtException("Rôle absent du jeton JWT");
        }

        final Role role;
        try {
            role = Role.valueOf(roleName);
        } catch (IllegalArgumentException ex) {
            throw new JwtException("Rôle invalide dans le jeton JWT");
        }

        return new JwtClaims(employeeId, email, role);
    }

    @Override
    public boolean isTokenValid(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        try {
            validateToken(token);
            return true;
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    @Override
    public Long extractEmployeeId(String token) {
        return validateToken(token).employeeId();
    }

    @Override
    public String extractEmail(String token) {
        return validateToken(token).email();
    }

    @Override
    public Role extractRole(String token) {
        return validateToken(token).role();
    }
}
