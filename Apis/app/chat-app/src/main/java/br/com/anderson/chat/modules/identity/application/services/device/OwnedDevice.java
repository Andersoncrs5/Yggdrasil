package br.com.anderson.chat.modules.identity.application.services.device;

import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;

import java.util.Optional;
import java.util.UUID;

final class OwnedDevice {

    private OwnedDevice() {
    }

    static Optional<DeviceEntity> lockActive(DeviceRepository repository, UUID userId, UUID deviceId) {
        return repository.findByIdForUpdate(deviceId)
                .filter(device -> device.getUserId().equals(userId))
                .filter(DeviceEntity::isActive);
    }
}