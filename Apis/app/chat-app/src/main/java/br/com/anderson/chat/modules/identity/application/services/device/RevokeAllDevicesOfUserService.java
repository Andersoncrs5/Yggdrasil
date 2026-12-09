package br.com.anderson.chat.modules.identity.application.services.device;

import br.com.anderson.chat.modules.identity.application.commands.device.RevokeAllDevicesOfUserCommand;
import br.com.anderson.chat.modules.identity.domain.enums.RefreshTokenRevokedReasonEnum;
import br.com.anderson.chat.modules.identity.port.in.usecases.device.RevokeAllDevicesOfUserUseCase;
import br.com.anderson.chat.modules.identity.port.out.repositories.DeviceRepository;
import br.com.anderson.chat.modules.identity.port.out.repositories.RefreshTokenRepository;
import br.com.anderson.chat.shared.persistence.tx.ResultTransaction;
import br.com.anderson.chat.shared.result.Result;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RevokeAllDevicesOfUserService implements RevokeAllDevicesOfUserUseCase {

    private final DeviceRepository deviceRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    @Override
    @ResultTransaction
    public @NonNull Result<Integer> execute(RevokeAllDevicesOfUserCommand command) {
        int revoked = deviceRepository.revokeAllByUserId(command.userId(), null);

        refreshTokenRepository.revokeAllByUserId(command.userId(), RefreshTokenRevokedReasonEnum.ADMIN);

        return Result.ok(revoked);
    }
}