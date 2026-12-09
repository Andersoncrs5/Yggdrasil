package br.com.anderson.chat.modules.identity.port.in.usecases.device;

import br.com.anderson.chat.modules.identity.application.commands.device.FindAllDevicesCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;
import br.com.anderson.chat.shared.page.Page;

public interface FindAllDevicesUseCase extends UseCase<FindAllDevicesCommand, Page<DeviceEntity>> {
}