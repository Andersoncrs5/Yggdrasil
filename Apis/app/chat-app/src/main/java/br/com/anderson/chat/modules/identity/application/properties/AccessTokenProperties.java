package br.com.anderson.chat.modules.identity.application.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.Objects;

@ConfigurationProperties(prefix = "chat.identity.access-token")
public record AccessTokenProperties(
        @DefaultValue("yggdrasil") String issuer,
        @DefaultValue("15m") Duration ttl,
        String secret
) {

    public AccessTokenProperties {
        Objects.requireNonNull(issuer, "issuer");
        Objects.requireNonNull(ttl, "ttl");
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("chat.identity.access-token.secret is required");
        }
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive");
        }
    }

    @Override
    public String toString() {
        return "AccessTokenProperties[issuer=" + issuer + ", ttl=" + ttl + "]";
    }
}