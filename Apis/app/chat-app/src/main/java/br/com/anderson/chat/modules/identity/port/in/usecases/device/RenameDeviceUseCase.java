package br.com.anderson.chat.modules.identity.port.in.usecases.device;

import br.com.anderson.chat.modules.identity.application.commands.device.RenameDeviceCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

public interface RenameDeviceUseCase extends UseCase<RenameDeviceCommand, DeviceEntity> {
}