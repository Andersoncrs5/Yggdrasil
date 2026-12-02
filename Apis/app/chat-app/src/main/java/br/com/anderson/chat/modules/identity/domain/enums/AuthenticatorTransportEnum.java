package br.com.anderson.chat.modules.identity.domain.enums;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public enum AuthenticatorTransportEnum {

    USB("usb"),
    NFC("nfc"),
    BLE("ble"),
    SMART_CARD("smart-card"),
    HYBRID("hybrid"),
    INTERNAL("internal");

    public static final int DB_MAX_LENGTH = 128;

    private final String webValue;

    AuthenticatorTransportEnum(String webValue) {
        this.webValue = webValue;
    }

    public String webValue() {
        return webValue;
    }

    public static Optional<AuthenticatorTransportEnum> fromWebValue(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String normalized = value.strip().toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(t -> t.webValue.equals(normalized))
                .findFirst();
    }

    public static Set<AuthenticatorTransportEnum> fromWebValues(Collection<String> values) {
        Objects.requireNonNull(values, "values");
        Set<AuthenticatorTransportEnum> result = EnumSet.noneOf(AuthenticatorTransportEnum.class);
        for (String value : values) {
            fromWebValue(value).ifPresent(result::add);
        }
        return result;
    }

    public static String toDbValue(Set<AuthenticatorTransportEnum> transports) {
        Objects.requireNonNull(transports, "transports");
        if (transports.isEmpty()) {
            return null;
        }
        return EnumSet.copyOf(transports).stream()
                .map(AuthenticatorTransportEnum::webValue)
                .collect(Collectors.joining(","));
    }

    public static Set<AuthenticatorTransportEnum> fromDbValue(String value) {
        if (value == null || value.isBlank()) {
            return EnumSet.noneOf(AuthenticatorTransportEnum.class);
        }
        return fromWebValues(Arrays.asList(value.split(",")));
    }
}