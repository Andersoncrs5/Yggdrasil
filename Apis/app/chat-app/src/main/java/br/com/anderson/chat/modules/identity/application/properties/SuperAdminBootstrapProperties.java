package br.com.anderson.chat.modules.identity.application.properties;

import org.jspecify.annotations.NullMarked;
import org.springframework.boot.context.properties.ConfigurationProperties;

@NullMarked
@ConfigurationProperties(prefix = "chat.identity.bootstrap.super-admin")
public record SuperAdminBootstrapProperties(
        String email,
        String phoneNumber,
        String displayName

) {
    public boolean enabled() {
        return !email.isBlank();
    }
}