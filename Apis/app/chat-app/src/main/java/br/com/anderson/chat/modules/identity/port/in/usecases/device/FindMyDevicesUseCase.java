package br.com.anderson.chat.modules.identity.port.in.usecases.device;

import br.com.anderson.chat.modules.identity.application.commands.device.FindMyDevicesCommand;
import br.com.anderson.chat.modules.identity.domain.entity.DeviceEntity;
import br.com.anderson.chat.shared.contracts.usecases.UseCase;

import java.util.List;

public interface FindMyDevicesUseCase extends UseCase<FindMyDevicesCommand, List<DeviceEntity>> {
}