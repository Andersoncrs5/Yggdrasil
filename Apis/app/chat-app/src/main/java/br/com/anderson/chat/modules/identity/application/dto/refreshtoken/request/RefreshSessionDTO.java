package br.com.anderson.chat.modules.identity.application.dto.refreshtoken.request;

import static br.com.anderson.chat.modules.identity.application.dto.refreshtoken.rules.RefreshTokenValidationRules.APP_VERSION_MAX_LENGTH;
import static br.com.anderson.chat.modules.identity.application.dto.refreshtoken.rules.RefreshTokenValidationRules.RAW_TOKEN_MESSAGE;
import static br.com.anderson.chat.modules.identity.application.dto.refreshtoken.rules.RefreshTokenValidationRules.RAW_TOKEN_REGEX;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record RefreshSessionDTO(

        @Pattern(regexp = RAW_TOKEN_REGEX, message = RAW_TOKEN_MESSAGE)
        @Nullable String refreshToken,

        @Size(max = APP_VERSION_MAX_LENGTH)
        @Nullable String appVersion
) {
}