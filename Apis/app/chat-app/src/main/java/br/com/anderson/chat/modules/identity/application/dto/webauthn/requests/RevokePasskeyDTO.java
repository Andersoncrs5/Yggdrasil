package br.com.anderson.chat.modules.identity.application.dto.webauthn.requests;

import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

public record RevokePasskeyDTO(@NotNull WebauthnRevokedReasonEnum reason) {

    @AssertTrue(message = "reason must be ADMIN or COMPROMISED")
    public boolean isAdministrativeReason() {
        return reason == null
                || reason == WebauthnRevokedReasonEnum.ADMIN
                || reason == WebauthnRevokedReasonEnum.COMPROMISED;
    }
}