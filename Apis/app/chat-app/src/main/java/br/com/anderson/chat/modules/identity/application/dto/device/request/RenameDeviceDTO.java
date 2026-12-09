package br.com.anderson.chat.modules.identity.application.dto.device.request;

import static br.com.anderson.chat.modules.identity.application.dto.device.rules.DeviceValidationRules.NAME_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.device.rules.DeviceValidationRules.VERSION_REQUIRED_MESSAGE;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record RenameDeviceDTO(

        @NotNull(message = VERSION_REQUIRED_MESSAGE)
        @Min(0)
        @Nullable Long version,

        @Size(max = NAME_MAX_LENGTH)
        @Nullable String name
) {
}