package br.com.anderson.chat.configs.security;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record AuthenticatedUser(UUID userId, UUID deviceId, Set<String> roles) {

    public AuthenticatedUser {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(deviceId, "deviceId");
        roles = Set.copyOf(Objects.requireNonNull(roles, "roles"));
    }

    public static AuthenticatedUser from(Jwt jwt) {
        Objects.requireNonNull(jwt, "jwt");
        UUID userId = UUID.fromString(Objects.requireNonNull(jwt.getSubject(), "sub"));
        UUID deviceId = UUID.fromString(Objects.requireNonNull(jwt.getClaimAsString(SecurityConstants.DEVICE_CLAIM), "did"));
        List<String> claim = Optional.ofNullable(jwt.getClaimAsStringList(SecurityConstants.ROLES_CLAIM)).orElse(List.of());
        Set<String> roles = claim.stream()
                .filter(Objects::nonNull)
                .map(role -> role.strip().toUpperCase(Locale.ROOT))
                .filter(role -> !role.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        return new AuthenticatedUser(userId, deviceId, roles);
    }

    public boolean hasRole(String role) {
        return roles.contains(role.strip().toUpperCase(Locale.ROOT));
    }

    public boolean isSuperAdmin() {
        return roles.contains(SecurityConstants.SUPER_ADMIN_ROLE);
    }
}