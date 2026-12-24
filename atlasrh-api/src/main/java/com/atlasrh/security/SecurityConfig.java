package com.atlasrh.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.core.Authentication;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.function.Supplier;

import static org.springframework.http.HttpMethod.*;

@Configuration
public class SecurityConfig {
    private static final String PORTAL = "/api/employee/{employeeId}";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            @Value("${atlasrh.jwt.secret:}") String secret) throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> error(res, 401, "Authentication required"))
                        .accessDeniedHandler((req, res, ex) -> error(res, 403, "Access denied")))
                .addFilterBefore(new JwtFilter(secret), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(a -> a
                        .requestMatchers(POST, "/api/auth/login").permitAll()
                        .requestMatchers(GET, "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs",
                                "/v3/api-docs/**", "/v3/api-docs.yaml").permitAll()
                        .requestMatchers(GET, "/api/departments", "/api/departments/{id}", "/api/employees",
                                "/api/employees/{id}", "/api/employees/manager/{id}/team",
                                "/api/contracts/employee/{id}").hasRole("RH")
                        .requestMatchers(POST, "/api/departments", "/api/employees", "/api/contracts").hasRole("RH")
                        .requestMatchers(PUT, "/api/departments/{id}", "/api/employees/{id}").hasRole("RH")
                        .requestMatchers(DELETE, "/api/departments/{id}").hasRole("RH")
                        .requestMatchers(PATCH, "/api/contracts/{id}/terminate").hasRole("RH")
                        .requestMatchers(GET, "/api/manager/pending-requests").hasRole("MANAGER")
                        .requestMatchers(PATCH, "/api/manager/leave-requests/{id}/decision").hasRole("MANAGER")
                        .requestMatchers(GET, PORTAL + "/leave-requests", PORTAL + "/leave-balances",
                                PORTAL + "/seniority").access(this::owner)
                        .requestMatchers(POST, PORTAL + "/leave-requests").access(this::owner)
                        .requestMatchers(PATCH, PORTAL + "/leave-requests/{id}/cancel").access(this::owner)
                        .anyRequest().denyAll()).build();
    }

    private AuthorizationDecision owner(Supplier<? extends Authentication> current, RequestAuthorizationContext request) {
        Authentication auth = current.get();
        return new AuthorizationDecision(auth.getAuthorities().stream()
                .anyMatch(role -> "ROLE_EMPLOYE".equals(role.getAuthority()))
                && auth.getPrincipal() instanceof EmployeePrincipal principal
                && Long.toString(principal.id()).equals(request.getVariables().get("employeeId")));
    }

    private void error(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().printf("{\"timestamp\":\"%s\",\"status\":%d,\"message\":\"%s\"}",
                LocalDateTime.now(), status, message);
    }
}
