package br.com.anderson.chat.modules.identity.application.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

@ConfigurationProperties(prefix = "chat.identity.webauthn")
public record WebauthnProperties(
        String rpId,
        String rpName,
        Set<String> allowedOrigins,
        @DefaultValue("5m") Duration ceremonyTtl,
        @DefaultValue("60s") Duration timeout,
        @DefaultValue("10") int maxPasskeysPerUser,
        @DefaultValue("false") boolean userVerificationRequired
) {

    static final String ANDROID_ORIGIN_PREFIX = "android:apk-key-hash:";
    static final String LOCALHOST = "localhost";

    public WebauthnProperties {
        Objects.requireNonNull(rpId, "chat.identity.webauthn.rp-id is required");
        Objects.requireNonNull(rpName, "chat.identity.webauthn.rp-name is required");
        Objects.requireNonNull(allowedOrigins, "chat.identity.webauthn.allowed-origins is required");
        Objects.requireNonNull(ceremonyTtl, "ceremonyTtl");
        Objects.requireNonNull(timeout, "timeout");

        rpId = rpId.strip().toLowerCase(Locale.ROOT);
        rpName = rpName.strip();
        allowedOrigins = Set.copyOf(allowedOrigins);

        if (rpId.isEmpty() || rpId.contains("://") || rpId.contains("/") || rpId.contains(":")) {
            throw new IllegalArgumentException("rpId must be a bare domain without scheme, port or path: " + rpId);
        }
        if (rpName.isEmpty()) {
            throw new IllegalArgumentException("rpName must not be blank");
        }
        if (allowedOrigins.isEmpty()) {
            throw new IllegalArgumentException("at least one allowed origin is required");
        }
        requirePositive(ceremonyTtl, "ceremonyTtl");
        requirePositive(timeout, "timeout");
        if (maxPasskeysPerUser <= 0) {
            throw new IllegalArgumentException("maxPasskeysPerUser must be positive");
        }
        for (String origin : allowedOrigins) {
            validateOrigin(origin, rpId);
        }
    }

    private static void validateOrigin(String origin, String rpId) {
        if (origin.startsWith(ANDROID_ORIGIN_PREFIX)) {
            if (origin.length() == ANDROID_ORIGIN_PREFIX.length()) {
                throw new IllegalArgumentException("android origin must contain the apk key hash");
            }
            return;
        }

        URI uri;
        try {
            uri = URI.create(origin);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("invalid origin: " + origin, ex);
        }

        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme == null || host == null || (uri.getPath() != null && !uri.getPath().isEmpty())) {
            throw new IllegalArgumentException("origin must be scheme://host[:port] without path: " + origin);
        }

        String normalizedHost = host.toLowerCase(Locale.ROOT);
        boolean localDevelopment = LOCALHOST.equals(normalizedHost) && LOCALHOST.equals(rpId);
        if (!"https".equals(scheme) && !localDevelopment) {
            throw new IllegalArgumentException("origin must use https (http is only allowed for localhost): " + origin);
        }
        if (!normalizedHost.equals(rpId) && !normalizedHost.endsWith("." + rpId)) {
            throw new IllegalArgumentException("origin host " + host + " is not within rpId " + rpId);
        }
    }

    private static void requirePositive(Duration value, String name) {
        if (value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }
}