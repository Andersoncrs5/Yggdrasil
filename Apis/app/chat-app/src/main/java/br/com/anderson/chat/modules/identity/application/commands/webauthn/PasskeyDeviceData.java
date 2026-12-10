package br.com.anderson.chat.modules.identity.application.commands.webauthn;

import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import org.jspecify.annotations.NonNull;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record PasskeyDeviceData(
        @NonNull Optional<UUID> deviceId,
        @NonNull DevicePlatformEnum platform,
        @NonNull Optional<String> name,
        @NonNull Optional<String> appVersion
) {

    public PasskeyDeviceData {
        Objects.requireNonNull(deviceId, "deviceId");
        Objects.requireNonNull(platform, "platform");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(appVersion, "appVersion");
    }
}