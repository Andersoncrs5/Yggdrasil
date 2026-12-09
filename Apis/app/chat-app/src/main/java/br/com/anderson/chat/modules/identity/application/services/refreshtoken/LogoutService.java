package br.com.anderson.chat.modules.identity.application.services.refreshtoken;

import br.com.anderson.chat.modules.identity.application.commands.refreshtoken.LogoutCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.in.refreshtoken.LogoutUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class LogoutService implements LogoutUseCase {

    private final DeviceRepository deviceRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    @Override
    @ResultTransaction
    public Result<Integer> execute(LogoutCommand command) {
        Optional<DeviceEntity> locked = deviceRepository.findByIdForUpdate(command.deviceId())
                .filter(device -> device.belongsTo(command.userId()));
        if (locked.isEmpty()) {
            return Result.notFound("Device not found");
        }
        DeviceEntity device = locked.get();

        int revoked = refreshTokenRepository.revokeAllByDeviceId(device.getId(), RefreshTokenRevokedReasonEnum.LOGOUT);

        if (device.isActive()) {
            device.revoke(OffsetDateTime.now(clock));
            deviceRepository.update(device);
        }

        return Result.ok(revoked);
    }
}