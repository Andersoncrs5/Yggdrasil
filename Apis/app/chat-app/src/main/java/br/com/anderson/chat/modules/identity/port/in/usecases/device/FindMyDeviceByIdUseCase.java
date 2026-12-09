package br.com.anderson.chat.modules.identity.port.in.usecases.device;

import br.com.anderson.chat.modules.identity.application.commands.device.FindMyDeviceByIdCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface FindMyDeviceByIdUseCase extends UseCase<FindMyDeviceByIdCommand, DeviceEntity> {
}