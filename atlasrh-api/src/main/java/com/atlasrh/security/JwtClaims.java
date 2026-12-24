package com.atlasrh.security;

import com.atlasrh.entity.enums.Role;

import java.security.Principal;

public record JwtClaims(Long employeeId, String email, Role role) implements Principal {

    @Override
    public String getName() {
        return email;
    }
}
