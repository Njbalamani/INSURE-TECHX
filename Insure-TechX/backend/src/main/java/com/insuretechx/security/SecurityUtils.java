package com.insuretechx.security;

import com.insuretechx.common.ApiException;
import com.insuretechx.common.enums.Role;
import com.insuretechx.identity.entity.User;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Set;
import java.util.stream.Collectors;

public final class SecurityUtils {

    private SecurityUtils() { }

    public static Authentication authentication() { return SecurityContextHolder.getContext().getAuthentication(); }

    public static String currentUsername() {
        Authentication auth = authentication();
        return auth == null ? null : auth.getName();
    }

    public static boolean isAuthenticated() {
        return authentication() != null && authentication().isAuthenticated()
                && !"anonymousUser".equals(authentication().getPrincipal());
    }

    public static Set<Role> currentRoles() {
        if (!isAuthenticated()) return Set.of();
        return authentication().getAuthorities().stream()
                .map(a -> a.getAuthority())
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> Role.valueOf(a.substring(5)))
                .collect(Collectors.toSet());
    }

    public static boolean hasRole(Role role) { return currentRoles().contains(role); }

    public static boolean isCustomer() { return hasRole(Role.CUSTOMER); }

    public static boolean isInternalUser() {
        return isAuthenticated() && !hasRole(Role.CUSTOMER);
    }

    public static void requireInternal() {
        if (!isInternalUser()) throw ApiException.forbidden("This operation is available to internal staff only");
    }

    public static User currentUser(CustomUserDetailsService service) {
        if (!isAuthenticated()) throw ApiException.forbidden("Authentication required");
        return service.loadEntity(currentUsername());
    }
}
