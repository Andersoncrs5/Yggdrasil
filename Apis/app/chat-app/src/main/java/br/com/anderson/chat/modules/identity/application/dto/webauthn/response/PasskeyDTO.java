package br.com.anderson.chat.modules.identity.application.dto.webauthn.response;

import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorAttachmentEnum;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

public record PasskeyDTO(
        UUID id,
        @Nullable String label,
        @Nullable AuthenticatorAttachmentEnum authenticatorAttachment,
        @Nullable Boolean discoverable,
        boolean synced,
        boolean registeredOnThisDevice,
        OffsetDateTime createdAt,
        @Nullable OffsetDateTime lastUsedAt,
        long version
) {

    public static PasskeyDTO from(WebauthnCredentialEntity credential, UUID currentDeviceId) {
        return new PasskeyDTO(
                credential.getId(),
                credential.getLabel(),
                credential.getAuthenticatorAttachment(),
                credential.getDiscoverable(),
                credential.isSynced(),
                credential.wasRegisteredOn(currentDeviceId),
                credential.getCreatedAt(),
                credential.getLastUsedAt(),
                credential.getVersion());
    }
}