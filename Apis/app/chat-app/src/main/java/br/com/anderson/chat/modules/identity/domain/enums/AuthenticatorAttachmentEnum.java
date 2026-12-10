package br.com.anderson.chat.modules.identity.domain.enums;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;

public enum AuthenticatorAttachmentEnum {

    PLATFORM("platform"),
    CROSS_PLATFORM("cross-platform");

    private final String dbValue;

    AuthenticatorAttachmentEnum(String dbValue) {
        this.dbValue = dbValue;
    }

    public String dbValue() {
        return dbValue;
    }

    public static AuthenticatorAttachmentEnum fromDbValue(String value) {
        return Arrays.stream(values())
                .filter(attachment -> attachment.dbValue.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown authenticator attachment: " + value));
    }

    public static @Nullable AuthenticatorAttachmentEnum fromDbValueOrNull(@Nullable String value) {
        return value == null ? null : fromDbValue(value);
    }
}