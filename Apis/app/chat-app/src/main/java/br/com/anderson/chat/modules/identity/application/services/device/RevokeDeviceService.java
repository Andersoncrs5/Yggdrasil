package br.com.anderson.chat.modules.identity.application.services.device;

import br.com.anderson.chat.modules.identity.application.commands.device.RevokeDeviceCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.in.usecases.device.RevokeDeviceUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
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
public class RevokeDeviceService implements RevokeDeviceUseCase {

    private final DeviceRepository deviceRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public @NonNull Result<Void> execute(RevokeDeviceCommand command) {
        Optional<DeviceEntity> found = OwnedDevice.lockActive(deviceRepository, command.userId(), command.deviceId());
        if (found.isEmpty()) {
            return Result.notFound("Device not found");
        }

        DeviceEntity device = found.get();
        device.revoke(OffsetDateTime.now(clock));
        deviceRepository.update(device);

        refreshTokenRepository.revokeAllByDeviceId(device.getId(), RefreshTokenRevokedReasonEnum.DEVICE_REVOKED);

        return Result.ok();
    }
}