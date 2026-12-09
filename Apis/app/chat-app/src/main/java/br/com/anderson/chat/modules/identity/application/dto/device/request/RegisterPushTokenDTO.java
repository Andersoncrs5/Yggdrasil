package br.com.anderson.chat.modules.identity.application.dto.device.request;

import static br.com.anderson.chat.modules.identity.application.dto.device.rules.DeviceValidationRules.PROVIDER_REQUIRED_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.device.rules.DeviceValidationRules.PUSH_TOKEN_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.device.rules.DeviceValidationRules.TOKEN_REQUIRED_MESSAGE;

import br.com.anderson.chat.modules.identity.domain.enums.device.PushProviderEnum;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record RegisterPushTokenDTO(

        @NotNull(message = PROVIDER_REQUIRED_MESSAGE)
        @Nullable PushProviderEnum provider,

        @NotBlank(message = TOKEN_REQUIRED_MESSAGE)
        @Size(max = PUSH_TOKEN_MAX_LENGTH)
        @Nullable String token
) {
}