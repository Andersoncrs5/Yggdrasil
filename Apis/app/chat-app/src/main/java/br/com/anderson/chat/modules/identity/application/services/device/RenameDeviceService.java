package br.com.anderson.chat.modules.identity.application.services.device;

import br.com.anderson.chat.modules.identity.application.commands.device.RenameDeviceCommand;
import br.com.anderson.chat.modules.identity.application.dto.device.request.RenameDeviceDTO;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.device.RenameDeviceUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RenameDeviceService implements RenameDeviceUseCase {

    private final DeviceRepository deviceRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<DeviceEntity> execute(RenameDeviceCommand command) {
        RenameDeviceDTO dto = command.dto();

        Optional<DeviceEntity> found = OwnedDevice.lockActive(deviceRepository, command.userId(), command.deviceId());
        if (found.isEmpty()) {
            return Result.notFound("Device not found");
        }

        DeviceEntity device = found.get();
        if (!Objects.equals(device.getVersion(), dto.version())) {
            return Result.conflict("Device was modified by another request");
        }

        Result<Void> renamed = device.rename(dto.name(), OffsetDateTime.now(clock));
        if (renamed.isFailure()) {
            return Result.failure(renamed);
        }

        DeviceEntity updated = deviceRepository.update(device);

        return Result.ok(updated);
    }
}