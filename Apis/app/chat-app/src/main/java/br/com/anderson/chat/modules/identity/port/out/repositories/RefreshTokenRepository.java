package br.com.anderson.chat.modules.identity.port.out.repositories;

import br.com.anderson.chat.modules.identity.application.dto.refreshtoken.filter.RefreshTokenFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.RefreshTokenEntity;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.shared.bases.repository.GenericRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends GenericRepository<RefreshTokenEntity, RefreshTokenFilterDTO> {

    Optional<RefreshTokenEntity> findByTokenHash(byte[] tokenHash);

    List<RefreshTokenEntity> findAllByFamilyId(UUID familyId);

    boolean rotate(RefreshTokenEntity current, RefreshTokenEntity successor);

    int revokeFamily(UUID familyId, RefreshTokenRevokedReasonEnum reason);

    int revokeAllByDeviceId(UUID deviceId, RefreshTokenRevokedReasonEnum reason);

    int revokeAllByUserId(UUID userId, RefreshTokenRevokedReasonEnum reason);

    int deleteExpiredBefore(OffsetDateTime cutoff, int batchSize);

    int revokeAllByUserIdExceptDevice(UUID userId, UUID exceptDeviceId, RefreshTokenRevokedReasonEnum reason);
}