package br.com.anderson.chat.modules.identity.domain.enums;

import java.util.Objects;

public enum RefreshTokenRevokedReasonEnum {
    LOGOUT,
    REUSE_DETECTED,
    DEVICE_REVOKED,
    ADMIN,
    PASSWORD_CHANGE;

    public boolean isSecurityIncident() {
        return this == REUSE_DETECTED;
    }

    public String dbValue() {
        return name();
    }

    public static RefreshTokenRevokedReasonEnum fromDbValue(String value) {
        Objects.requireNonNull(value, "value");
        for (RefreshTokenRevokedReasonEnum reason : values()) {
            if (reason.name().equals(value)) {
                return reason;
            }
        }
        throw new IllegalArgumentException("Unknown refresh token revoked reason in database: " + value);
    }
}