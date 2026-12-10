package br.com.anderson.chat.modules.identity.domain.enums;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;

public enum WebauthnRevokedReasonEnum {

    USER_REMOVED,
    ADMIN,
    COMPROMISED,
    ACCOUNT_DELETED;

    public String dbValue() {
        return name();
    }

    public boolean isSecurityIncident() {
        return this == COMPROMISED;
    }

    public static WebauthnRevokedReasonEnum fromDbValue(String value) {
        return Arrays.stream(values())
                .filter(reason -> reason.name().equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown webauthn revoked reason: " + value));
    }

    public static @Nullable WebauthnRevokedReasonEnum fromDbValueOrNull(@Nullable String value) {
        return value == null ? null : fromDbValue(value);
    }
}