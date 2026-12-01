package br.com.anderson.chat.modules.identity.domain.enums.device;

import java.util.Objects;

public enum PushProviderEnum {
    FCM,
    APNS,
    WEB_PUSH;
    public String dbValue() {
        return name();
    }

    public static PushProviderEnum fromDbValue(String value) {
        Objects.requireNonNull(value, "value");
        for (PushProviderEnum provider : values()) {
            if (provider.name().equals(value)) {
                return provider;
            }
        }
        throw new IllegalArgumentException("Unknown push provider in database: " + value);
    }
}