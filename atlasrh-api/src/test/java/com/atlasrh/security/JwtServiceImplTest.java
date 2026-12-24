package com.atlasrh.security;

import com.atlasrh.entity.Employee;
import com.atlasrh.entity.enums.Role;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(OutputCaptureExtension.class)
class JwtServiceImplTest {

    private static final Instant BASE_TIME = Instant.parse("2026-12-24T10:00:00Z");
    private static final long EXPIRATION_MS = 900_000L;

    private String testSecret;
    private String otherSecret;
    private MutableClock clock;
    private JwtServiceImpl jwtService;
    private Employee employee;

    @BeforeEach
    void setUp() {
        testSecret = UUID.randomUUID().toString();
        otherSecret = UUID.randomUUID().toString();
        clock = new MutableClock(BASE_TIME);
        jwtService = new JwtServiceImpl(testSecret, EXPIRATION_MS, clock);
        employee = Employee.builder()
                .id(42L)
                .email("sara.alami@atlasrh.com")
                .role(Role.RH)
                .build();
    }

    @Test
    @DisplayName("Génère et valide un jeton valide contenant l'ID employé, l'e-mail et le rôle")
    void validTokenCarriesEmployeeIdEmailAndRole() {
        String token = jwtService.generateToken(employee);

        assertThat(jwtService.isTokenValid(token)).isTrue();

        JwtClaims claims = jwtService.validateToken(token);
        assertThat(claims.employeeId()).isEqualTo(42L);
        assertThat(claims.email()).isEqualTo("sara.alami@atlasrh.com");
        assertThat(claims.getName()).isEqualTo("sara.alami@atlasrh.com");
        assertThat(claims.role()).isEqualTo(Role.RH);

        assertThat(jwtService.extractEmployeeId(token)).isEqualTo(42L);
        assertThat(jwtService.extractEmail(token)).isEqualTo("sara.alami@atlasrh.com");
        assertThat(jwtService.extractRole(token)).isEqualTo(Role.RH);
    }

    @Test
    @DisplayName("Respecte la durée d'expiration paramétrable et rejette un jeton expiré")
    void expiredTokenIsRejected() {
        String token = jwtService.generateToken(employee);

        clock.advance(Duration.ofMillis(EXPIRATION_MS - 1_000L));
        assertThat(jwtService.isTokenValid(token)).isTrue();

        clock.advance(Duration.ofSeconds(2));
        assertThat(jwtService.isTokenValid(token)).isFalse();
        assertThatThrownBy(() -> jwtService.validateToken(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    @DisplayName("Rejette un jeton dont la signature est invalide ou signé avec un autre secret")
    void tokenWithInvalidSignatureIsRejected() {
        JwtServiceImpl otherSigner = new JwtServiceImpl(otherSecret, EXPIRATION_MS, clock);
        String foreignToken = otherSigner.generateToken(employee);

        assertThat(jwtService.isTokenValid(foreignToken)).isFalse();
        assertThatThrownBy(() -> jwtService.validateToken(foreignToken))
                .isInstanceOf(SignatureException.class);

        String validToken = jwtService.generateToken(employee);
        String tamperedToken = validToken.substring(0, validToken.length() - 4) + "abcd";
        assertThat(jwtService.isTokenValid(tamperedToken)).isFalse();
        assertThatThrownBy(() -> jwtService.validateToken(tamperedToken))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("Refuse la configuration si le secret est absent, vide ou inférieur à 32 caractères")
    void rejectsMissingOrShortSecretAndInvalidExpiration() {
        assertThatThrownBy(() -> new JwtServiceImpl(null, EXPIRATION_MS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("obligatoire");

        assertThatThrownBy(() -> new JwtServiceImpl("", EXPIRATION_MS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("obligatoire");

        assertThatThrownBy(() -> new JwtServiceImpl(" ".repeat(35), EXPIRATION_MS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("obligatoire");

        assertThatThrownBy(() -> new JwtServiceImpl("a".repeat(31), EXPIRATION_MS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 caractères");

        assertThatThrownBy(() -> new JwtServiceImpl(testSecret, 0L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("positive");
    }

    @Test
    @DisplayName("Rejette les jetons absents, malformés ou aux claims incomplets")
    void rejectsBlankMalformedOrIncompleteClaimsTokens() {
        assertThat(jwtService.isTokenValid(null)).isFalse();
        assertThat(jwtService.isTokenValid("   ")).isFalse();
        assertThat(jwtService.isTokenValid("non.un.jwt")).isFalse();

        assertThatThrownBy(() -> jwtService.validateToken(null))
                .isInstanceOf(JwtException.class);

        SecretKey key = Keys.hmacShaKeyFor(testSecret.getBytes(StandardCharsets.UTF_8));
        Date exp = Date.from(BASE_TIME.plusMillis(EXPIRATION_MS));

        String withoutSubject = Jwts.builder()
                .claim(JwtServiceImpl.CLAIM_EMPLOYEE_ID, 42L)
                .claim(JwtServiceImpl.CLAIM_ROLE, "RH")
                .expiration(exp)
                .signWith(key)
                .compact();
        assertThatThrownBy(() -> jwtService.validateToken(withoutSubject))
                .isInstanceOf(JwtException.class);

        String withoutEmpId = Jwts.builder()
                .subject("sara@atlasrh.com")
                .claim(JwtServiceImpl.CLAIM_ROLE, "RH")
                .expiration(exp)
                .signWith(key)
                .compact();
        assertThatThrownBy(() -> jwtService.validateToken(withoutEmpId))
                .isInstanceOf(JwtException.class);

        String withoutRole = Jwts.builder()
                .subject("sara@atlasrh.com")
                .claim(JwtServiceImpl.CLAIM_EMPLOYEE_ID, 42L)
                .expiration(exp)
                .signWith(key)
                .compact();
        assertThatThrownBy(() -> jwtService.validateToken(withoutRole))
                .isInstanceOf(JwtException.class);

        String unknownRole = Jwts.builder()
                .subject("sara@atlasrh.com")
                .claim(JwtServiceImpl.CLAIM_EMPLOYEE_ID, 42L)
                .claim(JwtServiceImpl.CLAIM_ROLE, "SUPERADMIN")
                .expiration(exp)
                .signWith(key)
                .compact();
        assertThatThrownBy(() -> jwtService.validateToken(unknownRole))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("Refuse de générer un jeton si les informations de l'employé sont incomplètes")
    void rejectsIncompleteEmployeeWhenGeneratingToken() {
        assertThatThrownBy(() -> jwtService.generateToken(null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> jwtService.generateToken(Employee.builder().email("a@b.c").role(Role.EMPLOYE).build()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> jwtService.generateToken(Employee.builder().id(1L).email(" ").role(Role.EMPLOYE).build()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> jwtService.generateToken(Employee.builder().id(1L).email("a@b.c").role(null).build()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Aucun jeton complet ni secret n'est journalisé lors des opérations")
    void neverLogsFullTokenOrSecret(CapturedOutput output) {
        String validToken = jwtService.generateToken(employee);
        jwtService.validateToken(validToken);

        JwtServiceImpl otherSigner = new JwtServiceImpl(otherSecret, EXPIRATION_MS, clock);
        String invalidSigToken = otherSigner.generateToken(employee);
        jwtService.isTokenValid(invalidSigToken);

        clock.advance(Duration.ofMillis(EXPIRATION_MS + 5_000L));
        jwtService.isTokenValid(validToken);

        assertThat(output.getAll())
                .doesNotContain(validToken)
                .doesNotContain(invalidSigToken)
                .doesNotContain(testSecret)
                .doesNotContain(otherSecret);
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        private void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
