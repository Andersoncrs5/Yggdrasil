package br.com.anderson.chat.configs.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Slf4j
@Component
public class CurrentUserProvider {

    public Optional<AuthenticatedUser> current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken token) || !token.isAuthenticated()) {
            return Optional.empty();
        }
        try {
            return Optional.of(AuthenticatedUser.from(token.getToken()));
        } catch (IllegalArgumentException | NullPointerException ex) {
            log.warn("Authenticated JWT has malformed identity claims: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public AuthenticatedUser require() {
        return current().orElseThrow(() ->
                new org.springframework.security.authentication.AuthenticationCredentialsNotFoundException("Authentication required"));
    }
}