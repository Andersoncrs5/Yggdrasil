package br.com.anderson.chat.modules.identity.application.dto.webauthn.requests;

import br.com.anderson.chat.modules.identity.application.dto.webauthn.rules.WebauthnValidationRules;
import br.com.anderson.chat.modules.identity.domain.enums.device.DevicePlatformEnum;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

public record PasskeyDeviceDTO(
        @Nullable UUID deviceId,
        @NotNull DevicePlatformEnum platform,
        @Nullable @Size(max = WebauthnValidationRules.DEVICE_NAME_MAX_LENGTH) String name,
        @Nullable @Size(max = WebauthnValidationRules.APP_VERSION_MAX_LENGTH) String appVersion
) {
}