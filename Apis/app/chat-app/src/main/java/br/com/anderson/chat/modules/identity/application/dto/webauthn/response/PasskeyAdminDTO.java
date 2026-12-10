package br.com.anderson.chat.modules.identity.application.dto.webauthn.response;

import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorAttachmentEnum;
import br.com.anderson.chat.modules.identity.domain.enums.AuthenticatorTransportEnum;
import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

public record PasskeyAdminDTO(
        UUID id,
        UUID userId,
        @Nullable UUID registeredDeviceId,
        @Nullable String label,
        @Nullable UUID aaguid,
        @Nullable String attestationFormat,
        Set<AuthenticatorTransportEnum> transports,
        @Nullable AuthenticatorAttachmentEnum authenticatorAttachment,
        @Nullable Boolean discoverable,
        boolean uvInitialized,
        boolean backupEligible,
        boolean backupState,
        long signCount,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        @Nullable OffsetDateTime lastUsedAt,
        @Nullable OffsetDateTime deletedAt,
        @Nullable WebauthnRevokedReasonEnum revokedReason,
        long version
) {

    public static PasskeyAdminDTO from(WebauthnCredentialEntity credential) {
        return new PasskeyAdminDTO(
                credential.getId(),
                credential.getUserId(),
                credential.getRegisteredDeviceId(),
                credential.getLabel(),
                credential.getAaguid(),
                credential.getAttestationFormat(),
                credential.getTransports(),
                credential.getAuthenticatorAttachment(),
                credential.getDiscoverable(),
                credential.isUvInitialized(),
                credential.isBackupEligible(),
                credential.isBackupState(),
                credential.getSignCount(),
                credential.getCreatedAt(),
                credential.getUpdatedAt(),
                credential.getLastUsedAt(),
                credential.getDeletedAt(),
                credential.getRevokedReason(),
                credential.getVersion());
    }
}