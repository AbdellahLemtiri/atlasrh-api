package com.atlasrh.security;

import java.security.Principal;

public record EmployeePrincipal(long id, String email) implements Principal {
    @Override
    public String getName() {
        return email;
    }
}
