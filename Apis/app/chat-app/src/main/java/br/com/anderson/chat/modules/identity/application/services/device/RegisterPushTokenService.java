package br.com.anderson.chat.modules.identity.application.services.device;

import br.com.anderson.chat.modules.identity.application.commands.device.RegisterPushTokenCommand;
import br.com.anderson.chat.modules.identity.application.dto.device.request.RegisterPushTokenDTO;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.port.in.usecases.device.RegisterPushTokenUseCase;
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
public class RegisterPushTokenService implements RegisterPushTokenUseCase {

    private final DeviceRepository deviceRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<DeviceEntity> execute(RegisterPushTokenCommand command) {
        RegisterPushTokenDTO dto = command.dto();
        String token = Objects.requireNonNull(dto.token(), "token").strip();

        Optional<DeviceEntity> found = OwnedDevice.lockActive(deviceRepository, command.userId(), command.deviceId());
        if (found.isEmpty()) {
            return Result.notFound("Device not found");
        }

        DeviceEntity device = found.get();

        Result<Void> registered = device.registerPushToken(
                Objects.requireNonNull(dto.provider(), "provider"),
                token,
                OffsetDateTime.now(clock));
        if (registered.isFailure()) {
            return Result.failure(registered);
        }

        deviceRepository.clearPushToken(token, device.getId());
        DeviceEntity updated = deviceRepository.update(device);

        return Result.ok(updated);
    }
}