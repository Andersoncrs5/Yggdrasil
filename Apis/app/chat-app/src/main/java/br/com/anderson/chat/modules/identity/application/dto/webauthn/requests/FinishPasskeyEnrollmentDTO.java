package br.com.anderson.chat.modules.identity.application.dto.webauthn.requests;

import br.com.anderson.chat.modules.identity.application.dto.webauthn.rules.WebauthnValidationRules;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorAttachmentEnum;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

public record FinishPasskeyEnrollmentDTO(
        @NotNull UUID ceremonyId,
        @NotNull JsonNode credential,
        @Nullable AuthenticatorAttachmentEnum authenticatorAttachment,
        @Nullable Boolean discoverable,
        @Nullable @Size(max = WebauthnValidationRules.LABEL_MAX_LENGTH) String label,
        @NotNull @Valid PasskeyDeviceDTO device
) {
}
