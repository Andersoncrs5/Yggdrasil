package br.com.anderson.chat.modules.identity.application.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.Objects;

@ConfigurationProperties(prefix = "chat.identity.refresh-token")
public record RefreshTokenProperties(
        @DefaultValue("30d") Duration ttl,
        @DefaultValue("90d") Duration familyLifetime,
        @DefaultValue("30s") Duration reuseGracePeriod,
        @DefaultValue("7d") Duration purgeRetention,
        @DefaultValue("1000") int purgeBatchSize
) {

    public RefreshTokenProperties {
        Objects.requireNonNull(ttl, "ttl");
        Objects.requireNonNull(familyLifetime, "familyLifetime");
        Objects.requireNonNull(reuseGracePeriod, "reuseGracePeriod");
        Objects.requireNonNull(purgeRetention, "purgeRetention");
        requirePositive(ttl, "ttl");
        requirePositive(familyLifetime, "familyLifetime");
        requirePositive(purgeRetention, "purgeRetention");
        if (reuseGracePeriod.isNegative()) {
            throw new IllegalArgumentException("reuseGracePeriod must not be negative");
        }
        if (ttl.compareTo(familyLifetime) > 0) {
            throw new IllegalArgumentException("ttl must not be greater than familyLifetime");
        }
        if (purgeBatchSize <= 0) {
            throw new IllegalArgumentException("purgeBatchSize must be positive");
        }
    }

    private static void requirePositive(Duration value, String name) {
        if (value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }
}