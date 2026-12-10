package br.com.anderson.chat.modules.identity.application.dto.webauthn.requests;

import br.com.anderson.chat.modules.identity.application.dto.webauthn.rules.WebauthnValidationRules;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record StartPasskeyLoginDTO(
        @Nullable @Size(max = WebauthnValidationRules.IDENTIFIER_MAX_LENGTH) String identifier
) {
}