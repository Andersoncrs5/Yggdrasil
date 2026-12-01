package br.com.anderson.chat.modules.identity.domain.enums.device;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

public enum DevicePlatformEnum {

    WEB,
    ANDROID,
    IOS,
    DESKTOP;

    public Set<PushProviderEnum> supportedPushProviders() {
        return switch (this) {
            case WEB -> EnumSet.of(PushProviderEnum.WEB_PUSH);
            case ANDROID -> EnumSet.of(PushProviderEnum.FCM);
            case IOS -> EnumSet.of(PushProviderEnum.APNS, PushProviderEnum.FCM);
            case DESKTOP -> EnumSet.of(PushProviderEnum.WEB_PUSH);
        };
    }

    public boolean supports(PushProviderEnum provider) {
        Objects.requireNonNull(provider, "provider");
        return supportedPushProviders().contains(provider);
    }

    public boolean isMobile() {
        return this == ANDROID || this == IOS;
    }

    public String dbValue() {
        return name();
    }

    public static DevicePlatformEnum fromDbValue(String value) {
        Objects.requireNonNull(value, "value");
        for (DevicePlatformEnum platform : values()) {
            if (platform.name().equals(value)) {
                return platform;
            }
        }
        throw new IllegalArgumentException("Unknown device platform in database: " + value);
    }
}