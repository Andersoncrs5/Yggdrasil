package br.com.anderson.chat.modules.identity.application.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.Objects;

@ConfigurationProperties(prefix = "chat.identity.permission-cache")
public record PermissionCacheProperties(@DefaultValue("1h") Duration ttl) {

    public PermissionCacheProperties {
        Objects.requireNonNull(ttl, "ttl");
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive");
        }
    }
}