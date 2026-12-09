package br.com.anderson.chat.modules.identity.application.services.device;

import br.com.anderson.chat.modules.identity.application.commands.device.ClearPushTokenCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.device.ClearPushTokenUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ClearPushTokenService implements ClearPushTokenUseCase {

    private final DeviceRepository deviceRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<Void> execute(ClearPushTokenCommand command) {
        Optional<DeviceEntity> found = OwnedDevice.lockActive(deviceRepository, command.userId(), command.deviceId());
        if (found.isEmpty()) {
            return Result.notFound("Device not found");
        }

        DeviceEntity device = found.get();
        if (device.getPushToken() == null) {
            return Result.ok();
        }

        device.clearPushToken(OffsetDateTime.now(clock));
        deviceRepository.update(device);

        return Result.ok();
    }
}