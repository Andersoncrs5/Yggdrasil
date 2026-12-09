package br.com.anderson.chat.modules.identity.application.services.device;

import br.com.anderson.chat.modules.identity.application.commands.device.RevokeOtherDevicesCommand;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.in.usecases.device.RevokeOtherDevicesUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RevokeOtherDevicesService implements RevokeOtherDevicesUseCase {

    private final DeviceRepository deviceRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    @Override
    @ResultTransaction
    public @NonNull Result<Integer> execute(RevokeOtherDevicesCommand command) {
        if (deviceRepository.findActiveByIdAndUserId(command.currentDeviceId(), command.userId()).isEmpty()) {
            return Result.notFound("Device not found");
        }

        int revoked = deviceRepository.revokeAllByUserId(command.userId(), command.currentDeviceId());

        refreshTokenRepository.revokeAllByUserIdExceptDevice(
                command.userId(),
                command.currentDeviceId(),
                RefreshTokenRevokedReasonEnum.DEVICE_REVOKED);

        return Result.ok(revoked);
    }
}