package com.ratvic.security;

import com.ratvic.user.AppUser;
import com.ratvic.user.Role;

import java.util.UUID;

public record UserPrincipal(UUID id, String email, Role role) {

    public static UserPrincipal from(AppUser user) {
        return new UserPrincipal(user.getId(), user.getEmail(), user.getRole());
    }
}
