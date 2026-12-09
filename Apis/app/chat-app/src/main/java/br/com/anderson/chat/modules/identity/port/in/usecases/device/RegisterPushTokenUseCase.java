package br.com.anderson.chat.modules.identity.port.in.usecases.device;

import br.com.anderson.chat.modules.identity.application.commands.device.RegisterPushTokenCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface RegisterPushTokenUseCase extends UseCase<RegisterPushTokenCommand, DeviceEntity> {
}