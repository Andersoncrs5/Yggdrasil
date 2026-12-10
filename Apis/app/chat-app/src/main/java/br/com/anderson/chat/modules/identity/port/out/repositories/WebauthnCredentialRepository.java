package br.com.anderson.chat.modules.identity.port.out.repositories;

import br.com.anderson.chat.modules.identity.application.dto.webauthn.filter.WebauthnCredentialFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.WebauthnCredentialEntity;
import br.com.anderson.chat.modules.identity.domain.enums.WebauthnRevokedReasonEnum;
import br.com.anderson.chat.shared.bases.repository.GenericRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WebauthnCredentialRepository
        extends GenericRepository<WebauthnCredentialEntity, WebauthnCredentialFilterDTO> {

    Optional<WebauthnCredentialEntity> findByCredentialId(byte[] credentialId);

    boolean existsByCredentialId(byte[] credentialId);

    boolean recordAssertion(UUID id, long newSignCount, boolean backupState, boolean userVerified);

    boolean softDeleteByIdAndUserId(UUID id, UUID userId);

    int softDeleteAllByUserId(UUID userId);

    Optional<WebauthnCredentialEntity> findActiveByCredentialId(byte[] credentialId);

    List<WebauthnCredentialEntity> findAllActiveByUserId(UUID userId);

    long countActiveByUserId(UUID userId);

    boolean recordUse(UUID id,
                      long expectedSignCount,
                      long newSignCount,
                      boolean uvInitialized,
                      boolean backupState,
                      OffsetDateTime lastUsedAt);

    int revokeAllByUserId(UUID userId, WebauthnRevokedReasonEnum reason);
}