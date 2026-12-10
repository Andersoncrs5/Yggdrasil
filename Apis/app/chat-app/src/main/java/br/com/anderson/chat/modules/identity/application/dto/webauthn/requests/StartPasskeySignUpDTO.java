package br.com.anderson.chat.modules.identity.application.dto.webauthn.requests;

import br.com.anderson.chat.modules.identity.application.dto.webauthn.rules.WebauthnValidationRules;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record StartPasskeySignUpDTO(
        @Nullable @Pattern(regexp = WebauthnValidationRules.PHONE_REGEX) String phone,
        @Nullable @Email @Size(max = WebauthnValidationRules.EMAIL_MAX_LENGTH) String email,
        @NotBlank @Size(max = WebauthnValidationRules.DISPLAY_NAME_MAX_LENGTH) String displayName
) {
}