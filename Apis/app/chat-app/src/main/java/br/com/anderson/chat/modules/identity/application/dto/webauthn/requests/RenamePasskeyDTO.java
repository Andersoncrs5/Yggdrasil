package br.com.anderson.chat.modules.identity.application.dto.webauthn.requests;

import br.com.anderson.chat.modules.identity.application.dto.webauthn.rules.WebauthnValidationRules;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record RenamePasskeyDTO(
        @NotNull @PositiveOrZero Long version,
        @Nullable @Size(max = WebauthnValidationRules.LABEL_MAX_LENGTH) String label
) {
}