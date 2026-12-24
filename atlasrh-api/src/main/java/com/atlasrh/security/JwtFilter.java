package com.atlasrh.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;

class JwtFilter extends OncePerRequestFilter {
    private final JwtParser parser;

    JwtFilter(String secret) {
        parser = secret.isBlank() ? null : Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret))).build();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (parser != null && header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            try {
                Claims claims = parser.parseSignedClaims(header.substring(7)).getPayload();
                String email = claims.getSubject();
                String role = claims.get("role", String.class);
                Long id = claims.get("id", Long.class);
                if (claims.getExpiration() != null && email != null && !email.isBlank()
                        && id != null && id > 0 && role != null && Set.of("RH", "MANAGER", "EMPLOYE").contains(role)) {
                    var auth = UsernamePasswordAuthenticationToken.authenticated(new EmployeePrincipal(id, email), null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + role)));
                    var context = SecurityContextHolder.createEmptyContext();
                    context.setAuthentication(auth);
                    SecurityContextHolder.setContext(context);
                }
            } catch (JwtException | IllegalArgumentException invalid) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }
}
