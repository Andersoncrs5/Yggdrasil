package br.com.anderson.chat.modules.identity.application.services.webauthn;

import br.com.anderson.chat.modules.identity.application.commands.webauthn.PasskeyDeviceData;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PasskeyDeviceResolver {

    private final DeviceRepository deviceRepository;

    public @NonNull Result<DeviceEntity> resolve(@NonNull UUID userId, @NonNull PasskeyDeviceData data, @NonNull OffsetDateTime now) {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(now, "now");

        Optional<DeviceEntity> existing = data.deviceId()
                .flatMap(deviceRepository::findByIdForUpdate)
                .filter(device -> device.belongsTo(userId))
                .filter(DeviceEntity::isActive);

        if (existing.isPresent()) {
            return reuse(existing.get(), data, now);
        }

        Result<DeviceEntity> registered = DeviceEntity.register(
                UUID.randomUUID(), userId, data.platform(), data.name().orElse(null), data.appVersion().orElse(null), now);
        if (registered.isFailure()) {
            return registered;
        }
        return Result.ok(deviceRepository.insert(registered.requireData()));
    }

    private Result<DeviceEntity> reuse(DeviceEntity device, PasskeyDeviceData data, OffsetDateTime now) {
        String previousVersion = device.getAppVersion();
        if (data.appVersion().isPresent()) {
            Result<Void> updated = device.updateAppVersion(data.appVersion().get(), now);
            if (updated.isFailure()) {
                return Result.failure(updated);
            }
        }
        device.recordSeen(now);

        if (Objects.equals(previousVersion, device.getAppVersion())) {
            deviceRepository.updateLastSeen(device.getId(), now);
            return Result.ok(device);
        }
        return Result.ok(deviceRepository.update(device));
    }
}