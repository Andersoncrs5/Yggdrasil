package br.com.anderson.chat.modules.identity.port.out.repositories;

import br.com.anderson.chat.modules.identity.application.dto.device.filter.DeviceFilterDTO;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.shared.bases.repository.GenericRepository;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeviceRepository extends GenericRepository<DeviceEntity, DeviceFilterDTO> {

    Optional<DeviceEntity> findActiveByIdAndUserId(UUID deviceId, UUID userId);

    List<DeviceEntity> findAllActiveByUserId(UUID userId);

    long countActiveByUserId(UUID userId);

    List<DeviceEntity> findAllActiveWithPushByUserId(UUID userId);

    Optional<DeviceEntity> findActiveByPushToken(String pushToken);

    int clearPushToken(String pushToken, @Nullable UUID exceptDeviceId);

    int revokeAllByUserId(UUID userId, @Nullable UUID exceptDeviceId);

    boolean updateLastSeen(UUID deviceId, OffsetDateTime lastSeenAt);
}